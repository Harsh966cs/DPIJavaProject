package com.dpi;

import com.dpi.engine.MultiThreadedDPIEngine;

/**
 * Multi-threaded DPI Engine Main Entry Point
 */
public class MultiThreadedDPIMain {
    public static void main(String[] args) {
        if (args.length < 2) {
            printUsage();
            System.exit(1);
        }

        String inputFile = args[0];
        String outputFile = args[1];

        int numLBs = 2;
        int numFPsPerLB = 2;

        // Parse options
        for (int i = 2; i < args.length; i++) {
            if ("--lbs".equals(args[i]) && i + 1 < args.length) {
                numLBs = Integer.parseInt(args[++i]);
            } else if ("--fps".equals(args[i]) && i + 1 < args.length) {
                numFPsPerLB = Integer.parseInt(args[++i]);
            }
        }

        MultiThreadedDPIEngine engine = new MultiThreadedDPIEngine(numLBs, numFPsPerLB);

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
        System.out.println("║          DPI ENGINE v2.0 - Multi-threaded                    ║");
        System.out.println("║                                                              ║");
        System.out.println("║  Input:  " + String.format("%-50s║", inputFile));
        System.out.println("║  Output: " + String.format("%-50s║", outputFile));
        System.out.printf("║  Threads: %d Load Balancers × %d Fast Paths = %d total       ║%n",
                numLBs, numFPsPerLB, numLBs * numFPsPerLB);
        System.out.println("╚══════════════════════════════════════════════════════════════╝\n");

        engine.process(inputFile, outputFile);
    }

    private static void printUsage() {
        System.out.println("DPI Engine - Multi-threaded Version\n");
        System.out.println("Usage: java MultiThreadedDPIMain <input.pcap> <output.pcap> [options]\n");
        System.out.println("Options:");
        System.out.println("  --lbs <n>                Number of Load Balancer threads (default: 2)");
        System.out.println("  --fps <n>                Number of Fast Path threads per LB (default: 2)");
        System.out.println("  --block-app <app>        Block a specific application (e.g., YOUTUBE, FACEBOOK)");
        System.out.println("  --block-ip <ip>          Block traffic from a source IP");
        System.out.println("  --block-domain <domain>  Block traffic to a domain (substring match)\n");
        System.out.println("Examples:");
        System.out.println("  java MultiThreadedDPIMain capture.pcap output.pcap");
        System.out.println("  java MultiThreadedDPIMain capture.pcap output.pcap --lbs 4 --fps 4");
        System.out.println("  java MultiThreadedDPIMain capture.pcap output.pcap --block-app YOUTUBE --block-domain facebook");
    }
}
