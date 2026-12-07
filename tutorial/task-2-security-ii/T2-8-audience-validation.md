# T2-8. Бонус: перевірка `aud` у токені

[← до списку кроків](README.md) · попередній: [T2-7](T2-7-user-profile-provisioning.md)

Файл: [application.yaml](../../src/main/resources/application.yaml)

Крок необов'язковий, але закриває прогалину в Питанні 2.

## Проблема

Зараз API перевіряє в токені підпис, `exp` та `iss`. Цього досить, щоб знати: токен справжній і виданий нашим
Keycloak. Але в одному realm зазвичай багато застосунків. Токен, виданий для **іншого** сервісу, теж має
правильний підпис і правильний `iss`, тому наше API його прийме.

Для цього існує claim `aud` (audience): для кого призначено токен. Вставте свій токен на <https://jwt.io>:
зараз там `"aud": "account"`. Це значення Keycloak ставить за замовчуванням, і нам воно нічого не каже.

## Крок 1. Keycloak: додати нашу аудиторію в токен

1. Clients → `practice-cli` → вкладка **Client scopes**.
2. Відкрийте scope **practice-cli-dedicated** → **Configure a new mapper** (або Add mapper → By configuration) → **Audience**.
3. Заповніть:
   - Name: `orders-api-audience`
   - Included Custom Audience: `orders-api`
   - Add to access token: **ON**
4. Save.

Отримайте новий токен і перевірте на jwt.io: `aud` тепер містить `orders-api`.

## Крок 2. Spring: вимагати цю аудиторію

У `application.yaml` під `resourceserver.jwt`, поруч з `issuer-uri`, додайте:

```yaml
          audiences: orders-api
```

Тобто:

```yaml
      resourceserver:
        jwt:
          issuer-uri: http://localhost:8180/realms/practice
          audiences: orders-api
```

Spring Boot додасть до `JwtDecoder` ще один валідатор: токен приймається, лише якщо серед значень `aud`
є `orders-api`.

## Перевірка

1. Новий токен (з `orders-api` в `aud`) → `/api/v1/orders/my` → 200.
2. Тимчасово вимкніть мапер у Keycloak (або змініть `audiences` в yaml на `other-api`), отримайте токен → 401.
   Подивіться заголовок відповіді `WWW-Authenticate` (`curl.exe -i`): там буде пояснення про невалідний `aud`.
3. Поверніть налаштування.

## 📝 Для екзамену (Питання 2)

Що сервіс має перевірити, щоб довіряти JWT:

| Перевірка | Від чого захищає |
|---|---|
| підпис (публічним ключем з JWKS) | підроблений або змінений токен |
| `exp`, `nbf` | прострочений або ще не чинний токен |
| `iss` | токен від чужого сервера авторизації |
| `aud` | токен, виданий для іншого сервісу |

Перші три Spring перевіряє сам, щойно задано `issuer-uri`. `aud` треба ввімкнути явно: Spring не може
вгадати, як називається ваш сервіс.
