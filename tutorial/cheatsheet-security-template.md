# Шпаргалка: шаблон курсу `backend-template-oidc` і що в ньому треба було доробити

[← до списку туторіалів](README.md)

Шаблон із семестру — це Spring Boot із наполовину налаштованою безпекою: два ланцюги, Keycloak, демо-сторінка.
Нижче: що в ньому вже було, як це перенесено у ваш проєкт, і головне — **що розробник мав помітити й доробити**.

## 1. Що є в шаблоні та де це у вас

| У шаблоні | Навіщо | У вашому проєкті |
|---|---|---|
| Два `SecurityFilterChain` (`/api/**` з JWT і «все інше» з `oauth2Login`) | різні вимоги до API і до браузера | було: [SecurityConfig](../src/main/java/com/harlamis/security/SecurityConfig.java) |
| `CurrentUser` + конвертер `Jwt → Authentication` | свій principal замість сирого `Jwt` | було; у вас кращий (є `id` = `sub`) |
| `CurrentUserAuthenticationToken extends JwtAuthenticationToken` | principal = `CurrentUser`, але токен доступний через `getToken()` | 🆕 [CurrentUserAuthenticationToken](../src/main/java/com/harlamis/security/CurrentUserAuthenticationToken.java) |
| `RestAuthEntryPoint` | 401 у JSON | 🆕 [RestAuthEntryPoint](../src/main/java/com/harlamis/security/RestAuthEntryPoint.java) |
| `RestAccessDeniedHandler` | 403 у JSON | 🆕 [RestAccessDeniedHandler](../src/main/java/com/harlamis/security/RestAccessDeniedHandler.java) |
| `ApiError` + `GlobalExceptionHandler` | єдиний формат помилок | 🆕 [ApiError](../src/main/java/com/harlamis/exception/ApiError.java), [GlobalExceptionHandler](../src/main/java/com/harlamis/exception/GlobalExceptionHandler.java) |
| `/api/public/ping` + `permitAll` | публічна частина API | 🆕 [PublicController](../src/main/java/com/harlamis/controller/PublicController.java) (`/api/v1/public/ping`) |
| `/ui/token` | віддає access token із сесії | 🆕 [TokenController](../src/main/java/com/harlamis/controller/TokenController.java) |
| `static/ui/index.html` | демо: кнопки, що викликають API з токеном | 🆕 [index.html](../src/main/resources/static/ui/index.html) → `http://localhost:8080/ui/index.html` |
| `@PreAuthorize("hasRole('ADMIN')")` | перевірка на рівні методу | було: `OrderService.countOrders`, `WebController.adminPage` |
| `compose.yaml` + `spring-boot-docker-compose` + імпорт realm із JSON | Keycloak стартує разом із застосунком | **не перенесено**, див. розділ 5 |

Заодно виправлено друкарську помилку в назві класу: тепер
[KeycloakJwtAuthenticationConverter](../src/main/java/com/harlamis/security/KeycloakJwtAuthenticationConverter.java),
і він повертає `CurrentUserAuthenticationToken` замість `UsernamePasswordAuthenticationToken`.

## 2. Що в шаблоні недороблено (це і є «робота розробника»)

Кожен пункт — готове питання на захисті: «що тут не так і як виправити».

### 2.1. «ADMIN only» без жодної перевірки

```java
@GetMapping("/api/admin/reports")
public String reports() { return "Sensitive report data - ADMIN only"; }
```

У ланцюгу лише `anyRequest().authenticated()`, тож `bob` із роллю USER отримує цей звіт. Напис у рядку нічого не захищає.
Так само `/api/reports` «USER only» доступний будь-кому з токеном.

**Виправлення** — одне з двох, краще обидва (defense in depth):

```java
.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")   // правило URL, ДО anyRequest()
@PreAuthorize("hasRole('ADMIN')")                        // на методі; потрібен @EnableMethodSecurity
```

### 2.2. У браузерному ланцюгу немає ролей

Конвертер ролей підключено лише до `oauth2ResourceServer`. Після входу через `oauth2Login` користувач має
`OIDC_USER`, `SCOPE_openid`, але жодної `ROLE_*`. `hasRole('ADMIN')` у браузерному ланцюгу завжди дає 403.

**Виправлення:** `GrantedAuthoritiesMapper` у `oauth2Login().userInfoEndpoint()` (ваш `keycloakAuthoritiesMapper()`),
плюс у Keycloak увімкнути «Add to ID token» для мапера `realm roles`. Деталі: [T2-5](task-2-security-ii/T2-5-keycloak-roles.md).

### 2.3. Logout не завершує сесію Keycloak

Кнопка робить `window.location.href = '/logout'`. Дві проблеми:

- це GET, а при ввімкненому CSRF вихід — це POST. На GET Spring показує сторінку підтвердження;
- гине лише сесія застосунку. Сесія Keycloak (SSO) жива, тому наступний захід на `/ui/**` одразу логінить назад без пароля.

**Виправлення:** `OidcClientInitiatedLogoutSuccessHandler` (RP-initiated logout) + post-logout redirect URI в клієнті Keycloak.
Деталі: [T2-6](task-2-security-ii/T2-6-logout.md).

### 2.4. `CurrentUser` без ідентифікатора

У шаблоні `CurrentUser(username, roles)`. Власника даних прив'язувати до `username` не можна: його можна змінити,
а після видалення користувача те саме ім'я може отримати інша людина. Стабільний ключ — claim `sub`.
У вас це вже `CurrentUser.id`, і `Order.ownerId` зберігає саме його.

Ще дві дрібниці конвертера шаблону: `preferred_username` може бути `null` (потрібен запасний варіант `sub`),
і `(List<String>)` — неперевірене приведення типу; у вас `instanceof Collection<?>` у `KeycloakRoles`.

### 2.5. Обробник помилок перетворює все на 500

```java
@ExceptionHandler(Exception.class)   // у шаблоні
public ResponseEntity<ApiError> handleGeneric(Exception ex) { ... 500 ... }
```

Під `Exception.class` потрапляють і «нормальні» помилки Spring MVC: невідомий шлях (має бути 404),
не той HTTP-метод (405), зіпсований JSON (400), `id=abc` замість числа (400), помилки `@Valid` (400).
Крім того, виняток ніде не логується, тож причину 500 потім не знайти.

**Як зроблено у вас:** `GlobalExceptionHandler extends ResponseEntityExceptionHandler`. Базовий клас знає статуси
стандартних винятків, ми лише міняємо формат тіла (`handleExceptionInternal`) і логуємо несподіване.

### 2.6. Винятки безпеки й `@RestControllerAdvice`

`@PreAuthorize` кидає `AccessDeniedException` уже **всередині** контролера, тому першим його бачить
`@RestControllerAdvice`, а не фільтри Spring Security. Загальний обробник `Exception.class` з'їв би його й віддав 500.
Шаблон обробляє його окремо, але однаково для обох ланцюгів і з іншим текстом, ніж `RestAccessDeniedHandler`.

**Як зроблено у вас:** винятки безпеки обробник кидає далі (`rethrowSecurityExceptions`). Тоді відповідає
`ExceptionTranslationFilter` того ланцюга, куди прийшов запит: JSON в API, стандартна поведінка в браузері.
Туди ж додано `OAuth2AuthorizationException`: інакше `/ui/token` після входу через форму давав 500 замість
переходу на вхід через Keycloak.

### 2.7. Налаштування клієнта Keycloak «для зручності»

У `course-realm.json`:

| Налаштування | Чим погане | Як правильно |
|---|---|---|
| `redirectUris: ["http://localhost:*"]` | код авторизації можна відправити на будь-який локальний порт | точна адреса `…/login/oauth2/code/keycloak` |
| `webOrigins: ["*"]` | CORS відкритий для всіх сайтів | конкретні origin |
| `directAccessGrantsEnabled: true` на тому ж клієнті | password grant застарів, пароль бачить клієнт | окремий клієнт лише для `curl`, у продакшені вимкнути |
| `sslRequired: none`, `accessTokenLifespan: 3600` | токен на годину по HTTP | HTTPS, 5–15 хвилин + refresh token |
| `publicClient: true` для серверного застосунку | секрету немає, клієнта може видати себе будь-хто | серверний застосунок = confidential-клієнт із секретом (ваш `practice-web`) |

Public-клієнт сам по собі не помилка: для SPA і мобільних застосунків інакше не можна, і захищає їх PKCE.
У шаблоні `client-authentication-method: none` якраз вмикає PKCE автоматично.

### 2.8. Токен у JavaScript

`/ui/token` віддає access token у браузер, сторінка кладе його в змінну JS. README шаблону сам каже, що це навчальне
спрощення. Ризик: будь-який XSS на сторінці краде токен, і він працює до завершення `exp` звідки завгодно.

**Як роблять насправді:** патерн BFF (backend for frontend). Браузер має лише cookie сесії (`HttpOnly`, `SameSite`),
а токен живе на сервері; запити до API йдуть через бекенд, який додає токен сам.

### 2.9. Немає перевірки `aud`

Resource server перевіряє підпис, `exp` та `iss`. Отже, токен, виданий у тому ж realm для **іншого** застосунку,
теж пройде. Деталі й виправлення: [T2-8](task-2-security-ii/T2-8-audience-validation.md).

### 2.10. Дрібніше

- `defaultSuccessUrl("/ui/index.html", true)`: `true` означає «завжди сюди», тож після входу користувач не повертається
  на сторінку, яку відкривав. У вас цього немає, і Spring повертає на збережений запит.
- У шаблоні для API не вказано `SessionCreationPolicy.STATELESS`. Bearer-автентифікація сесію й так не створює,
  але явний запис гарантує, що її не створить ніщо інше.
- `new ObjectMapper()` у кожному обробнику. У вас обробники — `@Component` і отримують налаштований `ObjectMapper` Spring.
- У шаблоні `RestAuthEntryPoint` не ставить заголовок `WWW-Authenticate`. У вас він делегує стандартному
  `BearerTokenAuthenticationEntryPoint`, тому клієнт бачить причину (`error="invalid_token"`).
- `anyRequest().permitAll()` у браузерному ланцюгу шаблону: нова сторінка за замовчуванням відкрита.
  У вас навпаки, `anyRequest().authenticated()` (deny by default).

## 3. Що треба знати напам'ять

**401 чи 403.** 401 — не знаємо, хто ви (немає токена, прострочений, зіпсований підпис). 403 — знаємо, але не можна.
За 401 відповідає `AuthenticationEntryPoint`, за 403 — `AccessDeniedHandler`.

**Чому entry point задано у двох місцях.**

```java
.oauth2ResourceServer(o -> o.authenticationEntryPoint(...))  // токен Є, але невалідний → BearerTokenAuthenticationFilter
.exceptionHandling(e -> e.authenticationEntryPoint(...))     // токена НЕМАЄ або бракує прав → ExceptionTranslationFilter
```

**Шлях запиту в API-ланцюгу.**
`BearerTokenAuthenticationFilter` → `JwtDecoder` (підпис за JWKS, `exp`, `iss`) → конвертер → `CurrentUserAuthenticationToken`
у `SecurityContextHolder` → `AuthorizationFilter` (правила URL) → контролер (`@AuthenticationPrincipal CurrentUser`) → `@PreAuthorize`.

**Два ланцюги, два способи довести особу.**

| | API-ланцюг | Браузерний ланцюг |
|---|---|---|
| Starter | `oauth2-resource-server` | `oauth2-client` |
| Що несе запит | `Authorization: Bearer <access token>` | cookie `JSESSIONID` |
| Хто отримує токен | клієнт сам, до запиту | застосунок, через Authorization Code Flow |
| Сесія / CSRF | немає / вимкнено | є / увімкнено |
| Без автентифікації | 401 JSON | 302 на сторінку входу |
| Principal | `CurrentUser` | `OidcUser` (або `User` після форми) |
| Звідки ролі | access token → конвертер | ID token → `GrantedAuthoritiesMapper` |

**Ролі Keycloak.** Лежать у `realm_access.roles` (ролі клієнта — у `resource_access.<client>.roles`).
Spring за замовчуванням читає `scope` і дає `SCOPE_*`, тому потрібен свій конвертер. `hasRole("ADMIN")` шукає authority `ROLE_ADMIN`.

**`@PreAuthorize`** працює лише з `@EnableMethodSecurity` і лише при виклику через проксі (не `this.method()`).

**Порядок правил.** Перше збіжне виграє: конкретні (`/api/v1/public/**`, `/api/v1/admin/**`) вище, `anyRequest()` останнім.

## 4. Перевірка

Перевірено на окремому екземплярі застосунку (порт 8090):

| Запит | Результат |
|---|---|
| `GET /api/v1/public/ping` без токена | 200 |
| `GET /api/v1/orders/my` без токена | 401 JSON + `WWW-Authenticate: Bearer` |
| те саме із зіпсованим токеном | 401 JSON + `error="invalid_token"` |
| `alice` → `/api/v1/orders/my`, `/my/tier` | 200 |
| `alice` → `/api/v1/admin/stats` | 403 JSON |
| `/api/v1/orders/999999` | 404 JSON |
| `/api/v1/orders/abc`, зіпсований JSON, порожні поля | 400 JSON |
| `PATCH /api/v1/orders/my` | 405 JSON |
| `/ui/index.html`, `/ui/token` без входу | 302 на `/login` |
| вхід через форму → `/admin-page` | 403 |
| вхід через форму → `/ui/token` | 302 на Keycloak |

Не перевірено: вхід через Keycloak у браузері з кнопками демо-сторінки (потрібен браузер) і 200 на
`/api/v1/admin/stats` для користувача `admin` (його пароль мені невідомий).

Спробуйте самі: перезапустіть застосунок, відкрийте `http://localhost:8080/ui/index.html` в інкогніто,
увійдіть через Keycloak і пройдіть кнопки по порядку.

## 5. Що не перенесено і чому

**`compose.yaml` + `spring-boot-docker-compose`.** У шаблоні Keycloak і realm піднімаються самі під час старту застосунку.
У вас Keycloak і PostgreSQL уже працюють як окремі контейнери (`practice-kc`, `practice-pg`) з налаштованим вручну realm;
автозапуск конфліктував би з ними за порти й підняв би порожній Keycloak. Що знати для екзамену:

- залежність `spring-boot-docker-compose` (`optional`) знаходить `compose.yaml` у корені й робить `up` при старті, `stop` при зупинці;
- для PostgreSQL чи Redis вона ще й сама підставляє параметри підключення; для Keycloak — ні, тому `issuer-uri` пишуть вручну;
- `start-dev --import-realm` + том із JSON дає відтворюваний realm (ролі, клієнти, користувачі) без кліків у консолі.
