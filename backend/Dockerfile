FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre-jammy

RUN apt-get update \
    && apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-eng \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system app \
    && useradd --system --gid app --home-dir /app app \
    && mkdir -p /app/uploads/receipts \
    && chown -R app:app /app

WORKDIR /app
COPY --from=build --chown=app:app /workspace/target/olgax-invoice-0.0.1-SNAPSHOT.jar /app/olgax-invoice.jar

ENV TESSDATA_PREFIX=/usr/share/tesseract-ocr/5/tessdata
EXPOSE 8080
USER app
ENTRYPOINT ["java", "-jar", "/app/olgax-invoice.jar"]
