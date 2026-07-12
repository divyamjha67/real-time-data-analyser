package com.analyzer.producer;

import com.analyzer.model.DataPoint;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Properties;
import java.util.Random;

public class DataProducer implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(DataProducer.class);
    private final String bootstrapServers;
    private final String topic;
    private final ObjectMapper objectMapper;
    private volatile boolean running;
    private volatile boolean triggerSpike;
    private final Random random;
    private double baseValue;

    public DataProducer(String bootstrapServers, String topic) {
        this.bootstrapServers = bootstrapServers;
        this.topic = topic;
        this.objectMapper = new ObjectMapper();
        this.running = false;
        this.triggerSpike = false;
        this.random = new Random();
        this.baseValue = 50.0; // Base CPU load simulation
    }

    public void triggerAnomalySpike() {
        log.info("Anomaly spike requested. Will inject spike on next cycle.");
        this.triggerSpike = true;
    }

    public void stop() {
        this.running = false;
    }

    @Override
    public void run() {
        this.running = true;

        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.ACKS_CONFIG, "1");
        props.put(ProducerConfig.RETRIES_CONFIG, 3);
        props.put(ProducerConfig.LINGER_MS_CONFIG, 10);

        log.info("Initializing Kafka Producer to publish on topic '{}'...", topic);
        try (KafkaProducer<String, String> producer = new KafkaProducer<>(props)) {
            while (running) {
                try {
                    double value = generateNextValue();
                    long now = System.currentTimeMillis();
                    DataPoint point = new DataPoint(now, "cpu-utilization", value);

                    String json = objectMapper.writeValueAsString(point);
                    ProducerRecord<String, String> record = new ProducerRecord<>(topic, point.getMetricName(), json);
                    
                    producer.send(record, (metadata, exception) -> {
                        if (exception != null) {
                            log.error("Failed to send record to Kafka: {}", exception.getMessage());
                        }
                    });

                    log.debug("Sent data point to Kafka: {} = {}", point.getMetricName(), value);

                    // Produce a data point every 500 ms
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    log.info("Producer loop interrupted. Stopping...");
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    log.error("Error in Data Producer: {}", e.getMessage(), e);
                    try {
                        Thread.sleep(2000); // Backoff on error
                    } catch (InterruptedException ie) {
                        log.info("Producer loop interrupted during backoff. Stopping...");
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        } finally {
            log.info("Kafka Producer stopped.");
        }
    }

    private double generateNextValue() {
        if (triggerSpike) {
            triggerSpike = false;
            // Generate a massive anomaly spike (e.g. CPU load jumps to 130%-150%)
            return 120.0 + random.nextDouble() * 30.0;
        }

        // Standard simulation: random walk with mean reversion to keep CPU load in realistic 40%-65% range
        double change = (random.nextDouble() - 0.5) * 4.0;
        baseValue += change;

        // Mean reversion bounds check
        if (baseValue < 40.0) {
            baseValue += 1.5;
        } else if (baseValue > 65.0) {
            baseValue -= 1.5;
        }

        // Clamp to physical ranges [0, 100] just in case
        baseValue = Math.max(0.0, Math.min(100.0, baseValue));
        return baseValue;
    }
}
