FROM eclipse-temurin:17-jdk-alpine

WORKDIR /app
COPY src/main/java ./src/main/java
COPY src/main/resources ./src/main/resources

RUN mkdir -p out \
    && javac -d out $(find src/main/java -name "*.java") \
    && cp -r src/main/resources/* out/

EXPOSE 8080
CMD ["java", "-cp", "out", "com.campus.lostfound.Main"]
