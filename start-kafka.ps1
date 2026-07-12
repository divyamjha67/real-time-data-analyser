$toolsPath = "c:\Users\djha8\OneDrive\Documents\JAVA\tools\kafka_2.13-3.7.0"
$projectDir = "c:\Users\djha8\OneDrive\Documents\JAVA\Real time data analyser"

$env:KAFKA_HEAP_OPTS = "-Xmx512M -Xms512M"

# Ensure data and logs directories exist
$dataZoo = Join-Path $projectDir "data\zookeeper"
$dataKafka = Join-Path $projectDir "data\kafka-logs"
$logsDir = Join-Path $projectDir "logs"

if (-not (Test-Path $dataZoo)) { New-Item -ItemType Directory -Path $dataZoo | Out-Null }
if (-not (Test-Path $dataKafka)) { New-Item -ItemType Directory -Path $dataKafka | Out-Null }
if (-not (Test-Path $logsDir)) { New-Item -ItemType Directory -Path $logsDir | Out-Null }

Write-Host "Starting ZooKeeper..."
$zooProc = Start-Process -FilePath "$toolsPath\bin\windows\zookeeper-server-start.bat" `
                         -ArgumentList "config\zookeeper.properties" `
                         -WorkingDirectory $projectDir `
                         -NoNewWindow `
                         -RedirectStandardOutput "$logsDir\zookeeper.log" `
                         -RedirectStandardError "$logsDir\zookeeper-error.log" `
                         -PassThru

# Wait for ZooKeeper to bind to port 2181
Write-Host "Waiting for ZooKeeper to initialize on port 2181..."
$zooReady = $false
for ($i = 0; $i -lt 15; $i++) {
    Start-Sleep -Seconds 1
    if (Get-NetTCPConnection -LocalPort 2181 -ErrorAction SilentlyContinue) {
        $zooReady = $true
        break
    }
}

if (-not $zooReady) {
    Write-Warning "ZooKeeper port 2181 not active yet, but proceeding to start Kafka..."
} else {
    Write-Host "ZooKeeper is up!"
}

Write-Host "Starting Kafka Broker..."
$kafkaProc = Start-Process -FilePath "$toolsPath\bin\windows\kafka-server-start.bat" `
                           -ArgumentList "config\server.properties" `
                           -WorkingDirectory $projectDir `
                           -NoNewWindow `
                           -RedirectStandardOutput "$logsDir\kafka.log" `
                           -RedirectStandardError "$logsDir\kafka-error.log" `
                           -PassThru

# Wait for Kafka to bind to port 9092
Write-Host "Waiting for Kafka to initialize on port 9092..."
$kafkaReady = $false
for ($i = 0; $i -lt 20; $i++) {
    Start-Sleep -Seconds 1
    if (Get-NetTCPConnection -LocalPort 9092 -ErrorAction SilentlyContinue) {
        $kafkaReady = $true
        break
    }
}

if ($kafkaReady) {
    Write-Host "Kafka Broker is up and running successfully!"
} else {
    Write-Warning "Kafka Broker did not bind to port 9092 within 20 seconds. Check logs in logs\kafka-error.log"
}
