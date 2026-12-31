package com.agrometry;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AgrometryApplication {

    public static void main(String[] args) {
        // El driver JDBC envía la zona de la JVM a PostgreSQL, que rechaza alias viejos como America/Buenos_Aires.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(AgrometryApplication.class, args);
    }
}
