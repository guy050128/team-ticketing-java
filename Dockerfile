FROM eclipse-temurin:17-jre
WORKDIR /app
COPY target/team-ticketing-0.1.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=50.0","-XX:InitialRAMPercentage=10.0","-XX:+UseSerialGC","-XX:ActiveProcessorCount=1","-jar","/app/app.jar"]
