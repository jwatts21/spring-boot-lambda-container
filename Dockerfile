# 1. Build the jar and run the tests.
FROM public.ecr.aws/docker/library/maven:3.9-amazoncorretto-25 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q package

# 2. The web server. This image runs on Lambda, ECS or your computer.
FROM public.ecr.aws/docker/library/amazoncorretto:25 AS app
# The one line for Lambda: the adapter turns Lambda events into web requests. Other hosts ignore it.
COPY --from=public.ecr.aws/awsguru/aws-lambda-adapter:1.1.0 /lambda-adapter /opt/extensions/lambda-adapter
COPY --from=build /build/target/loan-api.jar /app/loan-api.jar
USER 1000
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/loan-api.jar"]

# 3. For tests only: the same image, started by AWS's local Lambda emulator.
FROM app AS lambda-local
COPY --from=public.ecr.aws/lambda/java:25 /usr/local/bin/aws-lambda-rie /usr/local/bin/aws-lambda-rie
ENTRYPOINT ["/usr/local/bin/aws-lambda-rie", "java", "-jar", "/app/loan-api.jar"]

# The last stage is the default, so a plain "docker build ." gives the web server.
FROM app
