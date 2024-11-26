#!/bin/sh

# Execute the Java application
exec java -XX:MaxRAMPercentage=80.0 -XX:-OmitStackTraceInFastThrow -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/dumps/oom.bin -XX:+UseG1GC -Dserver.port=80 -jar /app.jar

