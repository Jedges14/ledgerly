package com.ledgerly;

import org.springframework.boot.SpringApplication;

public class TestLedgerlyApplication {

	public static void main(String[] args) {
		SpringApplication.from(LedgerlyApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
