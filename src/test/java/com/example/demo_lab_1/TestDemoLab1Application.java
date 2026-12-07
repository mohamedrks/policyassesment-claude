package com.example.demo_lab_1;

import org.springframework.boot.SpringApplication;

public class TestDemoLab1Application {

	public static void main(String[] args) {
		SpringApplication.from(DemoLab1Application::main).with(TestcontainersConfiguration.class).run(args);
	}

}
