FROM gradle AS build
COPY --chown=gradle:gradle . /home/gradle/src
WORKDIR /home/gradle/src
RUN gradle build --no-daemon 

FROM eclipse-temurin:17-jdk-jammy

ARG JAR_FILE=/home/gradle/src/build/libs/*.jar
ARG PROFILE=${BUILDTIME_ARGS}

# RUN mkdir /app
COPY --from=build ${JAR_FILE} app.jar
EXPOSE 80
ENTRYPOINT ["java", "-XX:+UnlockExperimentalVMOptions", "-Xms768m -Xmx4g", "-XX:+UseG1GC",   "-Dserver.port=80",  "-jar","/app.jar"]
