package dev.typsoo.energyhelper;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class EnergyHelperApplication {

    public static void main(String[] args) {
        SpringApplication.run(EnergyHelperApplication.class, args);
    }

}
