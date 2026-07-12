// State variables
let telemetryChart;
let lastTimestamp = 0;

// Initialize when DOM loads
document.addEventListener("DOMContentLoaded", () => {
    initChart();
    setupListeners();
    // Poll endpoints
    pollHistory();
    pollAnomalies();
    setInterval(pollHistory, 500); // Quick poll for real-time smoothness
    setInterval(pollAnomalies, 2000); // Slower poll for log updates
});

// Setup click listener for triggering anomaly
function setupListeners() {
    const btn = document.getElementById("btn-trigger-anomaly");
    btn.addEventListener("click", () => {
        btn.disabled = true;
        const originalText = btn.innerHTML;
        btn.innerHTML = `<i class="fa-solid fa-spinner fa-spin"></i> Triggering...`;
        
        fetch("/api/trigger-anomaly")
            .then(res => res.json())
            .then(data => {
                console.log("Anomaly trigger response:", data);
                setTimeout(() => {
                    btn.disabled = false;
                    btn.innerHTML = originalText;
                }, 1000);
            })
            .catch(err => {
                console.error("Error triggering anomaly:", err);
                btn.disabled = false;
                btn.innerHTML = originalText;
            });
    });
}

// Initialize Chart.js
function initChart() {
    const ctx = document.getElementById("telemetryChart").getContext("2d");
    
    // Chart configurations
    telemetryChart = new Chart(ctx, {
        type: 'line',
        data: {
            labels: [],
            datasets: [
                {
                    label: 'Raw Telemetry (CPU %)',
                    data: [],
                    borderColor: '#3b82f6',
                    backgroundColor: 'rgba(59, 130, 246, 0.05)',
                    borderWidth: 2,
                    tension: 0.25,
                    fill: true,
                    pointRadius: 0,
                    pointHoverRadius: 5
                },
                {
                    label: 'Rolling Average',
                    data: [],
                    borderColor: '#f59e0b',
                    borderWidth: 2,
                    borderDash: [5, 5],
                    fill: false,
                    pointRadius: 0
                },
                {
                    label: '+2.5σ Bound',
                    data: [],
                    borderColor: 'rgba(168, 85, 247, 0.4)',
                    borderWidth: 1,
                    borderDash: [3, 6],
                    fill: false,
                    pointRadius: 0
                },
                {
                    label: '-2.5σ Bound',
                    data: [],
                    borderColor: 'rgba(168, 85, 247, 0.4)',
                    borderWidth: 1,
                    borderDash: [3, 6],
                    fill: false,
                    pointRadius: 0
                },
                {
                    label: 'Anomaly Flagged',
                    data: [],
                    borderColor: '#ef4444',
                    backgroundColor: '#ef4444',
                    borderWidth: 0,
                    pointRadius: 6,
                    pointHoverRadius: 8,
                    showLine: false // Scatter style points only
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: {
                    display: false // We use our own customized header legend
                },
                tooltip: {
                    mode: 'index',
                    intersect: false,
                    backgroundColor: 'rgba(15, 22, 42, 0.95)',
                    titleColor: '#f8fafc',
                    bodyColor: '#94a3b8',
                    borderColor: 'rgba(255,255,255,0.1)',
                    borderWidth: 1
                }
            },
            scales: {
                x: {
                    grid: {
                        color: 'rgba(255, 255, 255, 0.03)'
                    },
                    ticks: {
                        color: '#94a3b8',
                        font: {
                            family: 'Outfit',
                            size: 10
                        },
                        maxRotation: 0,
                        autoSkip: true,
                        maxTicksLimit: 12
                    }
                },
                y: {
                    min: 0,
                    max: 160,
                    grid: {
                        color: 'rgba(255, 255, 255, 0.03)'
                    },
                    ticks: {
                        color: '#94a3b8',
                        font: {
                            family: 'Outfit',
                            size: 11
                        }
                    }
                }
            }
        }
    });
}

// Format timestamp to HH:mm:ss
function formatTime(timestamp) {
    const d = new Date(timestamp);
    const h = String(d.getHours()).padStart(2, '0');
    const m = String(d.getMinutes()).padStart(2, '0');
    const s = String(d.getSeconds()).padStart(2, '0');
    return `${h}:${m}:${s}`;
}

// Poll History endpoint
function pollHistory() {
    fetch("/api/history")
        .then(res => res.json())
        .then(data => {
            if (!data || data.length === 0) return;

            // Extract values for Chart and Cards
            const labels = [];
            const rawVals = [];
            const rollingAvgs = [];
            const upperBounds = [];
            const lowerBounds = [];
            const anomalyMarkers = [];

            data.forEach(pt => {
                labels.push(formatTime(pt.timestamp));
                rawVals.push(pt.value);
                rollingAvgs.push(pt.rollingAverage);
                
                // standard deviation envelope: +/- 2.5 * stdDev
                const upper = pt.rollingAverage + (2.5 * pt.standardDeviation);
                const lower = Math.max(0, pt.rollingAverage - (2.5 * pt.standardDeviation));
                upperBounds.push(upper);
                lowerBounds.push(lower);

                if (pt.anomaly) {
                    anomalyMarkers.push(pt.value);
                } else {
                    anomalyMarkers.push(null); // No dot
                }
            });

            // Update UI card with latest point
            const latest = data[data.length - 1];
            
            // Check if timestamp is updated to prevent jittery changes
            if (latest.timestamp !== lastTimestamp) {
                lastTimestamp = latest.timestamp;
                updateStatsPanel(latest);
            }

            // Update Chart.js
            telemetryChart.data.labels = labels;
            telemetryChart.data.datasets[0].data = rawVals;
            telemetryChart.data.datasets[1].data = rollingAvgs;
            telemetryChart.data.datasets[2].data = upperBounds;
            telemetryChart.data.datasets[3].data = lowerBounds;
            telemetryChart.data.datasets[4].data = anomalyMarkers;
            telemetryChart.update('none'); // Update without animation for performance
        })
        .catch(err => console.error("Error polling history:", err));
}

// Update the statistics panel and status banners
function updateStatsPanel(latest) {
    const valText = document.getElementById("current-value");
    const avgText = document.getElementById("rolling-avg");
    const stdText = document.getElementById("std-dev");
    const zScoreText = document.getElementById("z-score");
    const valCard = document.getElementById("current-val-card");
    const sysStatus = document.getElementById("system-status");

    // Formatted strings
    valText.textContent = latest.value.toFixed(2);
    avgText.textContent = latest.rollingAverage.toFixed(2);
    stdText.textContent = latest.standardDeviation.toFixed(2);
    zScoreText.textContent = latest.zScore.toFixed(2);

    // Apply anomaly alert classes
    if (latest.anomaly) {
        valCard.classList.add("anomaly-active");
        
        // Status light
        const indicator = sysStatus.querySelector(".status-indicator");
        const statusText = sysStatus.querySelector(".status-text");
        indicator.className = "status-indicator anomalous";
        statusText.textContent = "ANOMALY DETECTED!";
        statusText.style.color = "#ef4444";
    } else {
        valCard.classList.remove("anomaly-active");

        // Status light
        const indicator = sysStatus.querySelector(".status-indicator");
        const statusText = sysStatus.querySelector(".status-text");
        indicator.className = "status-indicator active";
        statusText.textContent = "SYSTEM HEALTHY";
        statusText.style.color = "";
    }
}

// Poll Anomalies endpoint to update log table
function pollAnomalies() {
    fetch("/api/anomalies")
        .then(res => res.json())
        .then(data => {
            const tableBody = document.getElementById("anomalies-log-body");
            const countBadge = document.getElementById("anomaly-count");

            if (!data || data.length === 0) {
                tableBody.innerHTML = `
                    <tr class="no-anomalies-row">
                        <td colspan="7">No anomalies detected yet. System is operating normally.</td>
                    </tr>`;
                countBadge.textContent = "0 Detected";
                countBadge.className = "badge badge-alert-count";
                return;
            }

            // Update badge count
            countBadge.textContent = `${data.length} Detected`;
            countBadge.className = "badge badge-alert-count";

            // Render table rows (most recent first)
            const rows = data.slice().reverse().map(pt => {
                const dateStr = new Date(pt.timestamp).toLocaleTimeString();
                return `
                    <tr class="anomaly-row">
                        <td>${dateStr}</td>
                        <td>${pt.metricName}</td>
                        <td><strong>${pt.value.toFixed(2)}%</strong></td>
                        <td>${pt.rollingAverage.toFixed(2)}%</td>
                        <td><span class="cell-badge">${pt.zScore.toFixed(2)}</span></td>
                        <td>&gt; ±2.5σ</td>
                        <td><span style="color: #ef4444;"><i class="fa-solid fa-bell"></i> Logged Alert</span></td>
                    </tr>
                `;
            });

            tableBody.innerHTML = rows.join("");
        })
        .catch(err => console.error("Error polling anomalies:", err));
}
