FROM eclipse-temurin:21-jdk-jammy
VOLUME /tmp
ARG JAR_FILE=target/metering-0.0.1-SNAPSHOT.jar
COPY ${JAR_FILE} /app.jar
COPY src/main/resources /app/resources
ENTRYPOINT ["java","-Dspring.profiles.active=prod","-Dspring.liquibase.change-log=classpath:/db/changelog/db.changelog-master.yaml","-jar","/app.jar"]
