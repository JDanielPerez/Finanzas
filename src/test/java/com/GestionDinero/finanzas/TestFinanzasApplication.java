package com.GestionDinero.finanzas;

import org.springframework.boot.SpringApplication;

public class TestFinanzasApplication {

	public static void main(String[] args) {
		SpringApplication.from(FinanzasApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
