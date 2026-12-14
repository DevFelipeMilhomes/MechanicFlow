package com.devfelipemilhomes;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MechanicFlowApplication {

	public static void main(String[] args) {
		SpringApplication.run(MechanicFlowApplication.class, args);
	}

}
