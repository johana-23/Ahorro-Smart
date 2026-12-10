package com.smartahorro.smart_ahorro_api;

import org.springframework.boot.SpringApplication;
import com.smartahorro.smart_ahorro_api.config.AdministradorInicialComando;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SmartAhorroApiApplication {

	public static void main(String[] args) {
		if (args.length > 0 && "--crear-administrador".equals(args[0])) {
			System.exit(AdministradorInicialComando.ejecutar(args));
			return;
		}
		SpringApplication.run(SmartAhorroApiApplication.class, args);
	}

}
