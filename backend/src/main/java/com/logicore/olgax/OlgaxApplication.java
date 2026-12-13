package com.logicore.olgax;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@SpringBootApplication
@EnableScheduling
public class OlgaxApplication {

    public static void main(String[] args) {
        loadDotEnv();
        SpringApplication.run(OlgaxApplication.class, args);
    }

    private static void loadDotEnv() {
        for (Path path : List.of(Path.of("./.env"), Path.of("../.env"))) {
            if (!Files.isRegularFile(path)) {
                continue;
            }
            try {
                for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                    String entry = line.trim();
                    if (entry.isEmpty() || entry.startsWith("#")) {
                        continue;
                    }
                    int separator = entry.indexOf('=');
                    if (separator <= 0) {
                        continue;
                    }
                    String key = entry.substring(0, separator).trim();
                    String value = entry.substring(separator + 1).trim();
                    if (value.length() >= 2
                            && ((value.startsWith("\"") && value.endsWith("\""))
                            || (value.startsWith("'") && value.endsWith("'")))) {
                        value = value.substring(1, value.length() - 1);
                    }
                    if ("SPRING_MAIL_PASSWORD".equals(key)) {
                        value = value.replaceAll("\\s+", "");
                    }
                    System.setProperty(key, value);
                }
            } catch (IOException exception) {
                throw new IllegalStateException("Unable to read environment file " + path, exception);
            }
        }
    }
}
