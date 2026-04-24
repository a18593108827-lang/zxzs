package com.example.hs;

import com.example.hs.config.PayProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(PayProperties.class)
public class HsApplication {
    public static void main(String[] args) {
        SpringApplication.run(HsApplication.class, args);
    }
}
