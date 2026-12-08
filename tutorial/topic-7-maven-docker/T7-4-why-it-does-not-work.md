# T7-4. Чому не працює (читання, без коду)

[← до списку кроків](README.md) · попередній: [T7-3](T7-3-multi-module.md)

Шість фрагментів. Спершу дайте свою відповідь, потім відкрийте.

## 1. Контейнер не бачить базу

```yaml
services:
  db:
    image: postgres:16
    ports: ["5432:5432"]
  app:
    build: .
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://localhost:5432/practice
```

<details><summary>Відповідь</summary>

`localhost` у контейнері `app` — це сам `app`. Потрібно `db:5432` (ім'я сервісу). Публікація порту на хості тут не
допомагає і для зв'язку між контейнерами не потрібна.

</details>

## 2. Застосунок інколи падає під час старту

```yaml
  app:
    build: .
    depends_on:
      - db
```

<details><summary>Відповідь</summary>

Коротка форма `depends_on` чекає лише запуску контейнера `db`, а PostgreSQL ще ініціалізується. Потрібні `healthcheck`
у `db` і `depends_on: db: condition: service_healthy`. «Інколи» — бо це перегони: на швидкому диску база встигає.

</details>

## 3. Кожне збирання завантажує залежності заново

```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY . .
RUN mvn -q -B package -DskipTests
```

<details><summary>Відповідь</summary>

`COPY . .` інвалідує кеш при будь-якій зміні будь-якого файлу, а завантаження залежностей відбувається в наступному
шарі. Спершу `COPY pom.xml .` і `RUN mvn dependency:go-offline`, потім `COPY src src`. Додатково: без `.dockerignore`
у контекст потрапляє `target`, який змінюється при кожному локальному збиранні.

</details>

## 4. Після `docker compose down` зникли дані

```yaml
  db:
    image: postgres:16
    environment:
      POSTGRES_PASSWORD: postgres
```

<details><summary>Відповідь</summary>

Немає іменованого тому. Дані лежать у файловій системі контейнера (точніше, в анонімному томі, який більше ні до чого
не прив'язаний) і з новим контейнером починаються з нуля. Потрібно `volumes: - db-data:/var/lib/postgresql/data` і
оголошення `db-data` в кореневому `volumes`. З іменованим томом дані знищує лише `down -v`.

</details>

## 5. Сервіс не компілюється: `package com.shop.common does not exist`

```xml
<!-- parent pom.xml -->
<build>
    <plugins>
        <plugin>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-maven-plugin</artifactId>
        </plugin>
    </plugins>
</build>
```

У `common` є клас із `main` для ручної перевірки.

<details><summary>Відповідь</summary>

`<plugins>` у батьку застосовує плагін до **всіх** модулів, зокрема до `common`. Його jar перепаковується у
виконуваний, класи опиняються в `BOOT-INF/classes`, і компілятор сервісу їх не знаходить. (Якби `main` у `common`
не було, збирання впало б раніше з `Unable to find main class`.) Плагін має бути в `pluginManagement` батька і в
`<plugins>` лише сервісів.

</details>

## 6. Після перейменування колонки впав сусідній сервіс

`order-service` і `report-service` підключають модуль `shared-model` з `@Entity Order` і працюють з однією базою.
Команда замовлень перейменувала поле `total` на `amount`, додала міграцію і випустила свій сервіс.

<details><summary>Відповідь</summary>

`report-service` зі старою версією `shared-model` і далі надсилає SQL із колонкою `total`, якої вже немає. Спільна
схема змушує випускати обидва сервіси одночасно, а це вже не незалежні сервіси. Правильно: таблиця належить
`order-service`, а `report-service` отримує дані через API чи події і зберігає власну проєкцію. Якщо спільна база
тимчасово неминуча — міграції у два кроки (додати нову колонку, перевести всіх читачів, потім видалити стару).

</details>
