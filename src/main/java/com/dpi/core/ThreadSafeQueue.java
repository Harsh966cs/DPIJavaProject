package com.dpi.core;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Thread-safe queue for passing packets between threads
 */
public class ThreadSafeQueue<T> {
    private final BlockingQueue<T> queue;
    private volatile boolean running = true;

    public ThreadSafeQueue(int capacity) {
        this.queue = new LinkedBlockingQueue<>(capacity > 0 ? capacity : 1000);
    }

    public ThreadSafeQueue() {
        this.queue = new LinkedBlockingQueue<>();
    }

    public void push(T item) throws InterruptedException {
        if (item != null && running) {
            queue.put(item);
        }
    }

    public T pop() throws InterruptedException {
        return queue.take();
    }

    public T poll() {
        return queue.poll();
    }

    public int size() {
        return queue.size();
    }

    public boolean isEmpty() {
        return queue.isEmpty();
    }

    public void clear() {
        queue.clear();
    }

    public void shutdown() {
        running = false;
    }

    public boolean isRunning() {
        return running;
    }
}
