# T2-6. Вихід, який завершує і сесію Keycloak

[← до списку кроків](README.md) · попередній: [T2-5](T2-5-keycloak-roles.md)

Файл: [SecurityConfig.java](../../src/main/java/com/harlamis/security/SecurityConfig.java), метод `webSecurityFilterChain`

## Проблема: спробуйте самі

1. Увійдіть через Keycloak як `alice`.
2. Відкрийте <http://localhost:8080/logout> і підтвердіть вихід.
3. Відкрийте <http://localhost:8080/me> і натисніть посилання **keycloak**.

Ви знову залогінені, і пароль ніхто не спитав. Сесій насправді дві:

| Сесія | Де живе | Що робить стандартний `/logout` |
|---|---|---|
| сесія застосунку | cookie `JSESSIONID` на `localhost:8080` | видаляє |
| SSO-сесія Keycloak | cookie на `localhost:8180` | **не чіпає** |

Keycloak бачить свою живу сесію і одразу видає новий код без сторінки входу. На спільному комп'ютері це діра.

## Рішення: RP-Initiated Logout

Це частина стандарту OIDC: після локального виходу застосунок відправляє браузер на `end_session_endpoint`
Keycloak, той завершує свою сесію і повертає користувача назад. У Spring Security для цього є готовий клас
`OidcClientInitiatedLogoutSuccessHandler`.

Адресу повернення `http://localhost:8080/` ви вже дозволили в Keycloak у T2-1 (Valid post logout redirect URIs).

## Крок 1. Отримати `ClientRegistrationRepository`

Обробнику потрібно знати адресу `end_session_endpoint`. Вона лежить у реєстрації клієнта, яку Spring Boot
створив з `application.yaml`. Додайте другий параметр у метод-бін, Spring передасть його сам:

```java
public SecurityFilterChain webSecurityFilterChain(HttpSecurity http,
                                                  ClientRegistrationRepository clientRegistrationRepository)
        throws Exception {
```

## Крок 2. Створити обробник

Зараз метод складається з одного `return http...build();`. Перед `return` додайте:

```java
OidcClientInitiatedLogoutSuccessHandler logoutSuccessHandler =
        new OidcClientInitiatedLogoutSuccessHandler(clientRegistrationRepository);
logoutSuccessHandler.setPostLogoutRedirectUri("{baseUrl}/");
```

`{baseUrl}` — шаблон, який Spring замінить на адресу застосунку (`http://localhost:8080`).
Результат має збігатися з адресою, дозволеною в Keycloak.

## Крок 3. Підключити до ланцюга

Додайте в ланцюжок викликів, наприклад після `oauth2Login(...)`:

```java
.logout(logout -> logout.logoutSuccessHandler(logoutSuccessHandler))
```

Імпорти:

```java
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
```

## Перевірка

1. Нове вікно інкогніто, DevTools → Network → Preserve log.
2. Увійдіть через Keycloak як `alice`, відкрийте <http://localhost:8080/logout>, підтвердіть.
3. У Network має бути редірект на `localhost:8180/.../protocol/openid-connect/logout?id_token_hint=...&post_logout_redirect_uri=...`,
   а потім повернення на `http://localhost:8080/`.
4. Відкрийте `/me` → **keycloak** → тепер Keycloak питає логін і пароль.

Для користувача `web`, що увійшов через форму, обробник просто повертає на `/`: сесії Keycloak у нього немає.

## 📝 Для екзамену

**Питання 1.** Вхід через зовнішній IdP створює дві сесії, і вихід має завершити обидві.
`id_token_hint` у запиті на вихід — це ID Token користувача: так Keycloak розуміє, чию сесію закрити,
і не показує сторінку підтвердження.

**Питання 3.** Чому `/logout` приймає лише POST. Вихід змінює стан, тому захищений CSRF-токеном.
Інакше чужий сайт міг би розлогінити користувача картинкою `<img src=".../logout">`.
Сторінка, яку ви бачите на `GET /logout`, — це форма з кнопкою, що шле POST з токеном.
В API-ланцюгу logout не потрібен узагалі: сесії там немає, токен просто перестає діяти після `exp`.
