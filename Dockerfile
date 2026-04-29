FROM ghcr.io/bepeerless/gradle-base-image:8.5-jdk17 AS build

WORKDIR /home/gradle/src

COPY --chown=gradle:gradle settings.gradle build.gradle ./
RUN gradle dependencies --no-daemon --console=plain

COPY --chown=gradle:gradle src/main/java ./src/main/java
COPY --chown=gradle:gradle src/main/resources ./src/main/resources

RUN find src/main/resources -maxdepth 1 -name 'application*.yml' -exec sed -i \
        -e 's#\(password:\s*\${[^:}]*:\)[^}]*}#\1REDACTED}#gi' \
        -e 's#\(secret:\s*\${[^:}]*:\)[^}]*}#\1REDACTED}#gi' \
        -e 's#\(url:\s*\${[^:}]*:\)[^}]*}#\1REDACTED}#gi' \
        -e 's#\(datasource\.url:\s*\${[^:}]*:\)[^}]*}#\1REDACTED}#gi' \
        -e 's#\(api[-_]key:\s*\${[^:}]*:\)[^}]*}#\1REDACTED}#gi' \
        -e 's#\(private[-_]key:\s*\${[^:}]*:\)[^}]*}#\1REDACTED}#gi' \
        -e 's#\(token:\s*\${[^:}]*:\)[^}]*}#\1REDACTED}#gi' \
        {} +

RUN gradle clean bootJar --no-daemon --console=plain -x test && \
    mkdir -p /home/gradle/publish && \
    cp build/libs/*.jar /home/gradle/publish/app.jar

FROM ghcr.io/bepeerless/java-distroless-image:17 AS final

WORKDIR /app

ENV SERVER_PORT=8080
# ENV SPRING_PROFILES_ACTIVE=prod
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=80.0 -XX:-OmitStackTraceInFastThrow -XX:+UseG1GC"

COPY --from=build --chown=nonroot:nonroot /home/gradle/publish/app.jar /app/app.jar

EXPOSE 8080

USER nonroot

ENTRYPOINT ["java", "-Dserver.port=8080", "-jar", "/app/app.jar"]
