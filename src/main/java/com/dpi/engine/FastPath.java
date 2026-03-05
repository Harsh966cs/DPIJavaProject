package com.dpi.engine;

import com.dpi.core.ConnectionTracker;
import com.dpi.core.RuleManager;
import com.dpi.core.ThreadSafeQueue;
import com.dpi.extraction.SNIExtractor;
import com.dpi.model.*;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Fast Path thread - performs DPI classification and blocking
 */
public class FastPath {
    private final int id;
    private final int numFastPaths;
    private final RuleManager ruleManager;
    private final ConnectionTracker tracker;
    private final ThreadSafeQueue<Packet> inputQueue;
    private final ThreadSafeQueue<Packet> outputQueue;
    private final Map<String, Integer> sniStats;
    private final AtomicLong processedCount;
    private volatile boolean running;

    // Local flow cache for better performance
    private final Map<FiveTuple, Flow> localFlows = new java.util.concurrent.ConcurrentHashMap<>();

    public FastPath(int id, int numFastPaths, RuleManager ruleManager, 
                   ConnectionTracker tracker, ThreadSafeQueue<Packet> outputQueue,
                   Map<String, Integer> sniStats) {
        this.id = id;
        this.numFastPaths = numFastPaths;
        this.ruleManager = ruleManager;
        this.tracker = tracker;
        this.inputQueue = new ThreadSafeQueue<>(5000);
        this.outputQueue = outputQueue;
        this.sniStats = sniStats;
        this.processedCount = new AtomicLong(0);
        this.running = true;
    }

    public void queuePacket(Packet pkt) {
        try {
            inputQueue.push(pkt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void run() {
        try {
            while (running) {
                try {
                    Packet pkt = inputQueue.poll();
                    if (pkt != null) {
                        processPacket(pkt);
                        processedCount.incrementAndGet();
                    } else {
                        Thread.sleep(1);
                    }
                } catch (Exception e) {
                    if (running) {
                        e.printStackTrace();
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void processPacket(Packet pkt) {
        try {
            FiveTuple tuple = pkt.getTuple();
            Flow flow = tracker.getOrCreateFlow(tuple);

            // Track packet
            tracker.recordPacket(tuple, pkt.getLength(), tuple.getProtocol());

            // Classify flow if not done yet
            if (flow.getSni() == null && tuple.getDstPort() == 443 && pkt.getPayload().length > 0) {
                String sniStr = new String(pkt.getPayload());
                if (sniStr.length() < 255) {  // Sanity check
                    flow.setSni(sniStr);
                    flow.setAppType(SNIExtractor.sniToAppType(sniStr));
                    sniStats.merge(sniStr, 1, Integer::sum);
                }
            }

            // Check blocking rules
            if (ruleManager.isBlocked(tuple.getSrcIp(), flow.getAppType(), flow.getSni())) {
                flow.setBlocked(true);
                tracker.recordDropped();
            } else {
                tracker.recordForwarded();
                outputQueue.push(pkt);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void stop() {
        running = false;
    }

    public int getId() {
        return id;
    }

    public long getProcessedCount() {
        return processedCount.get();
    }
}
