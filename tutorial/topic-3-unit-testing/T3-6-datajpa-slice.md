# T3-6. Зріз JPA для `OrderRepository` (`@DataJpaTest`)

[← до списку кроків](README.md) · попередній: [T3-5](T3-5-webmvc-slice.md) · теорія: [§9 test slices](topic-intro.md#9-spring-у-тестах-і-test-slices)

Файли:
- [OrderRepository.java](../../src/main/java/com/harlamis/repository/OrderRepository.java)
- [OrderRepositoryTest.java](../../src/test/java/com/harlamis/repository/OrderRepositoryTest.java) (заготовка)
- [pom.xml](../../pom.xml)

Потрібен запущений контейнер `practice-pg`.

## Ідея

У всіх попередніх тестах `findAllByOwnerId` був моком. Чи правильний SQL будує Spring Data з цієї назви, досі не перевіряв ніхто.
Колись ви вже помилялися саме тут (`findAllByOwnerUserId`). Мок такої помилки не зловить; зловить лише справжня БД.

## Каркас

```java
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class OrderRepositoryTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private TestEntityManager entityManager;
}
```

| Елемент | Що робить |
|---|---|
| `@DataJpaTest` | піднімає лише JPA: сутності, репозиторії, `DataSource`, транзакції. Контролерів, сервісів, безпеки немає |
| …і ще | **кожен тест виконується в транзакції, яка наприкінці відкочується**. Дані тесту в БД не лишаються |
| `@AutoConfigureTestDatabase(replace = NONE)` | за замовчуванням зріз замінює вашу БД на вбудовану (H2) і падає, якщо її немає на classpath. `NONE` = «бери `datasource` з `application.yaml`» |
| `TestEntityManager` | спрощений `EntityManager` для підготовки даних у тесті |

Імпорти: `org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest`,
`org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase`,
`org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager`.

## Перший запуск упаде, і це частина завдання

Напишіть будь-який тест і запустіть. Побачите знайоме:

```
FATAL: invalid value for parameter "TimeZone": "Europe/Kiev"
```

Ви вже виправляли це рядком `TimeZone.setDefault(...)` у `main`. Але **тести `main` не викликають**: контекст піднімає
тестовий фреймворк. Виправляти треба там, де запускається JVM тестів, — у плагіні Surefire в `pom.xml`:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-surefire-plugin</artifactId>
    <configuration>
        <argLine>-Duser.timezone=UTC</argLine>
    </configuration>
</plugin>
```

- `maven-surefire-plugin` — плагін, що запускає тести у фазі `test`. Версію задає `spring-boot-starter-parent`.
- `argLine` — аргументи JVM, у якій виконуються тести. `-Duser.timezone=UTC` задає часовий пояс за замовчуванням.
- Після зміни `pom.xml`: **Reload Maven** (`Ctrl+Shift+O`). IDEA бере `argLine` із Surefire і для запуску через зелений трикутник.

Мітка `TODO [T3-6]` у `pom.xml` показує місце.

## Розібраний приклад: підготовка даних

```java
// given
entityManager.persist(new Order("owner-a", "A1", new BigDecimal("1.00")));
entityManager.persist(new Order("owner-b", "B1", new BigDecimal("3.00")));
entityManager.flush();
entityManager.clear();
```

| Виклик | Навіщо |
|---|---|
| `persist(entity)` | ставить сутність у persistence context (кеш першого рівня). Для `IDENTITY` одразу робить `INSERT`, щоб отримати id |
| `flush()` | примусово відправляє накопичений SQL у БД, не завершуючи транзакцію |
| `clear()` | очищає кеш. Без цього Hibernate може повернути об'єкти з пам'яті, і тест не доведе, що дані **читаються з БД** |

Чому дані готуємо через `TestEntityManager`, а не через `orderRepository.save(...)`: щоб не перевіряти репозиторій ним самим.

## Тест-кейси

| № | given | when | then |
|---|---|---|---|
| 1 | два замовлення власника A, одне власника B | `findAllByOwnerId("owner-a")` | рівно два замовлення A |
| 2 | замовлень власника немає | `findAllByOwnerId("nobody")` | порожній список |
| 3 | збережене замовлення | прочитати після `flush` + `clear` | `amount` дорівнює збереженому; id призначено |
| 4 | замовлення з `description = null` | `persist` + `flush` | виняток (який саме — з'ясуйте) |

Підказки:

- **Власники.** БД — ваша робоча `practice`, у ній можуть бути справжні рядки. Беріть id, яких там точно немає
  (`"test-owner-a"`), і перевіряйте **лише свої** дані. Саме тому кейс 1 — це «рівно два для owner-a», а не «всього три рядки».
- **Кейс 1.** `assertThat(result).extracting(Order::getDescription).containsExactlyInAnyOrder("A1", "A2")`.
  Порядок без `ORDER BY` не гарантований, тому `InAnyOrder`.
- **Кейс 3.** `entityManager.find(Order.class, id)`; суму порівнюйте через `isEqualByComparingTo`. Це перевірка мапінгу
  `precision = 10, scale = 2`.
- **Кейс 4.** `@Column(nullable = false)` перевіряє і Hibernate, і сама БД. З'ясуйте дослідом, де саме вилітає виняток
  (на `persist` чи на `flush`) і якого він типу, і зафіксуйте це в тесті. Обгорніть обидва виклики в одну лямбду `assertThatThrownBy`.
- SQL друкується в консоль (`show-sql: true`): подивіться, у що перетворилася назва `findAllByOwnerId`.

## Обмеження цього підходу

Тест ходить у **вашу** базу розробника. Через відкат це безпечно, але погано з погляду FIRST:

- тест не працює без запущеного контейнера (не *isolated*);
- залежить від того, що лежить у БД і яка там схема (не *repeatable*);
- на CI такої бази немає.

Варіанти: H2 у пам'яті (швидко, але це **інша** СУБД: інші типи, інший SQL, інша поведінка обмежень)
або **Testcontainers** — чистий PostgreSQL у Docker на час тестів. Це окрема тема курсу, там цей тест переробимо.

## Самоперевірка

- Перейменуйте метод репозиторію на `findAllByOwnerUserId`. Тест має впасти ще на старті контексту
  (`No property 'ownerUserId' found for type 'Order'`). Поверніть назву.
- Після прогону перевірте, що тестових рядків у БД немає:
  `docker exec practice-pg psql -U postgres -d practice -c "select count(*) from orders where owner_id like 'test-%'"` → 0.
- Приберіть `flush()` і `clear()` у кейсі 3. Тест лишився зеленим? Подумайте, що він тепер перевіряє.

## 📝 Для екзамену

- **Що мокати не варто:** репозиторій у тесті самого репозиторію. SQL перевіряється лише справжньою БД.
- **Відкат транзакції** в `@DataJpaTest` дає ізоляцію тестів без ручного прибирання.
- **`flush` + `clear`** — щоб читання йшло в БД, а не в кеш першого рівня.
- **Тести не викликають `main`**: усе, що налаштовано там (часовий пояс), для тестів треба задати окремо.
- **H2 проти справжньої СУБД:** зелений тест на H2 не гарантує роботи на PostgreSQL.
