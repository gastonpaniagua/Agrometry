FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
# Los tests corren en CI: necesitan Docker para levantar PostGIS y Mosquitto.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests && mv target/agrometry-backend-*.jar app.jar

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN adduser -S -H agrometry
COPY --from=build /build/app.jar app.jar
USER agrometry
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
