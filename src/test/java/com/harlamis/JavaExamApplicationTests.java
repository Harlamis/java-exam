package com.harlamis;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

//
// 📝 Цей тест піднімає ВЕСЬ контекст: Hibernate при старті підключається до БД, тож PostgreSQL має бути запущений.
//   Keycloak не потрібен: Spring звертається до issuer-uri ліниво, при першому запиті з токеном.
//   Тест безпеки без БД — у T1-11 (OrderControllerSecurityTest).
@SpringBootTest
class JavaExamApplicationTests {

    @Test
    void contextLoads() {}
}
