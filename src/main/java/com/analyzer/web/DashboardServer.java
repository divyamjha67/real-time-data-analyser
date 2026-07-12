package com.analyzer.web;

import com.analyzer.model.DataPoint;
import com.analyzer.producer.DataProducer;
import com.analyzer.consumer.StreamProcessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class DashboardServer implements StreamProcessor.DataPointListener {
    private static final Logger log = LoggerFactory.getLogger(DashboardServer.class);
    private final int port;
    private final List<DataPoint> history;
    private final List<DataPoint> anomalies;
    private final int maxHistorySize = 100;
    private final ObjectMapper objectMapper;
    private HttpServer server;
    private DataProducer producer; // Reference to trigger manual anomalies

    public DashboardServer(int port) {
        this.port = port;
        this.history = Collections.synchronizedList(new ArrayList<>());
        this.anomalies = Collections.synchronizedList(new ArrayList<>());
        this.objectMapper = new ObjectMapper();
    }

    public void setProducer(DataProducer producer) {
        this.producer = producer;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        
        // Setup API routes
        server.createContext("/api/history", new HistoryHandler());
        server.createContext("/api/anomalies", new AnomaliesHandler());
        server.createContext("/api/trigger-anomaly", new TriggerAnomalyHandler());
        
        // Setup Static Web Assets routes
        server.createContext("/", new StaticFileHandler());
        
        // Single thread is sufficient for local development, 
        // but we can set null executor to use default execution.
        server.setExecutor(null);
        server.start();
        log.info("Dashboard Server started on http://localhost:{}", port);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            log.info("Dashboard Server stopped.");
        }
    }

    @Override
    public void onDataPointProcessed(DataPoint dp) {
        // Add to history
        synchronized (history) {
            if (history.size() >= maxHistorySize) {
                history.remove(0);
            }
            history.add(dp);
        }

        // Add to anomalies if flagged
        if (dp.isAnomaly()) {
            synchronized (anomalies) {
                if (anomalies.size() >= 30) {
                    anomalies.remove(0);
                }
                anomalies.add(dp);
            }
        }
    }

    // --- HTTP HANDLERS ---

    private class HistoryHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method Not Allowed");
                return;
            }
            
            List<DataPoint> copy;
            synchronized (history) {
                copy = new ArrayList<>(history);
            }
            
            String json = objectMapper.writeValueAsString(copy);
            sendJsonResponse(exchange, 200, json);
        }
    }

    private class AnomaliesHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method Not Allowed");
                return;
            }
            
            List<DataPoint> copy;
            synchronized (anomalies) {
                copy = new ArrayList<>(anomalies);
            }
            
            String json = objectMapper.writeValueAsString(copy);
            sendJsonResponse(exchange, 200, json);
        }
    }

    private class TriggerAnomalyHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // Support both POST and GET for simple development access
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod()) && !"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendResponse(exchange, 405, "Method Not Allowed");
                return;
            }

            if (producer != null) {
                producer.triggerAnomalySpike();
                String response = "{\"status\":\"success\", \"message\":\"Anomaly spike queued.\"}";
                sendJsonResponse(exchange, 200, response);
            } else {
                String response = "{\"status\":\"error\", \"message\":\"Producer not registered.\"}";
                sendJsonResponse(exchange, 500, response);
            }
        }
    }

    private class StaticFileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            
            // Default to index.html
            if (path.equals("/")) {
                path = "/index.html";
            }

            String resourcePath = "/web" + path;
            InputStream is = getClass().getResourceAsStream(resourcePath);
            
            if (is == null) {
                sendResponse(exchange, 404, "File Not Found: " + path);
                return;
            }

            byte[] bytes;
            try (is) {
                bytes = is.readAllBytes();
            }

            String contentType = getContentType(path);
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }

        private String getContentType(String path) {
            if (path.endsWith(".html")) return "text/html; charset=utf-8";
            if (path.endsWith(".css")) return "text/css; charset=utf-8";
            if (path.endsWith(".js")) return "application/javascript; charset=utf-8";
            if (path.endsWith(".png")) return "image/png";
            if (path.endsWith(".ico")) return "image/x-icon";
            return "text/plain; charset=utf-8";
        }
    }

    // --- HELPER METHODS ---

    private void sendResponse(HttpExchange exchange, int statusCode, String responseText) throws IOException {
        byte[] bytes = responseText.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendJsonResponse(HttpExchange exchange, int statusCode, String json) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        // Add CORS headers to enable easier testing
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
