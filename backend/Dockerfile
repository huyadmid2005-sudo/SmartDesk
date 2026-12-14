FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY src ./src
COPY docker/Healthcheck.java /src/Healthcheck.java
RUN javac -d /src /src/Healthcheck.java
RUN mvn -B -DskipTests package && mkdir /out && cp $(find target -maxdepth 1 -name '*.jar' ! -name '*-sources.jar' ! -name '*-javadoc.jar' | head -1) /out/app.jar
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN mkdir uploads && chown -R 10001:10001 /app
COPY --from=build /out/app.jar app.jar
COPY --from=build /src/Healthcheck.class /app/Healthcheck.class
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
