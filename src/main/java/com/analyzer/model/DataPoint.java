package com.analyzer.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class DataPoint {
    private long timestamp;
    private String metricName;
    private double value;
    private double rollingAverage;
    private double standardDeviation;
    private boolean isAnomaly;
    private double zScore;

    // Constructors
    public DataPoint() {
    }

    public DataPoint(long timestamp, String metricName, double value) {
        this.timestamp = timestamp;
        this.metricName = metricName;
        this.value = value;
    }

    public DataPoint(long timestamp, String metricName, double value, double rollingAverage, 
                     double standardDeviation, boolean isAnomaly, double zScore) {
        this.timestamp = timestamp;
        this.metricName = metricName;
        this.value = value;
        this.rollingAverage = rollingAverage;
        this.standardDeviation = standardDeviation;
        this.isAnomaly = isAnomaly;
        this.zScore = zScore;
    }

    // Getters and Setters
    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getMetricName() {
        return metricName;
    }

    public void setMetricName(String metricName) {
        this.metricName = metricName;
    }

    public double getValue() {
        return value;
    }

    public void setValue(double value) {
        this.value = value;
    }

    public double getRollingAverage() {
        return rollingAverage;
    }

    public void setRollingAverage(double rollingAverage) {
        this.rollingAverage = rollingAverage;
    }

    public double getStandardDeviation() {
        return standardDeviation;
    }

    public void setStandardDeviation(double standardDeviation) {
        this.standardDeviation = standardDeviation;
    }

    public boolean isAnomaly() {
        return isAnomaly;
    }

    public void setAnomaly(boolean anomaly) {
        isAnomaly = anomaly;
    }

    public double getzScore() {
        return zScore;
    }

    public void setzScore(double zScore) {
        this.zScore = zScore;
    }

    @Override
    public String toString() {
        return String.format("DataPoint{metric='%s', val=%.2f, avg=%.2f, std=%.2f, anomaly=%b, z=%.2f}",
                metricName, value, rollingAverage, standardDeviation, isAnomaly, zScore);
    }
}
