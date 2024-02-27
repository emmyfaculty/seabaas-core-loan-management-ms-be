FROM ghcr.io/sterling-retailcore-team/java-base-image:17.0
ARG JAR_FILE=build/libs/*.jar
COPY ${JAR_FILE} app.jar
ENTRYPOINT ["java","-jar","/app.jar"]