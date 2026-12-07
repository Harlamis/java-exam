# Довідка: налаштування Keycloak з нуля

Це вже зроблено у вашому середовищі. Файл лишається як шпаргалка на випадок, якщо контейнер доведеться створити заново.

Пов'язаний файл: [application.yaml](../../src/main/resources/application.yaml)

## Навіщо `issuer-uri`

`issuer-uri` каже Spring, **хто** видає токени, яким ми довіряємо. Spring бере
`<issuer-uri>/.well-known/openid-configuration`, знаходить там `jwks_uri`, завантажує публічні ключі Keycloak
і перевіряє ними підпис кожного JWT. Ще він перевіряє, що claim `iss` у токені дослівно дорівнює `issuer-uri`.

Для resource server Spring Boot робить це **ліниво**, при першому запиті з токеном. Тому застосунок стартує
і без Keycloak, але кожен запит з Bearer-токеном отримає 401.

## Кроки

**1. Запустити Keycloak у Docker** (PowerShell, одна команда):

```powershell
docker run --name practice-kc -p 8180:8080 -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin -d quay.io/keycloak/keycloak:26.0 start-dev
```

- `-p 8180:8080`: усередині контейнера Keycloak слухає 8080, назовні 8180 (8080 займає Spring-застосунок).
- `start-dev`: режим розробки, HTTP без TLS і вбудована БД. У продакшені так не запускають.

Адмін-консоль: <http://localhost:8180>, логін `admin` / `admin`.

**2. Створити realm.** Випадний список зліва вгорі → Create realm → Realm name: `practice`.
Не працюйте в realm `master`: він для адміністрування самого Keycloak.

**3. Створити ролі.** Realm roles → Create role → `user`; ще раз → `admin`.

**4. Створити клієнт для ручних тестів.** Clients → Create client → Client ID: `practice-cli` → Next →
Client authentication: OFF → позначити **Direct access grants** → Save.
Direct access grants (password grant) дає змогу отримати токен одним `curl`-запитом. Тільки для навчання.

**5. Створити користувачів.** Users → Add user → Username, **Email, First name, Last name** → Create.
Credentials → Set password, Temporary: OFF. Role mapping → Assign role → Filter by realm roles.

| Користувач | Ролі |
|---|---|
| alice | user |
| bob | user |
| admin | user, admin |

**6. Перевірити discovery-документ:**
<http://localhost:8180/realms/practice/.well-known/openid-configuration>. Поле `issuer` має збігатися з `issuer-uri`.

**7. Отримати токен і викликати API** (PowerShell; саме `curl.exe`):

```powershell
$t = (curl.exe -s -X POST http://localhost:8180/realms/practice/protocol/openid-connect/token -d grant_type=password -d client_id=practice-cli -d username=alice -d password=alice | ConvertFrom-Json).access_token
curl.exe -i http://localhost:8080/api/v1/orders/my -H "Authorization: Bearer $t"
```

Вставте `$t` на <https://jwt.io> і знайдіть claims `sub`, `preferred_username`, `realm_access.roles`, `iss`, `exp`, `aud`.

## 📝 Для екзамену (Питання 2)

Сесія не потрібна, бо токен самодостатній (у ньому вже є, хто ти і які в тебе ролі) і підписаний приватним ключем
Keycloak. Сервіс перевіряє підпис публічним ключем з JWKS, `exp`/`nbf` та `iss`, і більше нічого не мусить пам'ятати
між запитами.
