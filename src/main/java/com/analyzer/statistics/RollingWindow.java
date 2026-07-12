package com.analyzer.statistics;

import java.util.ArrayDeque;
import java.util.Queue;

/**
 * A thread-safe sliding window implementation to compute rolling statistics.
 */
public class RollingWindow {
    private final int windowSize;
    private final Queue<Double> window;

    public RollingWindow(int windowSize) {
        this.windowSize = windowSize;
        this.window = new ArrayDeque<>(windowSize);
    }

    /**
     * Adds a new value to the rolling window. If the window is full, 
     * the oldest value is discarded.
     */
    public synchronized void add(double value) {
        if (window.size() >= windowSize) {
            window.poll();
        }
        window.offer(value);
    }

    /**
     * Computes and returns the rolling mean (average).
     */
    public synchronized double getMean() {
        if (window.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (double val : window) {
            sum += val;
        }
        return sum / window.size();
    }

    /**
     * Computes and returns the rolling population standard deviation.
     */
    public synchronized double getStandardDeviation() {
        int n = window.size();
        if (n <= 1) {
            return 0.0;
        }
        double mean = getMean();
        double sumSquaredDiffs = 0.0;
        for (double val : window) {
            double diff = val - mean;
            sumSquaredDiffs += diff * diff;
        }
        return Math.sqrt(sumSquaredDiffs / n);
    }

    public synchronized int size() {
        return window.size();
    }

    public synchronized void clear() {
        window.clear();
    }
}
