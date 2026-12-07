package com.harlamis.controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.fail;

/*
 * ════ T1-11: тест безпеки API — туторіал ════
 * Робіть цей крок ОСТАННІМ: тест перевіряє все разом (SecurityConfig, конвертер, контролери, сервіс).
 *
 * ІДЕЯ. Ми не запускаємо ні сервер, ні PostgreSQL, ні Keycloak. Натомість:
 *   - @WebMvcTest піднімає лише ВЕБ-ШАР Spring: контролери, фільтри безпеки, Jackson. Без БД і без @Service.
 *   - MockMvc імітує HTTP-запити: передає їх прямо в DispatcherServlet через усі фільтри, без мережі.
 *   - Репозиторії і JwtDecoder замінюємо моками Mockito: «фальшивими» об'єктами, яким ми самі кажемо, що повертати.
 *   Справжні в тесті: SecurityConfig, ваш конвертер, OrderController, AdminController і OrderService.
 *   Отже, тест перевіряє саме безпеку і логіку доступу.
 *
 * ─── КРОК 1. Анотації класу (над `class OrderControllerSecurityTest`) ───
 *   @WebMvcTest(controllers = {OrderController.class, AdminController.class})
 *       Піднімає ТІЛЬКИ ці два контролери. @Service і @Repository автоматично не створюються.
 *   @Import({SecurityConfig.class, OrderService.class})
 *       Тому додаємо явно: SecurityConfig (наші правила безпеки) і OrderService
 *       (потрібен справжній, бо в ньому логіка «власник або ADMIN»).
 *   Імпорти:
 *       org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
 *       org.springframework.context.annotation.Import
 *       com.harlamis.security.SecurityConfig
 *       com.harlamis.service.OrderService
 *
 * ─── КРОК 2. Поля класу ───
 *   @Autowired
 *   private MockMvc mockMvc;                 // «клієнт» для запитів; @WebMvcTest створює його сам
 *
 *   @MockitoBean
 *   private OrderRepository orderRepository; // мок замість справжнього репозиторію (БД немає)
 *
 *   @MockitoBean
 *   private UserProfileRepository userProfileRepository; // OrderService вимагає його в конструкторі, тож потрібен і він
 *
 *   @MockitoBean
 *   private JwtDecoder jwtDecoder;           // мок замість перевірки токенів через Keycloak
 *
 *   @MockitoBean кладе мок у контекст Spring ЗАМІСТЬ справжнього біна. Невивчений мок повертає «порожні» значення:
 *   null, 0, false, Optional.empty(), порожній список.
 *   (Анотацію @MockBean, яку ви побачите в старих туторіалах, у Spring Boot 3.4+ позначено deprecated.)
 *   Імпорти:
 *       org.springframework.beans.factory.annotation.Autowired
 *       org.springframework.test.web.servlet.MockMvc
 *       org.springframework.test.context.bean.override.mockito.MockitoBean
 *       org.springframework.security.oauth2.jwt.JwtDecoder
 *       com.harlamis.repository.OrderRepository, com.harlamis.repository.UserProfileRepository
 *
 * ─── КРОК 3. Як «прийти з токеном» ───
 *   Насправді: клієнт шле "Authorization: Bearer <довгий JWT>", JwtDecoder перевіряє підпис і повертає об'єкт Jwt.
 *   У тесті: шлемо "Authorization: Bearer alice-token" (рядок може бути будь-яким), а мокові кажемо:
 *   «на рядок alice-token поверни ось такий Jwt».
 *   Далі ланцюг справжній: BearerTokenAuthenticationFilter → JwtDecoder (мок) → ВАШ конвертер → контролер.
 *   Тому тест перевіряє і конвертер теж.
 *   (Чому не SecurityMockMvcRequestPostProcessors.jwt()? Він створює JwtAuthenticationToken в обхід вашого конвертера.
 *    Тоді principal = Jwt, а не CurrentUser, і @AuthenticationPrincipal CurrentUser буде null.)
 *
 *   3.1 Допоміжний метод у тест-класі, що будує Jwt:
 *       private Jwt jwt(String sub, String username, String... roles) {
 *           return Jwt.withTokenValue("token")                                  // сам рядок токена тут неважливий
 *                   .header("alg", "none")                                     // Jwt вимагає хоча б один header
 *                   .subject(sub)                                              // claim "sub" → CurrentUser.id
 *                   .claim("preferred_username", username)                     // → CurrentUser.username
 *                   .claim("realm_access", Map.of("roles", List.of(roles)))    // та сама структура, що в Keycloak
 *                   .build();
 *       }
 *       String... roles — varargs: можна передати скільки завгодно рядків, усередині це масив String[].
 *       Імпорти: org.springframework.security.oauth2.jwt.Jwt, java.util.Map, java.util.List
 *
 *   3.2 Метод з @BeforeEach JUnit запускає перед КОЖНИМ тестом. У ньому «навчаємо» моки:
 *       @BeforeEach
 *       void setUp() {
 *           given(jwtDecoder.decode("alice-token")).willReturn(jwt("alice-id", "alice", "user"));
 *           given(jwtDecoder.decode("bob-token")).willReturn(jwt("bob-id", "bob", "user"));
 *           given(jwtDecoder.decode("admin-token")).willReturn(jwt("admin-id", "admin", "user", "admin"));
 *           // ... + тестові дані з КРОКУ 4
 *       }
 *       given(виклик).willReturn(значення): «коли на моку викличуть цей метод із цим аргументом, поверни значення».
 *       Це BDD-стиль Mockito, те саме, що when(...).thenReturn(...).
 *       Імпорти: org.junit.jupiter.api.BeforeEach; static org.mockito.BDDMockito.given
 *
 * ─── КРОК 4. Тестові дані: замовлення alice з id = 1 (у тому ж setUp) ───
 *       Order aliceOrder = new Order("alice-id", "Book", new BigDecimal("10.00"));
 *       aliceOrder.setId(1L);   // id зазвичай дає БД, а її тут немає. @Setter на класі Order згенерував і setId.
 *       given(orderRepository.findById(1L)).willReturn(Optional.of(aliceOrder));
 *       given(orderRepository.count()).willReturn(1L);   // для /api/v1/admin/stats
 *   Власник "alice-id" збігається з sub у jwt("alice-id", ...), тож для alice вона власниця, а для bob — ні.
 *   Імпорти: com.harlamis.model.Order, java.math.BigDecimal, java.util.Optional
 *
 * ─── КРОК 5. Як написати запит і перевірку ───
 *       mockMvc.perform(get("/api/v1/orders/1")
 *                       .header("Authorization", "Bearer alice-token"))
 *               .andExpect(status().isOk())
 *               .andExpect(jsonPath("$.id").value(1));
 *   perform(...)      — виконати запит; get("/шлях") будує GET-запит, .header(...) додає заголовок.
 *   andExpect(...)    — перевірка відповіді; якщо не збіглося, тест падає з поясненням.
 *   status().isOk() = 200, isUnauthorized() = 401, isForbidden() = 403, isNotFound() = 404.
 *   jsonPath("$.id")  — поле id в корені JSON-відповіді.
 *   static-імпорти:
 *       org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
 *       org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
 *       org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
 *   perform(...) оголошує throws Exception, тож додайте `throws Exception` до сигнатури КОЖНОГО тесту.
 *
 * ─── КРОК 6. Запуск ───
 *   Зелений трикутник біля назви класу в IDEA, або в терміналі:  .\mvnw test "-Dtest=OrderControllerSecurityTest"
 *   У кожному тесті видаляйте fail(...), коли пишете його справжнє тіло.
 *   Якщо контекст не піднімається, читайте ПЕРШИЙ "Caused by" у стектрейсі: там справжня причина.
 */
class OrderControllerSecurityTest {

    @Test
    void anonymousGets401() {
        // TODO [T1-11.1] Запит БЕЗ заголовка Authorization:
        //     mockMvc.perform(get("/api/v1/orders/1")).andExpect(status().isUnauthorized());
        // 📝 Чому 401, а не 403 і не 302? Користувач НЕ автентифікований: Spring викликає AuthenticationEntryPoint
        //   API-ланцюга (BearerTokenAuthenticationEntryPoint), і той відповідає 401.
        //   403 — для автентифікованого, якому не можна. 302 на /login дав би ланцюг №2 з formLogin.
        fail("TODO T1-11.1: anonymous → 401");
    }

    @Test
    void bobCannotReadAliceOrder() {
        // TODO [T1-11.2] bob → GET /api/v1/orders/1 з заголовком "Bearer bob-token" → status().isNotFound()
        //   Перевіряє вашу IDOR-логіку: bob-id ≠ alice-id і bob не адмін → OrderNotFoundException → 404.
        //   Ви обрали 404 замість 403, щоб не розкривати, що замовлення з таким id існує.
        fail("TODO T1-11.2: bob → alice's order → 404");
    }

    @Test
    void aliceReadsOwnOrder() {
        // TODO [T1-11.3] alice → GET /api/v1/orders/1 з "Bearer alice-token" → status().isOk()
        //   + перевірка тіла: jsonPath("$.id").value(1) і jsonPath("$.description").value("Book")
        fail("TODO T1-11.3: alice → own order → 200");
    }

    @Test
    void adminReadsAnyOrderAndStats() {
        // TODO [T1-11.4] Два запити в одному тесті, кожен окремим mockMvc.perform(...):
        //   1) GET /api/v1/orders/1  з "Bearer admin-token" → isOk()       (адмін бачить чуже: T1-6c/T1-7g мають бути виправлені!)
        //   2) GET /api/v1/admin/stats з "Bearer admin-token" → isOk() + jsonPath("$.totalOrders").value(1)
        fail("TODO T1-11.4: admin → 200 + 200");
    }

    @Test
    void bobCannotSeeAdminStats() {
        // TODO [T1-11.5] bob → GET /api/v1/admin/stats з "Bearer bob-token" → isForbidden()
        // 📝 Тут спрацює URL-правило в SecurityConfig, запит навіть не дійде до контролера.
        //   Щоб перевірити, що @PreAuthorize теж працює: тимчасово закоментуйте правило /api/v1/admin/** у SecurityConfig
        //   і запустіть тест знову. Він має лишитися зеленим, тепер завдяки @PreAuthorize. Потім поверніть правило.
        fail("TODO T1-11.5: bob → /api/v1/admin/stats → 403");
    }

    // TODO [T1-11.6] (бонус) Невалідний токен → 401:
    //   given(jwtDecoder.decode("broken-token")).willThrow(new BadJwtException("bad signature"));
    //   GET /api/v1/orders/1 з "Bearer broken-token" → isUnauthorized()
    //   Імпорт: org.springframework.security.oauth2.jwt.BadJwtException
    //   📝 Цим тестом ви «доводите» Питання 2: невалідний підпис або прострочений exp відсікається ще до контролера.
}
