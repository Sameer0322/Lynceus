FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY target/build-metrics-*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]
