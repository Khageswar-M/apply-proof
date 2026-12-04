# Stage 1: Build and execute centralized tests
FROM maven:3.9.11-eclipse-temurin-21 AS test

WORKDIR /app
COPY . .

RUN mvn -B -pl apply-proof-testing -am clean install -DskipTests -Dspring-boot.repackage.skip=true
RUN mvn -B -pl apply-proof-testing verify