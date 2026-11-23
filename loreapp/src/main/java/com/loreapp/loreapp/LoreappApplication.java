package com.loreapp.loreapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling   // the plan reminders (PlanReminderService)
public class LoreappApplication {

	public static void main(String[] args) {
		SpringApplication.run(LoreappApplication.class, args);
	}

}
