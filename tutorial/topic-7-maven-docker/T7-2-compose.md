# T7-2. Застосунок і база однією командою

[← до списку кроків](README.md) · попередній: [T7-1](T7-1-dockerfile.md) · теорія: [§2 Docker](topic-intro.md#2-docker-питання-21)

Файл: [docker-compose.yml](../../docker-compose.yml) (заготовка, корінь проєкту)

## Ідея

Описати два контейнери, `db` і `app`, так, щоб `docker compose up --build` піднімав усе з нуля. Ваші `practice-pg` і
застосунок в IDEA лишаються як є: у Compose своя база без опублікованого порту, а застосунок слухає на **8081**.

## Каркас файлу

```yaml
services:
  db:
    # …
  app:
    # …
volumes:
  db-data:
```

Compose сам створює мережу, у якій кожен сервіс доступний іншим **за своїм іменем**: для `app` база має адресу
`db:5432`.

## Сервіс `db`

| Ключ | Що вказати |
|---|---|
| `image` | `postgres:16` |
| `environment` | `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` — ті самі значення, що в `application.yaml` |
| `volumes` | `db-data:/var/lib/postgresql/data` — іменований том на папку з даними |
| `healthcheck` | див. нижче |

`ports` для бази **не пишіть**: застосунок бачить її всередині мережі Compose, а назовні вона не потрібна (і порт
5432 на хості вже зайнятий `practice-pg`).

```yaml
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U postgres -d practice"]
      interval: 3s
      timeout: 3s
      retries: 10
```

| Елемент | Значення |
|---|---|
| `pg_isready` | утиліта з образу postgres: код 0, коли сервер приймає з'єднання |
| `CMD-SHELL` | виконати рядок через оболонку всередині контейнера |
| `interval` / `retries` | як часто перевіряти і скільки невдач поспіль означають `unhealthy` |

## Сервіс `app`

| Ключ | Що вказати |
|---|---|
| `build` | `.` — зібрати образ із Dockerfile в поточній папці |
| `ports` | `"8081:8080"` — порт **хоста** : порт **контейнера** |
| `env_file` | `.env` — звідти береться `KEYCLOAK_WEB_CLIENT_SECRET` |
| `environment` | три змінні, див. нижче |
| `depends_on` | `db` з умовою `condition: service_healthy` |

Змінні середовища перекривають `application.yaml`. Правило імен (relaxed binding): великі літери, крапки й дефіси
замінюються на `_`:

| Властивість | Змінна | Значення |
|---|---|---|
| `spring.datasource.url` | `SPRING_DATASOURCE_URL` | адреса з іменем сервісу замість `localhost` |
| `spring.security.oauth2.resourceserver.jwt.issuer-uri` | `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI` | `http://host.docker.internal:8180/realms/practice` |
| `spring.security.oauth2.client.provider.keycloak.issuer-uri` | `SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_KEYCLOAK_ISSUER_URI` | те саме |

`host.docker.internal` — ім'я, за яким контейнер у Docker Desktop бачить ваш комп'ютер. Воно потрібне, бо Keycloak
(`practice-kc`) запущений окремо, поза цим Compose, і опублікований на порту 8180 хоста. Без цих двох змінних
застосунок не стартує: OAuth2-клієнт під час запуску читає метадані Keycloak за `issuer-uri`.

Форма `depends_on` з умовою:

```yaml
    depends_on:
      db:
        condition: service_healthy
```

## Запуск

```powershell
docker compose up --build -d
docker compose ps
docker compose logs -f app
curl.exe -i http://localhost:8081/api/v1/public/ping
```

| Команда | Значення |
|---|---|
| `up --build -d` | зібрати образи, створити й запустити все у фоні |
| `ps` | стан контейнерів; біля `db` має бути `(healthy)` |
| `logs -f app` | лог одного сервісу (`Ctrl+C` — вийти з перегляду) |
| `down` | зупинити й видалити контейнери та мережу; том лишається |
| `down -v` | те саме **разом із томами** (дані бази зникають) |

## Що маєте побачити

- у виводі `up`: `Container …-db-1 Healthy` і лише потім `Container …-app-1 Started`;
- `ping` → `200` і `pong (no auth required)`;
- у лозі `app`: `Started JavaExamApplication`.

## Варіація: токен, який не підходить

Отримайте токен як завжди (через `localhost:8180`) і зверніться до застосунку в контейнері:

```powershell
$t = (curl.exe -s -X POST http://localhost:8180/realms/practice/protocol/openid-connect/token -d grant_type=password -d client_id=practice-cli -d username=alice -d password=alice | ConvertFrom-Json).access_token
curl.exe -i http://localhost:8081/api/v1/orders/my -H "Authorization: Bearer $t"
curl.exe -i http://localhost:8080/api/v1/orders/my -H "Authorization: Bearer $t"
```

Другий запит (застосунок з IDEA, якщо він запущений) приймає цей токен, а перший повертає `401`. Прочитайте
заголовок `WWW-Authenticate` у відповіді й поясніть причину.

<details>
<summary>Відповідь</summary>

`The iss claim is not valid`. У токені `iss = http://localhost:8180/realms/practice`, бо ви зверталися до Keycloak за
цією адресою. Застосунок у контейнері налаштований на `http://host.docker.internal:8180/realms/practice` і порівнює
`iss` з цим рядком посимвольно. Підпис при цьому правильний, ключі ті самі.

У справжньому розгортанні Keycloak має одну зовнішню адресу (`KC_HOSTNAME`), яку бачать і браузер, і сервіси, тому
`iss` збігається для всіх. Локально те саме дає запис `host.docker.internal` у файлі `hosts` або Keycloak у тому
самому Compose з фіксованим hostname.

</details>

## Прибирання

```powershell
docker compose down -v
```

Файли `Dockerfile` і `docker-compose.yml` лишаються в проєкті, на роботу з IDEA вони не впливають.

## 📝 Для екзамену

`depends_on` без умови гарантує лише порядок **запуску контейнерів**. PostgreSQL після запуску ще кілька секунд не
приймає з'єднання, тому потрібні `healthcheck` і `condition: service_healthy` (або повторні спроби підключення на
боці застосунку).
