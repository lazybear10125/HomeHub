package com.buildingcare;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BuildingCareApplication {

	public static void main(String[] args) {
		SpringApplication.run(BuildingCareApplication.class, args);
	}

}
