package com.proyecto.vehiculos;

import com.proyecto.vehiculos.database.SpringPostgresTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Comprueba que la aplicacion arranca completa contra un PostgreSQL descartable. */
@SpringBootTest
class VehiculosApplicationTests extends SpringPostgresTestSupport {

    @Test
    void contextLoads() {
    }

}