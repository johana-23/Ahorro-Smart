package com.smartahorro.smart_ahorro_api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class SmartAhorroApiApplicationTests {

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.jdbc.core.JdbcTemplate rbacDestinoJdbc;

    @org.junit.jupiter.api.BeforeEach
    void verificarDestinoRbac() {
        org.junit.jupiter.api.Assertions.assertEquals("smart_ahorro_ia_rbac_test",
                rbacDestinoJdbc.queryForObject("SELECT DATABASE()", String.class),
                "No ejecutar fuera de la base RBAC de pruebas");
    }


	@Test
	void contextLoads() {
	}

}
