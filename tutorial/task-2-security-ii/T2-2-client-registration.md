# T2-2. Реєстрація клієнта в `application.yaml`

[← до списку кроків](README.md) · попередній: [T2-1](T2-1-keycloak-web-client.md)

Файл: [application.yaml](../../src/main/resources/application.yaml)

## Що робимо

Розповідаємо Spring про клієнта `practice-web`: його id, секрет, які дані просити і де шукати Keycloak.
Залежність `spring-boot-starter-oauth2-client` у `pom.xml` уже є.

## Крок 1. Додати блок `client`

У `application.yaml` знайдіть `spring.security.oauth2`. Там уже є `resourceserver`. Додайте **поруч із ним**
(на тому самому рівні відступу) блок `client`:

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: http://localhost:8180/realms/practice
      client:
        registration:
          keycloak:
            client-id: practice-web
            client-secret: ${KEYCLOAK_WEB_CLIENT_SECRET}
            scope: openid, profile, email
        provider:
          keycloak:
            issuer-uri: http://localhost:8180/realms/practice
            user-name-attribute: preferred_username
```

У YAML відступи — це структура. `client` має стояти рівно під `resourceserver`, інакше Spring його не побачить.

## Що означає кожен рядок

| Рядок | Значення |
|---|---|
| `registration.keycloak` | Назва реєстрації (`registrationId`). Потрапляє в адреси `/oauth2/authorization/keycloak` і `/login/oauth2/code/keycloak`. |
| `client-id` | Client ID з Keycloak. |
| `client-secret` | Секрет із вкладки Credentials. Значення береться зі змінної середовища (крок 2). |
| `scope: openid` | Вмикає OIDC: без нього Keycloak не видасть ID Token, і це буде «голий» OAuth2. |
| `scope: profile, email` | Просимо ім'я й пошту користувача. |
| `provider.keycloak.issuer-uri` | За цією адресою Spring сам знаходить усі ендпоінти Keycloak (authorization, token, JWKS, logout). |
| `user-name-attribute` | Який claim вважати іменем користувача. Без цього `authentication.getName()` повертав би `sub` (UUID). |

Решту Spring підставляє сам: тип flow `authorization_code` і redirect URI `{baseUrl}/login/oauth2/code/{registrationId}`.

## Крок 2. Передати секрет через змінну середовища

Секрет не пишемо у файл, який потрапляє в git. `${KEYCLOAK_WEB_CLIENT_SECRET}` означає «візьми значення
зі змінної середовища з такою назвою».

**Для запуску з IDEA:** Run → Edit Configurations → `JavaExamApplication` → поле **Environment variables** →
`KEYCLOAK_WEB_CLIENT_SECRET=<секрет з Keycloak>`.
Якщо поля не видно: Modify options → Environment variables.

**Для запуску з термінала** (діє до закриття вікна PowerShell):

```powershell
$env:KEYCLOAK_WEB_CLIENT_SECRET = "<секрет з Keycloak>"
.\mvnw spring-boot:run
```

## Перевірка

Запустіть застосунок. Він має стартувати як раніше; видимих змін ще немає.

Типові помилки при старті:

| Повідомлення | Причина |
|---|---|
| `Could not resolve placeholder 'KEYCLOAK_WEB_CLIENT_SECRET'` | Змінну середовища не задано в цій конфігурації запуску. |
| `Unable to resolve Configuration with the provided Issuer of "http://localhost:8180/realms/practice"` | Keycloak не запущено. OAuth2-клієнт звертається до нього під час старту. |
| `Client id of registration 'keycloak' must not be empty` або реєстрацію не знайдено | Зсунуто відступи в YAML. |

## 📝 Для екзамену

**Питання 49 (production-ready).** Секрети не зберігають у репозиторії: їх передають через змінні середовища
або сховище секретів (Vault, Kubernetes Secrets). Секрет, що раз потрапив у git, лишається в історії назавжди.

**Питання 1.** Discovery-документ (`/.well-known/openid-configuration`) — частина OIDC. Завдяки йому клієнту
досить знати одну адресу `issuer-uri`, а не п'ять окремих ендпоінтів.
