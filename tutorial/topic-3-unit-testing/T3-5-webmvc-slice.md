# T3-5. Зріз вебшару з безпекою (`@WebMvcTest`)

[← до списку кроків](README.md) · попередній: [T3-3](T3-3-verify-and-captor.md) · теорія: [§9 test slices](topic-intro.md#9-spring-у-тестах-і-test-slices)

Це колишній крок T1-11, перероблений: логіку доступу до замовлень ви вже перевірили unit-тестами в T3-2 і T3-3,
тому тут сервіс — мок, а перевіряємо те, чого unit-тест не бачить.

Файли:
- [OrderControllerSecurityTest.java](../../src/test/java/com/harlamis/controller/OrderControllerSecurityTest.java) (заготовка)
- [WebControllerSecurityTest.java](../../src/test/java/com/harlamis/controller/WebControllerSecurityTest.java) (заготовка)
- [SecurityConfig.java](../../src/main/java/com/harlamis/security/SecurityConfig.java), [OrderController.java](../../src/main/java/com/harlamis/controller/OrderController.java), [GlobalExceptionHandler.java](../../src/main/java/com/harlamis/exception/GlobalExceptionHandler.java)

## Що саме перевіряє цей рівень

| Справжнє в тесті | Мок |
|---|---|
| `SecurityFilterChain` (обидва), правила URL | `OrderService`, `UserProfileService` |
| ваш JWT-конвертер | `JwtDecoder` (перевірка підпису через Keycloak) |
| контролери, мапінг URL, `@Valid`, JSON | `ClientRegistrationRepository` (OAuth2-клієнт) |
| `GlobalExceptionHandler`, обробники 401/403 | |

Тобто питання тут такі: чи пускає ланцюг без токена? чи доходить `CurrentUser` до сервісу? чи стає `OrderNotFoundException` відповіддю 404?
чи відсікає `@Valid` погане тіло **до** сервісу?

## Каркас

```java
@WebMvcTest(controllers = {OrderController.class, AdminController.class})
@Import({SecurityConfig.class, RestAuthEntryPoint.class, RestAccessDeniedHandler.class})
class OrderControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private UserProfileService userProfileService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private ClientRegistrationRepository clientRegistrationRepository;
}
```

| Елемент | Навіщо |
|---|---|
| `@WebMvcTest(controllers = …)` | піднімає лише вебшар і лише названі контролери. `@Service`, `@Repository`, `@Component` у контекст **не потрапляють** |
| `@Import({…})` | додає в контекст те, чого зріз сам не бере: ваш `SecurityConfig` і два обробники (вони `@Component`, а `SecurityConfig` приймає їх параметрами) |
| `@Autowired MockMvc` | «клієнт» для запитів; створюється зрізом |
| `@MockitoBean OrderService`, `UserProfileService` | контролер вимагає їх у конструкторі; справжніх немає, тому кладемо моки **в контекст Spring** |
| `@MockitoBean JwtDecoder` | справжній пішов би по ключі до Keycloak |
| `@MockitoBean ClientRegistrationRepository` | справжній під час старту читає discovery-документ Keycloak; без мока тест не підніметься при вимкненому Keycloak |

`GlobalExceptionHandler` імпортувати не треба: `@ControllerAdvice` зріз підхоплює сам.

Імпорти: `org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest`, `org.springframework.context.annotation.Import`,
`org.springframework.test.web.servlet.MockMvc`, `org.springframework.test.context.bean.override.mockito.MockitoBean`,
`org.springframework.security.oauth2.jwt.JwtDecoder`,
`org.springframework.security.oauth2.client.registration.ClientRegistrationRepository`.

## Як «прийти з токеном»

Справжній шлях: `Authorization: Bearer <JWT>` → `JwtDecoder` перевіряє й повертає `Jwt` → ваш конвертер → контролер.
У тесті підміняємо лише `JwtDecoder`: шлемо будь-який рядок і кажемо мокові, який `Jwt` на нього повернути.

```java
@BeforeEach
void setUp() {
    given(jwtDecoder.decode("alice-token")).willReturn(jwt("alice-id", "alice", "user"));
}
```

- `jwt(...)` — приватний метод-помічник тест-класу, який ви пишете самі. `Jwt` — це вже розібраний токен
  (заголовки + claims), тож його можна зібрати вручну, без Keycloak і без підпису:
  ```java
  Jwt.withTokenValue("token")                 // сирий рядок токена; у тесті будь-який
          .header("alg", "none")              // потрібен хоча б один заголовок, інакше build() кине виняток
          .subject("alice-id")                // claim "sub"
          .claim("preferred_username", "alice")
          .claim("realm_access", Map.of("roles", List.of("user")))
          .build();
  ```
  Імпорт: `org.springframework.security.oauth2.jwt.Jwt`.
- `given(...).willReturn(...)` — BDD-запис того самого `when(...).thenReturn(...)`. Імпорт: `static org.mockito.BDDMockito.given`.
- Тут stub у `@BeforeEach` доречний: `@MockitoBean` не вмикає strict stubs, і токен потрібен майже всім тестам.

Чому не `SecurityMockMvcRequestPostProcessors.jwt()` зі `spring-security-test`: він кладе готовий `JwtAuthenticationToken`
**в обхід** вашого конвертера. Principal буде `Jwt`, і `@AuthenticationPrincipal CurrentUser` отримає `null`.

## Розібраний приклад

```java
@Test
void getOrder_validToken_passesCurrentUserToService() throws Exception {
    given(orderService.getOrder(eq(1L), any(CurrentUser.class)))
            .willReturn(new OrderResponse(1L, "alice-id", "Book", new BigDecimal("10.00")));

    mockMvc.perform(get("/api/v1/orders/1")
                    .header("Authorization", "Bearer alice-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.description").value("Book"));

    verify(orderService).getOrder(1L, new CurrentUser("alice-id", "alice", Set.of("USER")));
}
```

| Елемент | Що робить |
|---|---|
| `mockMvc.perform(...)` | виконує запит через фільтри й `DispatcherServlet`, без мережі. Оголошує `throws Exception`, тому він є в сигнатурі тесту |
| `get("/шлях")` | будує GET-запит; є також `post`, `put`, `delete` |
| `.header(назва, значення)` | додає заголовок |
| `.andExpect(...)` | перевірка відповіді; можна ланцюжком |
| `status().isOk()` | 200. Також `isCreated()` 201, `isNoContent()` 204, `isBadRequest()` 400, `isUnauthorized()` 401, `isForbidden()` 403, `isNotFound()` 404 |
| `jsonPath("$.id")` | поле JSON-відповіді; `$` — корінь, `$[0].id` — елемент масиву, `$.length()` — довжина |
| `eq(1L), any(CurrentUser.class)` | якщо один аргумент matcher, то всі мають бути matcher'ами ([§7](topic-intro.md#7-mockito)) |
| `verify(...)` з `new CurrentUser(...)` | тут `verify` виправданий: інакше не видно, **якого** користувача контролер передав у сервіс. `record` порівнюється через `equals` |

Статичні імпорти:
`org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*`,
`org.springframework.test.web.servlet.result.MockMvcResultMatchers.*`,
`org.mockito.ArgumentMatchers.*`, `org.mockito.Mockito.verify`.

Зверніть увагу: ролі в `jwt(...)` малими (`"user"`), а в `CurrentUser` — великими. Тест заодно перевіряє, що в ланцюгу
працює саме ваш конвертер.

## Тест-кейси для API-ланцюга

По одному тесту на вид діяльності (кейс 1 — розібраний приклад, його просто перенесіть):

| № | Вид | Запит | then |
|---|---|---|---|
| 1 | токен → конвертер → контролер | `GET /api/v1/orders/1` з `alice-token` | 200, у сервіс передано правильний `CurrentUser` |
| 2 | автентифікація | `GET /api/v1/orders/my` без заголовка | 401; у JSON `$.status` = 401; сервіс не викликано |
| 3 | авторизація | `GET /api/v1/admin/stats` з `alice-token` | 403; сервіс не викликано |
| 4 | тіло запиту + валідація | `POST /api/v1/orders` з порожнім `description` | 400; сервіс не викликано |

Підказки:

- **«Сервіс не викликано»:** `verifyNoInteractions(orderService)`. Це суть кейсів 2–4: запит зупинено **до** бізнес-логіки.
- **Кейс 4, тіло запиту:**
  ```java
  post("/api/v1/orders")
          .header("Authorization", "Bearer alice-token")
          .contentType(MediaType.APPLICATION_JSON)
          .content("""
                  {"description": "", "amount": 10.00}
                  """)
  ```
  `"""…"""` — text block (Java 15+): багаторядковий рядок без екранування лапок. Без `contentType` буде 415, а не 400.
  CSRF-токен не потрібен: в API-ланцюгу CSRF вимкнено.
- Якщо контекст не піднімається, шукайте **останній** `Caused by` у стектрейсі.

Без завдання, але знати: виняток сервісу стає 404 через `GlobalExceptionHandler`
(`given(...).willThrow(new OrderNotFoundException(2L))` → `status().isNotFound()`); зіпсований токен —
`given(jwtDecoder.decode("bad")).willThrow(new BadJwtException("bad"))` → 401; контролер, не названий у
`controllers = {…}`, дає 404, а не помилку старту.

## Тести браузерного ланцюга: `WebControllerSecurityTest`

Каркас той самий, але `controllers = WebController.class`, і сервіси не потрібні. Тут користувач входить не токеном,
а сесією, тож підставляємо його готовим. Це робить `spring-security-test`:

```java
@Test
@WithMockUser(username = "web", roles = "USER")
void adminPage_plainUser_forbidden() throws Exception { ... }
```

`@WithMockUser` перед тестом кладе в `SecurityContext` автентифікованого користувача. `roles = "USER"` дає authority
`ROLE_USER` (префікс додається сам). Імпорт: `org.springframework.security.test.context.support.WithMockUser`.

| № | Вид | Запит | then |
|---|---|---|---|
| 1 | анонімний запит у браузерному ланцюгу | `GET /me` без користувача | редірект на вхід: `status().is3xxRedirection()`, `redirectedUrlPattern("**/login")` |
| 2 | `@WithMockUser` + `@PreAuthorize` | `GET /admin-page` як `USER` | 403 |

Порівняйте кейс 1 з кейсом 2 API-ланцюга: той самий «неавтентифікований запит», а відповіді різні — 302 і 401.
Це Питання 3 в одному тесті.

## Самоперевірка

- У `SecurityConfig` тимчасово приберіть правило `.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")`.
  Кейс 3 API має впасти. Тест із T3-2 цього не помітив би.
- У `WebController` приберіть `@PreAuthorize`. Має впасти кейс 2 браузерного ланцюга.

## 📝 Для екзамену

- **Піраміда на вашому проєкті:** правило «власник або адмін» — unit-тести за мілісекунди; «без токена 401, без ролі 403,
  виняток стає 404» — зріз. Дублювати правила доступу на рівні зрізу не треба.
- **`@MockitoBean` проти `@Mock`:** перший замінює бін у контексті Spring, другий живе лише в тест-класі.
- **П.12 у мініатюрі:** Keycloak — зовнішній HTTP-сервіс. Ми не викликаємо його в тесті, а підміняємо **свою межу** з ним:
  `JwtDecoder` і `ClientRegistrationRepository`.
- **Чого зріз не перевіряє:** SQL, транзакції, справжню перевірку підпису токена.
