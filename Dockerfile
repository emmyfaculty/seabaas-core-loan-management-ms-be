FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /home/gradle/src

# Copy wrapper first for better caching
COPY gradlew /app/gradlew
COPY gradle /app/gradle
RUN chmod +x /app/gradlew

# (Optional) warm up Gradle dist so the next step doesn't re-download
RUN ./gradlew --no-daemon --version

# Now copy sources and build
COPY . /app
RUN ./gradlew clean build --no-daemon

# ---- Run stage (use JRE to keep it slim)
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

COPY --from=build /home/gradle/src/build/libs/*.jar app.jar

# Spring Boot defaults to 8080; change to 80 only if you set server.port=80
EXPOSE 80
COPY docker-entrypoint.sh /usr/local/bin/
RUN chmod +x /usr/local/bin/docker-entrypoint.sh
ENTRYPOINT ["/usr/local/bin/docker-entrypoint.sh"]
