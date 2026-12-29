package ch.ayanta.extranet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class ExtranetApplication {
    public static void main(String[] args) {
        SpringApplication.run(ExtranetApplication.class, args);
    }
}
