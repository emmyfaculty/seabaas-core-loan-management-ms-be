FROM ghcr.io/bepeerless/gradle-base-image:8.5-jdk17 AS build

COPY --chown=gradle:gradle . /home/gradle/src
WORKDIR /home/gradle/src

RUN gradle clean bootJar --no-daemon --info

FROM ghcr.io/bepeerless/java-distroless-image:17 AS final

WORKDIR /app

ENV SERVER_PORT=8080

COPY --from=build --chown=nonroot:nonroot /home/gradle/src/build/libs/*.jar /app/app.jar

EXPOSE 8080

USER nonroot

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=80.0", "-XX:-OmitStackTraceInFastThrow", "-XX:+HeapDumpOnOutOfMemoryError", "-XX:HeapDumpPath=/tmp/oom.bin", "-XX:+UseG1GC", "-Dserver.port=8080", "-jar", "/app/app.jar"]
