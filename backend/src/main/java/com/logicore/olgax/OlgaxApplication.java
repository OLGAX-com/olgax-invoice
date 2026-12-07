package com.logicore.olgax;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OlgaxApplication {

    public static void main(String[] args) {
        SpringApplication.run(OlgaxApplication.class, args);
    }
}
