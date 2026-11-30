package com.meuquarto;

import com.meuquarto.support.TestcontainersConfiguration;
import org.springframework.boot.SpringApplication;

/** Roda a API local contra um PostgreSQL descartável: ./mvnw spring-boot:test-run. */
public class TestApiApplication {

    public static void main(String[] args) {
        SpringApplication.from(ApiApplication::main).with(TestcontainersConfiguration.class).run(args);
    }
}
