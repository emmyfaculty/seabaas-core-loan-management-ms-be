#!/bin/sh

# Initialize MEMORY_LIMIT_IN_BYTES
MEMORY_LIMIT_IN_BYTES=""

# Check for cgroup v2
if [[ -f /sys/fs/cgroup/memory.max ]]; then
    MEMORY_LIMIT_IN_BYTES=$(cat /sys/fs/cgroup/memory.max)
# Check for cgroup v1
elif [[ -f /sys/fs/cgroup/memory/memory.limit_in_bytes ]]; then
    MEMORY_LIMIT_IN_BYTES=$(cat /sys/fs/cgroup/memory/memory.limit_in_bytes)
else
    # otherwise let's set it to 1GB to be safe
    MEMORY_LIMIT_IN_BYTES=524288000
fi

# Convert the memory limit to MB
MEMORY_LIMIT_IN_MB=$(expr $MEMORY_LIMIT_IN_BYTES / 1024 / 1024)

# Set the heap size to 75% of the available memory
HEAP_SIZE=$(expr $MEMORY_LIMIT_IN_MB \* 50 / 100)

# Set the heap size to 75% of the available memory
MIN_HEAP_SIZE=$(expr $MEMORY_LIMIT_IN_MB \* 25 / 100)

# Set JVM options with the calculated heap size
export JAVA_OPTS="-Xms${MIN_HEAP_SIZE}m -Xmx${HEAP_SIZE}m"

# Execute the Java application
exec java $JAVA_OPTS -XX:-OmitStackTraceInFastThrow -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/dumps/oom.bin -XX:+UseG1GC -Dserver.port=80 -jar /app.jar