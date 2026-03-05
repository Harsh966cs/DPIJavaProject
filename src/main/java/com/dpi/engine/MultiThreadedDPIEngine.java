package com.dpi.engine;

import com.dpi.core.*;
import com.dpi.extraction.SNIExtractor;
import com.dpi.model.*;
import com.dpi.parser.PacketParser;
import com.dpi.parser.PcapReader;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Multi-threaded DPI Engine for high performance
 */
public class MultiThreadedDPIEngine {
    private final int numLBs;
    private final int numFPsPerLB;
    private final RuleManager ruleManager;
    private final ConnectionTracker tracker;
    private final List<LoadBalancer> loadBalancers;
    private final List<FastPath> fastPaths;
    private final ThreadSafeQueue<Packet> outputQueue;
    private final Map<String, Integer> sniStats;
    private ExecutorService executor;
    private AtomicBoolean running;

    public MultiThreadedDPIEngine(int numLBs, int numFPsPerLB) {
        this.numLBs = numLBs;
        this.numFPsPerLB = numFPsPerLB;
        this.ruleManager = new RuleManager();
        this.tracker = new ConnectionTracker();
        this.loadBalancers = new ArrayList<>();
        this.fastPaths = new ArrayList<>();
        this.outputQueue = new ThreadSafeQueue<>(10000);
        this.sniStats = Collections.synchronizedMap(new TreeMap<>());
        this.running = new AtomicBoolean(false);

        initializeThreads();
    }

    private void initializeThreads() {
        // Create fast paths
        for (int i = 0; i < numLBs * numFPsPerLB; i++) {
            fastPaths.add(new FastPath(i, numFPsPerLB, ruleManager, tracker, 
                    outputQueue, sniStats));
        }

        // Create load balancers
        for (int i = 0; i < numLBs; i++) {
            loadBalancers.add(new LoadBalancer(i, fastPaths));
        }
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

            running.set(true);
            executor = Executors.newFixedThreadPool(numLBs + numLBs * numFPsPerLB + 1);

            // Start load balancer threads
            for (LoadBalancer lb : loadBalancers) {
                executor.submit(lb::run);
            }

            // Start fast path threads
            for (FastPath fp : fastPaths) {
                executor.submit(fp::run);
            }

            // Start output writer thread
            Future<?> writerFuture = executor.submit(() -> outputWriterThread(writer));

            // Read and distribute packets
            System.out.println("[Reader] Processing packets...");
            long startTime = System.currentTimeMillis();
            long packetCount = 0;

            RawPacket raw;
            while ((raw = reader.readNextPacket()) != null) {
                ParsedPacket parsed = PacketParser.parsePacket(raw);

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

                // Extract SNI early
                String sni = null;
                if (parsed.dstPort == 443 && parsed.payload.length > 5) {
                    var sniOpt = SNIExtractor.extract(parsed.payload, parsed.payload.length);
                    if (sniOpt.isPresent()) {
                        sni = sniOpt.get();
                    }
                }

                Packet pkt = new Packet(tuple, raw.getData(), raw.getTimestamp());
                if (sni != null) {
                    pkt.setPayload(sni.getBytes());
                }

                // Distribute to load balancer
                int lbIdx = (int) (hash(tuple) % numLBs);
                loadBalancers.get(lbIdx).queuePacket(pkt);

                packetCount++;
                if (packetCount % 5000 == 0) {
                    System.out.println("[Reader] Queued " + packetCount + " packets...");
                }
            }

            reader.close();
            System.out.println("[Reader] Done reading " + packetCount + " packets");

            // Stop load balancers after all packets read
            Thread.sleep(1000);  // Allow processing
            loadBalancers.forEach(LoadBalancer::stop);

            // Wait for all FPs to finish
            Thread.sleep(1000);
            fastPaths.forEach(FastPath::stop);

            // Wait for output to finish
            Thread.sleep(500);
            running.set(false);

            writerFuture.get(10, TimeUnit.SECONDS);

            writer.close();

            // Shutdown executor
            executor.shutdown();
            executor.awaitTermination(5, TimeUnit.SECONDS);

            long elapsed = System.currentTimeMillis() - startTime;
            System.out.println("[Engine] Processing completed in " + elapsed + "ms");

            // Print statistics
            printStatistics();

        } catch (IOException | InterruptedException | ExecutionException | TimeoutException e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
        } finally {
            try {
                if (reader != null) {
                    reader.close();
                }
                if (writer != null) {
                    writer.close();
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private void outputWriterThread(PcapWriter writer) {
        try {
            while (running.get() || !outputQueue.isEmpty()) {
                Packet pkt = outputQueue.poll();
                if (pkt != null) {
                    writer.writePacket(pkt.getData(), pkt.getTimestamp());
                } else if (running.get()) {
                    Thread.sleep(10);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private long hash(FiveTuple tuple) {
        return tuple.hashCode() & 0x7FFFFFFFL;
    }

    private void printStatistics() {
        System.out.println("\n╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║              DPI ENGINE v2.0 (Multi-threaded)                 ║");
        System.out.printf("║ Load Balancers:  %-4d  FPs per LB:  %-4d  Total FPs:  %-4d    ║%n",
                numLBs, numFPsPerLB, numLBs * numFPsPerLB);
        System.out.println("╚══════════════════════════════════════════════════════════════╝");

        System.out.println("\n╔══════════════════════════════════════════════════════════════╗");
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
        System.out.println("║                   THREAD STATISTICS                           ║");

        for (LoadBalancer lb : loadBalancers) {
            System.out.printf("║   LB%d dispatched:             %-40d║%n",
                    lb.getId(), lb.getDispatchedCount());
        }

        for (FastPath fp : fastPaths) {
            System.out.printf("║   FP%d processed:              %-40d║%n",
                    fp.getId(), fp.getProcessedCount());
        }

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
                    String bar = "█".repeat(Math.max(0, barLength));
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
}
