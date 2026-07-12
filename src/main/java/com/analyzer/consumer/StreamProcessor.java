package com.analyzer.consumer;

import com.analyzer.model.DataPoint;
import com.analyzer.statistics.AnomalyDetector;
import com.analyzer.statistics.RollingWindow;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Collections;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;

public class StreamProcessor implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(StreamProcessor.class);
    private final String bootstrapServers;
    private final String topic;
    private final RollingWindow rollingWindow;
    private final AnomalyDetector anomalyDetector;
    private final ObjectMapper objectMapper;
    private final CopyOnWriteArrayList<DataPointListener> listeners;
    private volatile boolean running;

    public interface DataPointListener {
        void onDataPointProcessed(DataPoint dp);
    }

    public StreamProcessor(String bootstrapServers, String topic, int windowSize, double threshold) {
        this.bootstrapServers = bootstrapServers;
        this.topic = topic;
        this.rollingWindow = new RollingWindow(windowSize);
        this.anomalyDetector = new AnomalyDetector(threshold);
        this.objectMapper = new ObjectMapper();
        this.listeners = new CopyOnWriteArrayList<>();
        this.running = false;
    }

    public void registerListener(DataPointListener listener) {
        this.listeners.add(listener);
    }

    public void stop() {
        this.running = false;
    }

    @Override
    public void run() {
        this.running = true;

        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "realtime-processor-group");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "true");

        log.info("Starting Kafka Consumer subscribing to '{}'...", topic);
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(Collections.singletonList(topic));

            while (running) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(100));
                for (ConsumerRecord<String, String> record : records) {
                    try {
                        String json = record.value();
                        DataPoint rawPoint = objectMapper.readValue(json, DataPoint.class);

                        // Process the data point using rolling statistics
                        double value = rawPoint.getValue();
                        
                        // Core algorithms logic
                        double meanBefore = rollingWindow.getMean();
                        double stdDevBefore = rollingWindow.getStandardDeviation();
                        
                        // Calculate Z-Score relative to history
                        double zScore = anomalyDetector.calculateZScore(value, meanBefore, stdDevBefore);
                        boolean isAnomaly = false;
                        
                        // We only flag anomalies if we have sufficient context (e.g. at least 5 points in window)
                        if (rollingWindow.size() >= 5) {
                            isAnomaly = anomalyDetector.isAnomaly(zScore);
                        }

                        // Add value to rolling window
                        rollingWindow.add(value);

                        // Enrich DataPoint
                        rawPoint.setRollingAverage(rollingWindow.getMean());
                        rawPoint.setStandardDeviation(rollingWindow.getStandardDeviation());
                        rawPoint.setzScore(zScore);
                        rawPoint.setAnomaly(isAnomaly);

                        log.debug("Processed DataPoint: {}", rawPoint);

                        // Broadcast to listeners
                        for (DataPointListener listener : listeners) {
                            try {
                                listener.onDataPointProcessed(rawPoint);
                            } catch (Exception e) {
                                log.error("Error invoking listener: {}", e.getMessage());
                            }
                        }

                    } catch (Exception e) {
                        log.error("Error processing record: {}", e.getMessage());
                    }
                }
            }
        } finally {
            log.info("Kafka Consumer stopped.");
        }
    }
}
