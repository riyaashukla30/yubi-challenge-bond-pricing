FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
COPY tests tests
# Compiles, runs all tests and packages the jar.
RUN mvn -B -q verify

FROM eclipse-temurin:21.0.5_11-jre
WORKDIR /app
COPY --from=build /app/target/app.jar app.jar
COPY --from=build /app/target/classes classes
EXPOSE 8080
CMD ["java", "-cp", "classes", "com.riya.bond.Demo"]
