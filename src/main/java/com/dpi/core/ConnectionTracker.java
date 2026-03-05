package com.dpi.core;

import com.dpi.model.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tracks network flows and their statistics
 */
public class ConnectionTracker {
    private final Map<FiveTuple, Flow> flows = new ConcurrentHashMap<>();
    private final AtomicLong totalPackets = new AtomicLong(0);
    private final AtomicLong totalBytes = new AtomicLong(0);
    private final AtomicLong tcpPackets = new AtomicLong(0);
    private final AtomicLong udpPackets = new AtomicLong(0);
    private final AtomicLong forwardedPackets = new AtomicLong(0);
    private final AtomicLong droppedPackets = new AtomicLong(0);

    public Flow getOrCreateFlow(FiveTuple tuple) {
        return flows.computeIfAbsent(tuple, Flow::new);
    }

    public Flow getFlow(FiveTuple tuple) {
        return flows.get(tuple);
    }

    public void recordPacket(FiveTuple tuple, int length, int protocol) {
        totalPackets.incrementAndGet();
        totalBytes.addAndGet(length);

        if (protocol == 6) {
            tcpPackets.incrementAndGet();
        } else if (protocol == 17) {
            udpPackets.incrementAndGet();
        }

        Flow flow = getOrCreateFlow(tuple);
        flow.incrementPacketCount();
        flow.addBytes(length);
        flow.updateLastSeen();
    }

    public void recordForwarded() {
        forwardedPackets.incrementAndGet();
    }

    public void recordDropped() {
        droppedPackets.incrementAndGet();
    }

    public long getTotalPackets() {
        return totalPackets.get();
    }

    public long getTotalBytes() {
        return totalBytes.get();
    }

    public long getTcpPackets() {
        return tcpPackets.get();
    }

    public long getUdpPackets() {
        return udpPackets.get();
    }

    public long getForwardedPackets() {
        return forwardedPackets.get();
    }

    public long getDroppedPackets() {
        return droppedPackets.get();
    }

    public Collection<Flow> getAllFlows() {
        return flows.values();
    }

    public int getFlowCount() {
        return flows.size();
    }

    public Map<AppType, Integer> getAppStatistics() {
        Map<AppType, Integer> stats = new ConcurrentHashMap<>();
        for (Flow flow : flows.values()) {
            stats.merge(flow.getAppType(), 1, Integer::sum);
        }
        return stats;
    }

    public void clear() {
        flows.clear();
    }
}
