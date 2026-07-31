package com.openauth.broker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OpenAuthBrokerApplication {

    public static void main(String[] args) {
        SpringApplication.run(OpenAuthBrokerApplication.class, args);
    }
}
