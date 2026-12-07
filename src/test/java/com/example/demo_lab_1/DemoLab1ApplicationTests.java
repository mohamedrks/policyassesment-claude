package com.example.demo_lab_1;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DemoLab1ApplicationTests {

	@Test
	void contextLoads() {
	}

}
