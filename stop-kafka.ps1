$toolsPath = "c:\Users\djha8\OneDrive\Documents\JAVA\tools\kafka_2.13-3.7.0"

Write-Host "Stopping Kafka Broker gracefully..."
Start-Process -FilePath "$toolsPath\bin\windows\kafka-server-stop.bat" -NoNewWindow -Wait -ErrorAction SilentlyContinue
Start-Sleep -Seconds 2

Write-Host "Stopping ZooKeeper gracefully..."
Start-Process -FilePath "$toolsPath\bin\windows\zookeeper-server-stop.bat" -NoNewWindow -Wait -ErrorAction SilentlyContinue
Start-Sleep -Seconds 2

# Force kill if still running
$kafkaConn = Get-NetTCPConnection -LocalPort 9092 -ErrorAction SilentlyContinue
if ($kafkaConn) {
    Write-Host "Forcing Kafka process (PID $($kafkaConn[0].OwningProcess)) to stop..."
    Stop-Process -Id $kafkaConn[0].OwningProcess -Force -ErrorAction SilentlyContinue
}

$zooConn = Get-NetTCPConnection -LocalPort 2181 -ErrorAction SilentlyContinue
if ($zooConn) {
    Write-Host "Forcing ZooKeeper process (PID $($zooConn[0].OwningProcess)) to stop..."
    Stop-Process -Id $zooConn[0].OwningProcess -Force -ErrorAction SilentlyContinue
}

Write-Host "Cleaned up Kafka and ZooKeeper processes."
