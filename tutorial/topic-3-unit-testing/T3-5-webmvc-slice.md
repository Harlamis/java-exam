# T3-5. Зріз вебшару з безпекою (`@WebMvcTest`)

[← до списку кроків](README.md) · попередній: [T3-4](T3-4-converter-test.md) · теорія: [§9 test slices](topic-intro.md#9-spring-у-тестах-і-test-slices)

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
    // admin-token додайте самі
}
```

- `jwt(...)` — ваш помічник із T3-4 (скопіюйте в цей клас).
- `given(...).willReturn(...)` — BDD-запис того самого `when(...).thenReturn(...)`. Імпорт: `static org.mockito.BDDMockito.given`.
- Тут stub у `@BeforeEach` доречний: `@MockitoBean` не вмикає strict stubs, і токени потрібні майже всім тестам.
- Для кейса «зіпсований токен»: `given(jwtDecoder.decode("bad-token")).willThrow(new BadJwtException("bad"))`.
  Саме цей виняток кидає справжній декодер, і Spring перетворює його на 401.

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

| № | Запит | then |
|---|---|---|
| 1 | `GET /api/v1/orders/my` без заголовка | 401; у JSON `$.status` = 401; сервіс не викликано |
| 2 | той самий із `Bearer bad-token` | 401 |
| 3 | `GET /api/v1/orders/1` з `alice-token` | 200, у сервіс передано правильний `CurrentUser` (приклад вище) |
| 4 | сервіс кидає `OrderNotFoundException` | 404; у JSON є `$.message` |
| 5 | `GET /api/v1/admin/stats` з `alice-token` | 403; сервіс не викликано |
| 6 | той самий з `admin-token`, `countOrders()` повертає 3 | 200, `$.totalOrders` = 3 |
| 7 | `POST /api/v1/orders` з порожнім `description` | 400; сервіс не викликано |
| 8 | `POST /api/v1/orders` з правильним тілом | 201 і заголовок `Location`, що закінчується на `/api/v1/orders/{id}` |
| 9 | `GET /api/v1/public/ping` без токена | 200 |

Підказки:

- **«Сервіс не викликано»:** `verifyNoInteractions(orderService)`. Для кейсів 1, 5 і 7 це суть тесту: запит зупинено **до** бізнес-логіки.
- **Кейс 4.** `given(...).willThrow(new OrderNotFoundException(2L))`. Тут не важливо, чому сервіс кинув виняток
  (немає замовлення чи воно чуже — це вже перевірено в T3-2). Важливо, що виняток стає 404 у вашому форматі.
- **Кейс 7–8, тіло запиту:**
  ```java
  post("/api/v1/orders")
          .header("Authorization", "Bearer alice-token")
          .contentType(MediaType.APPLICATION_JSON)
          .content("""
                  {"description": "Book", "amount": 10.00}
                  """)
  ```
  `"""…"""` — text block (Java 15+): багаторядковий рядок без екранування лапок. Без `contentType` буде 415, а не 400.
- **Кейс 8.** `header().string("Location", endsWith("/api/v1/orders/7"))`; `endsWith` — з `org.hamcrest.Matchers`.
  CSRF-токен не потрібен: в API-ланцюгу CSRF вимкнено.
- **Кейс 9.** `PublicController` треба додати в `controllers = {…}`. Якщо забути, буде 404, а не помилка старту:
  зріз просто не знає про цей контролер.
- Якщо контекст не піднімається, шукайте **останній** `Caused by` у стектрейсі.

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

| № | Запит | then |
|---|---|---|
| 1 | `GET /` анонімно | 200 |
| 2 | `GET /me` анонімно | редірект на сторінку входу: `status().is3xxRedirection()`, `redirectedUrlPattern("**/login")` |
| 3 | `GET /admin-page` як `USER` | 403 |
| 4 | `GET /admin-page` як `ADMIN` | 200 |
| 5 | `GET /me` як `web` | `$.name` = `web` |

Порівняйте кейс 2 з кейсом 1 API-ланцюга: той самий «неавтентифікований запит», а відповіді різні — 302 і 401.
Це Питання 3 в одному тесті.

## Самоперевірка

- У `SecurityConfig` тимчасово приберіть правило `.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")`.
  Кейс 5 API має впасти. Тест із T3-2 цього не помітив би.
- У `WebController` приберіть `@PreAuthorize`. Має впасти кейс 3 браузерного ланцюга.
- Подивіться в лог запуску: скільки разів надруковано банер Spring? Два класи з різними `controllers` — це два контексти
  ([§9, кеш контекстів](topic-intro.md#9-spring-у-тестах-і-test-slices)).
- Зупиніть Keycloak (`docker stop practice-kc`) і запустіть тести: вони мають пройти. Не забудьте `docker start practice-kc`.

## 📝 Для екзамену

- **Піраміда на вашому проєкті:** правило «власник або адмін» — 4 unit-тести за мілісекунди; «без токена 401, без ролі 403,
  виняток стає 404» — зріз. Дублювати правила доступу на рівні зрізу не треба.
- **`@MockitoBean` проти `@Mock`:** перший замінює бін у контексті Spring, другий живе лише в тест-класі.
- **П.12 у мініатюрі:** Keycloak — зовнішній HTTP-сервіс. Ми не викликаємо його в тесті, а підміняємо **свою межу** з ним:
  `JwtDecoder` і `ClientRegistrationRepository`.
- **Чого зріз не перевіряє:** SQL, транзакції, справжню перевірку підпису токена.
