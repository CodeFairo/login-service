FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /build

COPY pom.xml ./
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package \
    -DskipTests \
    -Dquarkus.package.jar.enabled=true \
    -Dquarkus.package.jar.type=fast-jar

FROM eclipse-temurin:21-jre-alpine

WORKDIR /deployments

COPY --from=build /build/target/quarkus-app/ ./

EXPOSE 8080

CMD ["java", "-jar", "quarkus-run.jar"]
