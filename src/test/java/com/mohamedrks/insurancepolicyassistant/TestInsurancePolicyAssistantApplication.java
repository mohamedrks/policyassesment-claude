package com.mohamedrks.insurancepolicyassistant;

import org.springframework.boot.SpringApplication;

public class TestInsurancePolicyAssistantApplication {

	public static void main(String[] args) {
		SpringApplication.from(InsurancePolicyAssistantApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
