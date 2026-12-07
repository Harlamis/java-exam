package com.harlamis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

// 📝 Для екзамену: @SpringBootApplication = @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan.
//   @ComponentScan (і пошук репозиторіїв Spring Data) починається з пакета ЦЬОГО класу і йде вниз,
//   тому клас лежить у корені, com.harlamis, а всі controller/service/repository — під ним.
@SpringBootApplication
public class JavaExamApplication {
    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(JavaExamApplication.class, args);
    }
}
