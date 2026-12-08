# T7-3. Маленький багатомодульний проєкт

[← до списку кроків](README.md) · попередній: [T7-2](T7-2-compose.md) · теорія: [§1 Multi-module](topic-intro.md#1-multi-module-maven-питання-20), [§3 спільна база](topic-intro.md#3-спільна-база-між-сервісами-питання-24)

Файли: нова папка `multi/` у корені проєкту. Основний `pom.xml` не чіпаємо.

## Ідея

Мінімальний приклад до питання 20: батьківський pom, бібліотека `common` з одним DTO і сервіс `order-service`, який
цей DTO повертає. База й безпека не потрібні.

```
multi/
├── pom.xml
├── common/
│   ├── pom.xml
│   └── src/main/java/com/harlamis/common/OrderCreatedEvent.java
└── order-service/
    ├── pom.xml
    └── src/main/java/com/harlamis/orders/OrderServiceApplication.java
```

## Крок 1. Батьківський `multi/pom.xml`

Що в ньому має бути:

| Елемент | Значення |
|---|---|
| `<parent>` | `spring-boot-starter-parent` `3.5.14` з `<relativePath/>` (як в основному `pom.xml`) |
| координати | `com.harlamis` : `shop` : `0.0.1-SNAPSHOT` |
| `<packaging>pom</packaging>` | цей проєкт сам нічого не збирає, він лише батько й агрегатор |
| `<modules>` | два `<module>`: `common`, `order-service` (це **назви папок**) |
| `<properties>` | `java.version` = `21` |
| `<dependencyManagement>` | версія для `com.harlamis:common` |

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>com.harlamis</groupId>
            <artifactId>common</artifactId>
            <version>${project.version}</version>
        </dependency>
    </dependencies>
</dependencyManagement>
```

`${project.version}` — версія того pom, у якому вираз обчислюється. Модулі успадковують версію від батька, тому всі
модулі завжди посилаються на `common` тієї самої версії.

`<relativePath/>` (порожній) каже Maven не шукати батька в папці вище, а брати з репозиторію. Без нього Maven
знайшов би `../pom.xml`, тобто основний проєкт `java-exam`, і видав би попередження.

## Крок 2. `multi/common/pom.xml`

Найкоротший pom у проєкті: `modelVersion`, `<parent>` з координатами `shop` і власний `<artifactId>common</artifactId>`.
`groupId` і `version` успадковуються. Ні залежностей, ні плагінів.

У `<parent>` модуля `<relativePath>` **не пишіть**: типове значення `../pom.xml` якраз вказує на `multi/pom.xml`.

Клас: `record OrderCreatedEvent(Long orderId, BigDecimal amount)` у пакеті `com.harlamis.common`.

## Крок 3. `multi/order-service/pom.xml`

| Елемент | Значення |
|---|---|
| `<parent>` | той самий `shop` |
| `<artifactId>` | `order-service` |
| залежності | `com.harlamis:common` **без версії** (вона з `dependencyManagement`) і `spring-boot-starter-web` |
| `<build>` | `spring-boot-maven-plugin` — лише тут, у сервісі |

Клас `OrderServiceApplication` у пакеті `com.harlamis.orders`: `@SpringBootApplication` з `main` і один
`@GetMapping("/event")`, що повертає `new OrderCreatedEvent(…)`. Для короткості можна поставити `@RestController`
на той самий клас.

## Крок 4. Зібрати

З кореня основного проєкту (`-f` вказує, який pom брати):

```powershell
.\mvnw.cmd -f multi\pom.xml package
```

У виводі знайдіть блок `Reactor Build Order`: `shop`, `common`, `order-service`. Порядок Maven вивів сам із
залежностей, а не з порядку рядків у `<modules>`.

Запуск (порт 8082, щоб не заважати основному застосунку):

```powershell
java -jar multi\order-service\target\order-service-0.0.1-SNAPSHOT.jar --server.port=8082
curl.exe http://localhost:8082/event
```

Щоб IDEA бачила модулі: правою кнопкою на `multi/pom.xml` → **Add as Maven Project**.

## Варіація: три експерименти з командами

Перед кожним виконайте `.\mvnw.cmd -f multi\pom.xml clean`.

1. `.\mvnw.cmd -f multi\pom.xml -pl order-service package`
2. `.\mvnw.cmd -f multi\pom.xml -pl order-service -am package`
3. Скопіюйте блок `<build>` зі `spring-boot-maven-plugin` у `common/pom.xml` і виконайте
   `.\mvnw.cmd -f multi\pom.xml package`. Потім приберіть.

Що відбулося в кожному випадку і чому?

<details>
<summary>Відповіді</summary>

1. Помилка `Could not find artifact com.harlamis:common:jar:0.0.1-SNAPSHOT`. `-pl` збирає лише вказаний модуль, а
   його залежність `common` Maven шукає в локальному репозиторії `~/.m2`, де її немає (ми робили `package`, а не
   `install`).
2. Успіх. `-am` (also make) додає до збирання модулі, від яких залежить вказаний: у reactor потрапляють `shop`,
   `common`, `order-service`.
3. Помилка в модулі `common`: `repackage failed: Unable to find main class`. Плагін намагається зробити з бібліотеки
   виконуваний jar. Навіть якби `main` там був, перепакований jar кладе класи в `BOOT-INF/classes`, і
   `order-service` не зміг би їх імпортувати. Тому плагін підключають лише в сервісах, а в батьківському pom —
   щонайбільше в `pluginManagement`.

</details>

## Зв'язок із питанням 24

Зверніть увагу, що лежить у `common`: подія, тобто **контракт**. Якби туди поклали `@Entity Order` з репозиторієм,
кожен сервіс, який підключив `common`, отримав би доступ до таблиці замовлень, і ми б прийшли до спільної бази через
спільний код.

## Прибирання

Папку `multi/` залиште: це ваш приклад для іспиту. Видаліть лише `multi/*/target`, якщо заважає
(`.\mvnw.cmd -f multi\pom.xml clean`).

## 📝 Для екзамену

Як додати другий сервіс: нова папка з `pom.xml` (батько `shop`, залежність на `common`, плагін Boot), свій клас із
`main`, рядок у `<modules>`. Свій `application.yaml` з іншим портом і своєю базою, свій Dockerfile, окремий сервіс у
Compose.
