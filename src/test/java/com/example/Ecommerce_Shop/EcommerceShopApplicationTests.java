package com.example.Ecommerce_Shop;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.example.Ecommerce_Shop.pe.cloudshop.EcommerceShopApplication;

@SpringBootTest(classes = EcommerceShopApplication.class)
@ActiveProfiles("test")
class EcommerceShopApplicationTests {

	@Test
	void contextLoads() {
	}

}
