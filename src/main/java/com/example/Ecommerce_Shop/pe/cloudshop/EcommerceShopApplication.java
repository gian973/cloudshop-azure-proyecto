package com.example.Ecommerce_Shop.pe.cloudshop;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
public class EcommerceShopApplication {

	public static void main(String[] args) {
		ConfigurableApplicationContext context = SpringApplication.run(EcommerceShopApplication.class, args);
		if (context.getEnvironment().getProperty("app.migration-only", Boolean.class, false)) {
			System.exit(SpringApplication.exit(context));
		}
	}

}
