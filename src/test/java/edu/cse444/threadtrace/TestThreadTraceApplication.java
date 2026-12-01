package edu.cse444.threadtrace;

import org.springframework.boot.SpringApplication;

public class TestThreadTraceApplication {

	public static void main(String[] args) {
		SpringApplication.from(ThreadTraceApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
