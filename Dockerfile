FROM gradle:8.5-jdk17 as build
COPY --chown=gradle:gradle . /home/gradle/src
WORKDIR /home/gradle/src
RUN gradle build --no-daemon 

FROM eclipse-temurin:17-jdk-jammy

ARG JAR_FILE=/home/gradle/src/build/libs/*.jar
ARG PROFILE=${BUILDTIME_ARGS}

# RUN mkdir /app
COPY --from=build ${JAR_FILE} app.jar
EXPOSE 80

# Copy the entrypoint script
COPY docker-entrypoint.sh /usr/local/bin/

# Make the script executable
RUN chmod +x /usr/local/bin/docker-entrypoint.sh

# Set the entrypoint to the script
ENTRYPOINT ["/usr/local/bin/docker-entrypoint.sh"]

#ENTRYPOINT ["java", "-XX:+UnlockExperimentalVMOptions", "-Xms768M -Xmx1024M", "-XX:+UseG1GC",   "-Dserver.port=80",  "-jar","/app.jar"]
