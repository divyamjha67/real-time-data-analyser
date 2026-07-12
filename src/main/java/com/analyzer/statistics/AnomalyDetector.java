package com.analyzer.statistics;

/**
 * Z-Score based Anomaly Detector.
 * Flags values that deviate significantly from the rolling mean.
 */
public class AnomalyDetector {
    private final double zScoreThreshold;

    public AnomalyDetector(double zScoreThreshold) {
        this.zScoreThreshold = zScoreThreshold;
    }

    /**
     * Calculates the Z-score for a given value based on rolling statistics.
     * Z = (X - mean) / stdDev
     */
    public double calculateZScore(double value, double mean, double stdDev) {
        // Handle edge case where standard deviation is zero (or very close to it)
        // to avoid division by zero or division by extremely small numbers.
        if (stdDev < 1e-4) {
            return 0.0;
        }
        return (value - mean) / stdDev;
    }

    /**
     * Checks if a calculated Z-score exceeds the configured anomaly threshold.
     */
    public boolean isAnomaly(double zScore) {
        return Math.abs(zScore) > zScoreThreshold;
    }

    public double getThreshold() {
        return zScoreThreshold;
    }
}
