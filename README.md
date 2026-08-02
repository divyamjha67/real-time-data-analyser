# Real-Time Data Analyzer ⚡📊

An end-to-end, high-throughput event-driven stream processing pipeline built with **Java 21**, **Apache Kafka**, and a **Real-Time Interactive Dashboard**. This system streams simulated system metric data, processes time-series events in real time using dynamic statistical sliding windows, detects anomalies via Z-score algorithm thresholds, and visualizes live telemetry in a web interface.

![Java](https://img.shields.io/badge/Java-21-orange.svg)
![Apache Kafka](https://img.shields.io/badge/Apache_Kafka-3.7.0-black?logo=apachekafka)
![Maven](https://img.shields.io/badge/Build-Maven-blue?logo=apachemaven)
![License](https://img.shields.io/badge/License-MIT-green.svg)

---

## 🌟 Key Features

- 🔄 **Real-Time Event Streaming**: Asynchronous telemetry streaming powered by Apache Kafka (`metrics-topic`).
- 📈 **Dynamic Sliding Window Statistics**: Calculates real-time mean ($\mu$) and standard deviation ($\sigma$) over a configurable rolling window size (default 50 data points).
- 🚨 **Z-Score Anomaly Detection**: Automatic anomaly flag detection whenever a telemetry metric deviates beyond a defined threshold ($Z > 2.5$).
- 💻 **Interactive Live Web Dashboard**: Chart.js visualization showing live system CPU utilization, rolling average trends, Z-scores, and real-time anomaly alerts.
- ⚡ **On-Demand Anomaly Simulation**: Trigger manual simulated load spikes directly from the web dashboard or REST API to test real-time alerting.
- 🛠️ **Automated PowerShell Orchestration**: Simple `run-all.ps1` script to spin up ZooKeeper, Kafka Broker, compile Java sources, and start the application seamlessly on Windows environments.

---

## 🏛️ System Architecture

```mermaid
graph TD
    subgraph Data Generation
        DP[DataProducer] -->|Publish JSON Telemetry| Kafka[(Apache Kafka Broker)]
    end

    subgraph Kafka Messaging
        Kafka -->|metrics-topic| SP[StreamProcessor]
    end

    subgraph Analytics Engine
        SP --> RW[RollingWindow]
        SP --> AD[AnomalyDetector]
        RW -->|Mean & StdDev| SP
        AD -->|Z-Score & Anomaly Status| SP
    end

    subgraph Real-Time Dashboard
        SP -->|Broadcast DataPoint| DS[DashboardServer]
        DS -->|REST APIs| UI[Web Frontend Chart.js]
        UI -->|POST /api/trigger-anomaly| DS
        DS -->|Inject Spike| DP
    end
```

---

## 📐 Mathematical Model & Anomaly Logic

The engine evaluates telemetry incoming data points $x_t$ against historical baseline metrics established in the sliding window.

1. **Rolling Mean ($\mu$)**:
   $$ \mu = \frac{1}{N} \sum_{i=1}^{N} x_i $$

2. **Rolling Standard Deviation ($\sigma$)**:
   $$ \sigma = \sqrt{\frac{1}{N} \sum_{i=1}^{N} (x_i - \mu)^2} $$

3. **Standardized Score (Z-Score)**:
   $$ Z = \frac{|x_t - \mu|}{\sigma} $$

*An anomaly is flagged if $Z > 2.5$ and the sliding window has collected at least 5 baseline points.*

---

## 🔌 API Endpoints

The embedded HTTP server (listening by default on port `8080`) provides the following REST endpoints:

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/` | Serves the interactive web dashboard (`index.html`) |
| `GET` | `/api/history` | Returns the recent time-series telemetry history (up to 100 points) |
| `GET` | `/api/anomalies` | Returns all detected anomaly events |
| `POST` \| `GET` | `/api/trigger-anomaly` | Queues an artificial CPU metric spike on the next producer cycle |

---

## 🛠️ Prerequisites

Before running the project, ensure you have the following installed:

- **Java Development Kit (JDK 21+)**
- **Apache Maven 3.8+**
- **Apache Kafka 3.7.0** (with ZooKeeper)
- **PowerShell 5.1+ / PowerShell Core** (for script execution on Windows)

---

## 🚀 Quick Start & Running

### Option 1: Automated Script (Recommended for Windows)

Run the full pipeline (ZooKeeper + Kafka Broker + Java Stream App) with a single command:

```powershell
.\run-all.ps1
```

Once started, open your browser and navigate to:
👉 **[http://localhost:8080](http://localhost:8080)**

---

### Option 2: Manual Step-by-Step

1. **Start ZooKeeper**:
   ```cmd
   .\bin\windows\zookeeper-server-start.bat config\zookeeper.properties
   ```

2. **Start Kafka Broker**:
   ```cmd
   .\bin\windows\kafka-server-start.bat config\server.properties
   ```

3. **Build & Run Java App**:
   ```bash
   mvn clean compile exec:java -Dexec.mainClass="com.analyzer.App"
   ```

---

## 📂 Directory Structure

```
Real time data analyser/
├── config/                  # Kafka & ZooKeeper property configurations
├── data/                    # Managed runtime logs & offset data
├── logs/                    # Output logs for Kafka & ZooKeeper processes
├── src/
│   └── main/
│       ├── java/com/analyzer/
│       │   ├── App.java                   # Main entry point & Orchestrator
│       │   ├── consumer/
│       │   │   └── StreamProcessor.java   # Kafka Consumer & Analytics Processor
│       │   ├── model/
│       │   │   └── DataPoint.java         # Telemetry Data Object
│       │   ├── producer/
│       │   │   └── DataProducer.java      # Kafka Producer & Metric Simulator
│       │   ├── statistics/
│       │   │   ├── AnomalyDetector.java   # Z-score computation logic
│       │   │   └── RollingWindow.java     # Sliding window queue
│       │   └── web/
│       │       └── DashboardServer.java   # Embedded HTTP Server & REST API
│       └── resources/web/                 # Web Dashboard Assets
│           ├── index.html                 # Frontend Dashboard markup
│           ├── style.css                  # UI Stylesheet
│           └── app.js                     # Chart.js visualization logic
├── pom.xml                  # Maven Project Dependencies
├── run-all.ps1              # Automated PowerShell launcher
├── start-kafka.ps1          # Cluster startup helper
└── stop-kafka.ps1           # Cluster shutdown helper
```

---

## 📝 License

This project is open source and available under the [MIT License](LICENSE).
