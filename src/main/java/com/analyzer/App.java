package com.analyzer;

import com.analyzer.consumer.StreamProcessor;
import com.analyzer.producer.DataProducer;
import com.analyzer.web.DashboardServer;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.Properties;

public class App {
    private static final Logger log = LoggerFactory.getLogger(App.class);

    private static final String BOOTSTRAP_SERVERS = "localhost:9092";
    private static final String TOPIC_NAME = "metrics-topic";
    private static final int PORT = 8080;
    private static final int ROLLING_WINDOW_SIZE = 50;
    private static final double ANOMALY_Z_THRESHOLD = 2.5;

    public static void main(String[] args) {
        log.info("=========================================================");
        log.info("Starting Real-Time Data Analyzer Stream Processing...");
        log.info("=========================================================");

        // 1. Programmatically create Kafka topic if it doesn't exist
        createTopicIfNotExists(BOOTSTRAP_SERVERS, TOPIC_NAME);

        // 2. Initialize Dashboard Server
        DashboardServer server = new DashboardServer(PORT);

        // 3. Initialize Stream Processor (Consumer)
        StreamProcessor processor = new StreamProcessor(
                BOOTSTRAP_SERVERS,
                TOPIC_NAME,
                ROLLING_WINDOW_SIZE,
                ANOMALY_Z_THRESHOLD
        );
        processor.registerListener(server);

        // 4. Initialize Data Producer
        DataProducer producer = new DataProducer(BOOTSTRAP_SERVERS, TOPIC_NAME);
        server.setProducer(producer);

        // 5. Start Dashboard HTTP Server
        try {
            server.start();
        } catch (Exception e) {
            log.error("Failed to start Dashboard Web Server: {}", e.getMessage(), e);
            System.exit(1);
        }

        // 6. Start Stream Processor (Consumer) and Data Producer Threads
        Thread processorThread = new Thread(processor, "StreamProcessor-Thread");
        Thread producerThread = new Thread(producer, "DataProducer-Thread");

        processorThread.start();
        producerThread.start();

        log.info("Pipeline running. Telemetry visualizer available at http://localhost:{}", PORT);

        // 7. Add Shutdown Hook for clean resource cleanup
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutdown signal received. Stopping services...");
            
            producer.stop();
            processor.stop();
            server.stop();

            try {
                producerThread.join(2000);
                processorThread.join(2000);
            } catch (InterruptedException e) {
                log.warn("Shutdown hook interrupted: {}", e.getMessage());
                Thread.currentThread().interrupt();
            }

            log.info("Shutdown completed. Goodbye!");
        }, "Shutdown-Hook-Thread"));
    }

    private static void createTopicIfNotExists(String bootstrapServers, String topicName) {
        Properties adminProps = new Properties();
        adminProps.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);

        log.info("Checking Kafka topic '{}' status on server '{}'...", topicName, bootstrapServers);
        try (AdminClient adminClient = AdminClient.create(adminProps)) {
            boolean topicExists = adminClient.listTopics().names().get().contains(topicName);
            if (!topicExists) {
                log.info("Topic '{}' does not exist. Creating it programmatically...", topicName);
                NewTopic newTopic = new NewTopic(topicName, 1, (short) 1);
                adminClient.createTopics(Collections.singletonList(newTopic)).all().get();
                log.info("Topic '{}' created successfully.", topicName);
            } else {
                log.info("Topic '{}' already exists. Reusing existing topic.", topicName);
            }
        } catch (Exception e) {
            log.warn("Could not check or pre-create topic via AdminClient (is Kafka Broker running?): {}", e.getMessage());
            log.warn("Proceeding. Kafka will attempt auto-topic creation upon first message.");
        }
    }
}
