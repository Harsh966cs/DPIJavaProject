package com.dpi;

import com.dpi.engine.SimpleDPIEngine;

/**
 * Simple (single-threaded) DPI Engine Main Entry Point
 */
public class SimpleDPIMain {
    public static void main(String[] args) {
        if (args.length < 2) {
            printUsage();
            System.exit(1);
        }

        String inputFile = args[0];
        String outputFile = args[1];

        SimpleDPIEngine engine = new SimpleDPIEngine();

        // Parse blocking rules
        for (int i = 2; i < args.length; i++) {
            if (i + 1 < args.length) {
                if ("--block-app".equals(args[i])) {
                    engine.addBlockingRule("app", args[++i]);
                } else if ("--block-ip".equals(args[i])) {
                    engine.addBlockingRule("ip", args[++i]);
                } else if ("--block-domain".equals(args[i])) {
                    engine.addBlockingRule("domain", args[++i]);
                }
            }
        }

        System.out.println("╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║          DPI ENGINE v1.0 - Simple/Single-threaded             ║");
        System.out.println("║                                                              ║");
        System.out.println("║  Input:  " + String.format("%-50s║", inputFile));
        System.out.println("║  Output: " + String.format("%-50s║", outputFile));
        System.out.println("╚══════════════════════════════════════════════════════════════╝\n");

        engine.process(inputFile, outputFile);
    }

    private static void printUsage() {
        System.out.println("DPI Engine - Simple Version\n");
        System.out.println("Usage: java SimpleDPIMain <input.pcap> <output.pcap> [options]\n");
        System.out.println("Options:");
        System.out.println("  --block-app <app>        Block a specific application (e.g., YOUTUBE, FACEBOOK)");
        System.out.println("  --block-ip <ip>          Block traffic from a source IP");
        System.out.println("  --block-domain <domain>  Block traffic to a domain (substring match)\n");
        System.out.println("Examples:");
        System.out.println("  java SimpleDPIMain capture.pcap output.pcap");
        System.out.println("  java SimpleDPIMain capture.pcap output.pcap --block-app YOUTUBE --block-app FACEBOOK");
        System.out.println("  java SimpleDPIMain capture.pcap output.pcap --block-domain facebook");
    }
}
