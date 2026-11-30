package com.codelab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * The starting point of the whole application.
 *
 * <p>{@code @SpringBootApplication} tells Spring Boot to scan this package (and every package
 * inside it) for classes marked {@code @Controller}, {@code @Service}, {@code @Repository},
 * {@code @Configuration} and so on, create one object of each, and connect them together.
 * This is called <em>dependency injection</em>: classes say what they need in their
 * constructor, and Spring hands it to them.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CodeLabApplication {

    public static void main(String[] args) {
        SpringApplication.run(CodeLabApplication.class, args);
    }
}
