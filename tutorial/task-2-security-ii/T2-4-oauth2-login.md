# T2-4. `oauth2Login` поруч із `formLogin` і розбір flow у браузері

[← до списку кроків](README.md) · попередній: [T2-3](T2-3-web-controller.md)

Файл: [SecurityConfig.java](../../src/main/java/com/harlamis/security/SecurityConfig.java), метод `webSecurityFilterChain`

Це центральний крок завдання: ви побачите Authorization Code Flow з Питання 1 на власні очі.

## Крок 1. Увімкнути вхід через Keycloak

У `webSecurityFilterChain` після рядка `.formLogin(Customizer.withDefaults())` додайте ще один виклик:

```java
.oauth2Login(Customizer.withDefaults())
```

`formLogin` **не видаляйте**. Тепер у ланцюга два способи довести, хто ти: форма з локальним користувачем `web`
і вхід через Keycloak. Це і є *combining providers* з назви лекції.

`oauth2Login` додає в ланцюг два фільтри:

| Фільтр | Адреса | Що робить |
|---|---|---|
| `OAuth2AuthorizationRequestRedirectFilter` | `/oauth2/authorization/keycloak` | відправляє браузер на сторінку входу Keycloak |
| `OAuth2LoginAuthenticationFilter` | `/login/oauth2/code/keycloak` | приймає повернення з кодом, обмінює код на токени, створює сесію |

Нових імпортів не потрібно: `Customizer` уже імпортовано.

## Крок 2. Подивитися на сторінку входу

Перезапустіть застосунок, відкрийте **нове вікно інкогніто** і перейдіть на <http://localhost:8080/me>.

На сторінці `/login` тепер два блоки: форма з логіном і паролем та посилання **keycloak**.
Spring згенерував сторінку сам, бо побачив у ланцюгу обидва механізми.

Якби `formLogin` не було і реєстрація була одна, Spring не показував би сторінку вибору, а одразу відправляв би
на Keycloak.

## Крок 3. Простежити flow у DevTools

Відкрийте DevTools (`F12`) → вкладка **Network** → позначте **Preserve log**, щоб записи не зникали при редіректах.
Натисніть посилання **keycloak**, увійдіть як `alice`. Знайдіть у списку запитів ці кроки:

| № | Запит | Відповідь | На що дивитися |
|---|---|---|---|
| 1 | `GET /me` | `302` → `/login` | Користувач не залогінений. Spring запам'ятав у сесії, куди він ішов. |
| 2 | `GET /oauth2/authorization/keycloak` | `302` → `localhost:8180/.../auth?...` | Параметри в адресі: `response_type=code`, `client_id=practice-web`, `scope`, `redirect_uri`, `state`, `nonce`. |
| 3 | сторінка і `POST` на `localhost:8180` | `302` → `localhost:8080/login/oauth2/code/keycloak?code=...&state=...` | Пароль пішов **на Keycloak**. Наш застосунок його не бачив. |
| 4 | `GET /login/oauth2/code/keycloak?code=...` | `302` → `/me` | У запиті `code` і той самий `state`. У відповіді новий cookie `JSESSIONID`. |
| 5 | `GET /me` | `200` | JSON з користувачем. |

Між кроками 4 і 5 є ще один запит, якого **в браузері не видно**: сервер застосунку сам звертається до Keycloak
(`POST .../protocol/openid-connect/token`) з `code` і секретом клієнта та отримує ID Token, Access Token і Refresh Token.
Це back channel.

Щоб побачити його, тимчасово додайте в `application.yaml` (на верхньому рівні, не всередині `spring:`):

```yaml
logging:
  level:
    org.springframework.security: DEBUG
    org.springframework.web.client: DEBUG
```

Після перевірки приберіть: логів стає дуже багато.

## Крок 4. Порівняти з входом через форму

Після входу через Keycloak `/me` покаже приблизно таке:

```json
{"name":"alice","principalType":"DefaultOidcUser","authorities":["OIDC_USER","SCOPE_email","SCOPE_openid","SCOPE_profile"]}
```

Порівняйте з результатом із T2-3:

| | форма (`web`) | Keycloak (`alice`) |
|---|---|---|
| `principalType` | `User` | `DefaultOidcUser` |
| authorities | `ROLE_USER` | `OIDC_USER`, `SCOPE_...` |

Тепер увійдіть через Keycloak як `admin` (нове вікно інкогніто) і відкрийте <http://localhost:8080/admin-page>.
Буде **403**, хоча в Keycloak цей користувач має роль `admin`. Ролей `ROLE_*` у списку authorities немає взагалі.
Чому так і як це виправити — у [T2-5](T2-5-keycloak-roles.md).

## Якщо щось не працює

| Симптом | Причина |
|---|---|
| Keycloak показує `Invalid parameter: redirect_uri` | Адреса у Valid redirect URIs (T2-1) не збігається з `http://localhost:8080/login/oauth2/code/keycloak`. |
| Після входу помилка `invalid_client` / `unauthorized_client` | Неправильний секрет у змінній середовища або в клієнта вимкнено Client authentication. |
| Після входу знову сторінка логіну з `?error` | Дивіться лог застосунку: там буде причина (найчастіше секрет або `issuer`). |

## 📝 Для екзамену (Питання 1)

**Навіщо OIDC, якщо є OAuth2.** OAuth2 відповідає на питання «що цьому застосунку дозволено» і видає Access Token.
Хто саме користувач, він не стандартизує. OIDC додає шар автентифікації: scope `openid`, **ID Token** (JWT з даними
про користувача, призначений клієнту), ендпоінт `/userinfo` і discovery-документ.

**Що відбувається між браузером, застосунком і Keycloak** — це таблиця з кроку 3 плюс back-channel запит.

**Навіщо `state`.** Застосунок генерує випадкове значення, кладе в сесію і шле в Keycloak. Коли користувач
повертається, значення мають збігтися. Це захист від CSRF: зловмисник не може змусити жертву «завершити» чужий вхід.

**Навіщо `nonce`.** Те саме, але для ID Token: значення повертається всередині токена, тож перехоплений
старий токен не підсунеш повторно.

**Чому в адресі `code`, а не токени.** Адреса видима в історії браузера, логах проксі, заголовку Referer.
Код одноразовий, живе секунди і без секрету клієнта нічого не дає.

**PKCE.** Додатковий захист коду: клієнт шле хеш випадкового рядка (`code_challenge`) на початку, а сам рядок
(`code_verifier`) — під час обміну коду. Для public-клієнтів обов'язковий, для confidential рекомендований.
У нашій версії Spring Security для confidential-клієнта він за замовчуванням вимкнений.

**Питання 3.** `oauth2Login` і `oauth2ResourceServer` — різні речі. Перший *отримує* токени від імені користувача
і тримає сесію (браузер). Другий лише *перевіряє* токен, який приніс клієнт (API).
