package com.cityissues.agent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TriageAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(TriageAgentApplication.class, args);
    }
}
