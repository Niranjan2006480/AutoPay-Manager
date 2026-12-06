package com.autopaymanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AutopayManagerApplication {

    public static void main(String[] args) {
        SpringApplication.run(AutopayManagerApplication.class, args);
    }
}
