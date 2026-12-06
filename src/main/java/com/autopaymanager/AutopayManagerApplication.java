package com.autopaymanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Main entry point for the Autopay Manager Spring Boot application.
 * @EnableScheduling activates the daily 9:00 AM IST reminder job in ReminderScheduler.
 */
@SpringBootApplication
@EnableScheduling
public class AutopayManagerApplication {

    public static void main(String[] args) {
        SpringApplication.run(AutopayManagerApplication.class, args);
    }
}
