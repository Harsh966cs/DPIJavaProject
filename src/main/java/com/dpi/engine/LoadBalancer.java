package com.dpi.engine;

import com.dpi.core.ThreadSafeQueue;
import com.dpi.model.Packet;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Load Balancer thread - distributes packets to Fast Path threads
 */
public class LoadBalancer {
    private final int id;
    private final int numFastPaths;
    private final List<FastPath> fastPaths;
    private final ThreadSafeQueue<Packet> inputQueue;
    private final AtomicLong dispatchedCount;
    private volatile boolean running;

    public LoadBalancer(int id, List<FastPath> fastPaths) {
        this.id = id;
        this.fastPaths = fastPaths;
        this.numFastPaths = fastPaths.size() / (int) Math.ceil((double) fastPaths.size() / 
                Math.ceil(Math.sqrt(fastPaths.size())));
        this.inputQueue = new ThreadSafeQueue<>(5000);
        this.dispatchedCount = new AtomicLong(0);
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
                        // Hash to select Fast Path
                        // Use floorMod to avoid negative index from hashCode() values.
                        int fpIdx = Math.floorMod(pkt.getTuple().hashCode(), fastPaths.size());
                        fastPaths.get(fpIdx).queuePacket(pkt);
                        dispatchedCount.incrementAndGet();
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

    public void stop() {
        running = false;
    }

    public int getId() {
        return id;
    }

    public long getDispatchedCount() {
        return dispatchedCount.get();
    }
}
