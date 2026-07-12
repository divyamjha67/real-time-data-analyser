$toolsPath = "c:\Users\djha8\OneDrive\Documents\JAVA\tools\kafka_2.13-3.7.0"
$mavenPath = "c:\Users\djha8\OneDrive\Documents\JAVA\tools\apache-maven-3.9.6\bin\mvn.cmd"
$projectDir = "c:\Users\djha8\OneDrive\Documents\JAVA\Real time data analyser"

# Ensure data and logs directories exist (wiping old data to avoid stale sessions)
$dataZoo = Join-Path $projectDir "data\zookeeper"
$dataKafka = Join-Path $projectDir "data\kafka-logs"
$logsDir = Join-Path $projectDir "logs"

if (Test-Path $dataZoo) { Remove-Item -Path $dataZoo -Recurse -Force -ErrorAction SilentlyContinue }
if (Test-Path $dataKafka) { Remove-Item -Path $dataKafka -Recurse -Force -ErrorAction SilentlyContinue }

New-Item -ItemType Directory -Path $dataZoo | Out-Null
New-Item -ItemType Directory -Path $dataKafka | Out-Null
if (-not (Test-Path $logsDir)) { New-Item -ItemType Directory -Path $logsDir | Out-Null }

# Set Heap limits to prevent wmic errors and optimize memory
$env:KAFKA_HEAP_OPTS = "-Xmx512M -Xms512M"

Write-Host "=========================================="
Write-Host "Starting ZooKeeper Server..."
Write-Host "=========================================="
$zooProc = Start-Process -FilePath "$toolsPath\bin\windows\zookeeper-server-start.bat" `
                         -ArgumentList "config\zookeeper.properties" `
                         -WorkingDirectory $projectDir `
                         -NoNewWindow `
                         -RedirectStandardOutput "$logsDir\zookeeper.log" `
                         -RedirectStandardError "$logsDir\zookeeper-error.log" `
                         -PassThru

# Wait 5 seconds for ZooKeeper to bind
Write-Host "Waiting 5 seconds for ZooKeeper..."
Start-Sleep -Seconds 5

Write-Host "=========================================="
Write-Host "Starting Kafka Broker..."
Write-Host "=========================================="
$kafkaProc = Start-Process -FilePath "$toolsPath\bin\windows\kafka-server-start.bat" `
                           -ArgumentList "config\server.properties" `
                           -WorkingDirectory $projectDir `
                           -NoNewWindow `
                           -RedirectStandardOutput "$logsDir\kafka.log" `
                           -RedirectStandardError "$logsDir\kafka-error.log" `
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
if ($zooReady) { Write-Host "ZooKeeper is listening on port 2181." } else { Write-Warning "ZooKeeper port 2181 is NOT active!" }

# Wait for Kafka to bind to port 9092
Write-Host "Waiting for Kafka to initialize on port 9092..."
$kafkaReady = $false
for ($i = 0; $i -lt 25; $i++) {
    Start-Sleep -Seconds 1
    if (Get-NetTCPConnection -LocalPort 9092 -ErrorAction SilentlyContinue) {
        $kafkaReady = $true
        break
    }
}
if ($kafkaReady) { Write-Host "Kafka is listening on port 9092." } else { Write-Warning "Kafka port 9092 is NOT active!" }

Write-Host "=========================================="
Write-Host "Starting Real-Time Data Analyzer Java App..."
Write-Host "=========================================="
# Execute maven blocker
& $mavenPath exec:java "-Dexec.mainClass=com.analyzer.App"

Write-Host "Java App exited. Cleaning up processes..."
# Clean up
if ($kafkaProc -and -not $kafkaProc.HasExited) { Stop-Process -Id $kafkaProc.Id -Force }
if ($zooProc -and -not $zooProc.HasExited) { Stop-Process -Id $zooProc.Id -Force }
Write-Host "Cleaned up background processes."
