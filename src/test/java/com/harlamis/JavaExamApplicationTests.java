package com.harlamis;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// 📝 Цей тест піднімає ВЕСЬ контекст: Hibernate при старті підключається до БД, а OAuth2-клієнт (oauth2Login)
//   одразу звертається до issuer-uri. Тому потрібні і PostgreSQL, і Keycloak.
//   Тести безпеки без БД і без Keycloak — у T3-5 (OrderControllerSecurityTest).
@Disabled("потребує PostgreSQL і Keycloak; повернемо в темі Testcontainers")
@SpringBootTest
class JavaExamApplicationTests {

    @Test
    void contextLoads() {}
}
