package com.dpi.engine;

import com.dpi.core.*;
import com.dpi.extraction.SNIExtractor;
import com.dpi.model.*;
import com.dpi.parser.PacketParser;
import com.dpi.parser.PcapReader;

import java.io.IOException;
import java.util.*;

/**
 * Simple single-threaded DPI Engine
 */
public class SimpleDPIEngine {
    private final RuleManager ruleManager;
    private final ConnectionTracker tracker;
    private final Map<String, Integer> sniStats;

    public SimpleDPIEngine() {
        this.ruleManager = new RuleManager();
        this.tracker = new ConnectionTracker();
        this.sniStats = new TreeMap<>();
    }

    public void addBlockingRule(String rule, String value) {
        if ("app".equalsIgnoreCase(rule)) {
            try {
                AppType app = AppType.valueOf(value.toUpperCase());
                ruleManager.blockApp(app);
            } catch (IllegalArgumentException e) {
                System.out.println("Unknown app: " + value);
            }
        } else if ("ip".equalsIgnoreCase(rule)) {
            ruleManager.blockIP(value);
        } else if ("domain".equalsIgnoreCase(rule)) {
            ruleManager.blockDomain(value);
        }
    }

    public void process(String inputFile, String outputFile) {
        PcapReader reader = new PcapReader();
        PcapWriter writer = new PcapWriter();

        try {
            if (!reader.open(inputFile)) {
                System.err.println("Failed to open input file: " + inputFile);
                return;
            }

            if (!writer.open(outputFile)) {
                System.err.println("Failed to open output file: " + outputFile);
                reader.close();
                return;
            }

            System.out.println("[SimpleDPIEngine] Processing packets...");
            long startTime = System.currentTimeMillis();
            long packetCount = 0;

            RawPacket raw;
            while ((raw = reader.readNextPacket()) != null) {
                PacketParser parser = new PacketParser();
                ParsedPacket parsed = parser.parsePacket(raw);

                // Extract 5-tuple
                if (parsed.srcIp == null || parsed.dstIp == null) {
                    continue;
                }

                FiveTuple tuple = new FiveTuple(
                        FiveTuple.ipToLong(parsed.srcIp),
                        FiveTuple.ipToLong(parsed.dstIp),
                        parsed.srcPort,
                        parsed.dstPort,
                        parsed.protocol
                );

                // Track flow
                Flow flow = tracker.getOrCreateFlow(tuple);
                tracker.recordPacket(tuple, raw.getLength(), parsed.protocol);

                // Extract SNI if this is port 443 (HTTPS)
                if (parsed.dstPort == 443 && parsed.payload.length > 5) {
                    Optional<String> sni = SNIExtractor.extract(parsed.payload, parsed.payload.length);
                    if (sni.isPresent()) {
                        flow.setSni(sni.get());
                        flow.setAppType(SNIExtractor.sniToAppType(sni.get()));
                        sniStats.merge(sni.get(), 1, Integer::sum);
                    }
                }

                // Check blocking rules
                if (ruleManager.isBlocked(tuple.getSrcIp(), flow.getAppType(), flow.getSni())) {
                    flow.setBlocked(true);
                    tracker.recordDropped();
                } else {
                    tracker.recordForwarded();
                    writer.writePacket(raw.getData(), raw.getTimestamp());
                }

                packetCount++;
                if (packetCount % 1000 == 0) {
                    System.out.println("[SimpleDPIEngine] Processed " + packetCount + " packets...");
                }
            }

            long elapsed = System.currentTimeMillis() - startTime;
            System.out.println("[SimpleDPIEngine] Done processing " + packetCount + " packets in " + elapsed + "ms");

            reader.close();
            writer.close();

            // Print statistics
            printStatistics();

        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void printStatistics() {
        System.out.println("\n╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║              DPI ENGINE v1.0 (Simple/Single-threaded)         ║");
        System.out.println("╚══════════════════════════════════════════════════════════════╝");

        System.out.println("╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║                      PROCESSING REPORT                        ║");
        System.out.println("╠══════════════════════════════════════════════════════════════╣");
        System.out.printf("║ Total Packets:                %-40d║%n", tracker.getTotalPackets());
        System.out.printf("║ Total Bytes:                  %-40d║%n", tracker.getTotalBytes());
        System.out.printf("║ TCP Packets:                  %-40d║%n", tracker.getTcpPackets());
        System.out.printf("║ UDP Packets:                  %-40d║%n", tracker.getUdpPackets());
        System.out.println("╠══════════════════════════════════════════════════════════════╣");
        System.out.printf("║ Forwarded:                    %-40d║%n", tracker.getForwardedPackets());
        System.out.printf("║ Dropped:                      %-40d║%n", tracker.getDroppedPackets());
        System.out.println("╠══════════════════════════════════════════════════════════════╣");
        System.out.println("║                   APPLICATION BREAKDOWN                       ║");
        System.out.println("╠══════════════════════════════════════════════════════════════╣");

        Map<AppType, Integer> appStats = tracker.getAppStatistics();
        long totalFlows = appStats.values().stream().mapToLong(Integer::longValue).sum();

        appStats.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(15)
                .forEach(entry -> {
                    double percentage = totalFlows > 0 ? (entry.getValue() * 100.0 / totalFlows) : 0;
                    int barLength = (int) (percentage / 5);
                    String bar = "█".repeat(barLength);
                    System.out.printf("║ %-20s %4d  %5.1f%% %-20s║%n",
                            entry.getKey().getDisplayName(),
                            entry.getValue(),
                            percentage,
                            bar);
                });

        System.out.println("╠══════════════════════════════════════════════════════════════╣");
        System.out.println("║                   DETECTED DOMAINS/SNIs                       ║");
        System.out.println("╠══════════════════════════════════════════════════════════════╣");

        sniStats.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(10)
                .forEach(entry -> {
                    System.out.printf("║  - %-50s %3d║%n", entry.getKey(), entry.getValue());
                });

        System.out.println("╚══════════════════════════════════════════════════════════════╝");
    }

    public RuleManager getRuleManager() {
        return ruleManager;
    }

    public ConnectionTracker getTracker() {
        return tracker;
    }
}
