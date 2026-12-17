package com.example.moler.configuration;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// Enables @Scheduled jobs (e.g. the 20:00 attendance reminder for managers)
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
