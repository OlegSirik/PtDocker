package ru.pt.fronttest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PtFrontTestApplication {

    public static void main(String[] args) {
        SpringApplication.run(PtFrontTestApplication.class, args);
    }
}
