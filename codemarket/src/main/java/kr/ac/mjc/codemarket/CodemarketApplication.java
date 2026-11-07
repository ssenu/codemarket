package kr.ac.mjc.codemarket;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CodemarketApplication {

    public static void main(String[] args) {
        SpringApplication.run(CodemarketApplication.class, args);
    }
}
