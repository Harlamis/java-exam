# T3-3. `OrderService`: запис; `UserProfileService` (verify, ArgumentCaptor)

[← до списку кроків](README.md) · попередній: [T3-2](T3-2-service-with-mocks.md) · теорія: [§6 стан і взаємодія](topic-intro.md#6-test-doubles-питання-12), [§7 Mockito](topic-intro.md#7-mockito)

Файли:
- [OrderService.java](../../src/main/java/com/harlamis/service/OrderService.java), [OrderServiceTest.java](../../src/test/java/com/harlamis/service/OrderServiceTest.java)
- [UserProfileService.java](../../src/main/java/com/harlamis/service/UserProfileService.java), [UserProfileServiceTest.java](../../src/test/java/com/harlamis/service/UserProfileServiceTest.java) (заготовка)

## Ідея

У T3-2 результат було видно у значенні, яке метод повертає. Тепер методи **змінюють** щось через залежність:
`save`, `delete`. Результат — це сам факт виклику і те, **що** в нього передали. Для цього є `verify` і `ArgumentCaptor`.

## Що нового

### `thenAnswer`: мок, що повертає свій аргумент

`createOrder` робить `OrderResponse.from(orderRepository.save(order))`. Невивчений `save` поверне `null`,
і сервіс упаде з `NullPointerException`. Справжній `save` повертає збережену сутність, тож навчимо мок робити так само:

```java
when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
```

- `any(Order.class)` — matcher «будь-який `Order`». Конкретний об'єкт вказати неможливо: він створюється всередині сервісу.
- `thenAnswer(лямбда)` — відповідь обчислюється під час виклику. `invocation.getArgument(0)` — перший аргумент,
  з яким викликали `save`.
- Статичний імпорт: `org.mockito.ArgumentMatchers.any`.

### `ArgumentCaptor`: дістати об'єкт, який передали в мок

```java
@Captor
private ArgumentCaptor<Order> orderCaptor;          // поле тест-класу

// у тесті, ПІСЛЯ виклику сервісу:
verify(orderRepository).save(orderCaptor.capture());
Order saved = orderCaptor.getValue();
```

- `@Captor` створює розширення Mockito, як і `@Mock`. Імпорти: `org.mockito.Captor`, `org.mockito.ArgumentCaptor`.
- `capture()` ставиться на місце аргументу у `verify`. Одночасно перевіряє «`save` викликано один раз» і запам'ятовує аргумент.
- Далі звичайні `assertThat(saved.getOwnerId())...`.

### `verify` з режимами

```java
verify(orderRepository).delete(order);              // рівно один раз, саме цей об'єкт
verify(orderRepository, never()).delete(any());     // жодного разу, з будь-яким аргументом
verify(orderRepository, never()).save(any());
```

Статичні імпорти: `org.mockito.Mockito.verify`, `org.mockito.Mockito.never`.

## Тест-кейси для `OrderService`

| № | given | when | then |
|---|---|---|---|
| 1 | `save` повертає аргумент | `createOrder(request, alice)` | у `save` передано `Order` з `ownerId = "alice-id"` і полями із запиту |
| 2 | замовлення `alice`, викликає `alice` | `updateOrder` | поля сутності змінено; відповідь містить нові значення |
| 3 | замовлення `alice`, викликає `bob` | `updateOrder` | `OrderNotFoundException`; поля сутності **не** змінено |
| 4 | замовлення `alice`, викликає `alice` | `deleteOrder` | `delete` викликано саме з цим замовленням |
| 5 | замовлення `alice`, викликає `bob` | `deleteOrder` | `OrderNotFoundException`; `delete` **не** викликано |
| 6 | замовлення `alice`, викликає `admin` | `deleteOrder` | `delete` викликано |

Підказки:

- **Кейс 1 — найважливіший.** Власник береться з `CurrentUser`, а не з тіла запиту. В `OrderRequest` поля `ownerId`
  немає взагалі, і саме це не дає клієнту створити замовлення від чужого імені. Тест фіксує це правило.
  Запит: `new OrderRequest("Book", new BigDecimal("10.00"))`.
- **Кейс 2.** `updateOrder` не викликає `save`: Hibernate сам зробить `UPDATE` під час коміту (dirty checking).
  У unit-тесті Hibernate немає, тому перевірити можна лише стан об'єкта: `assertThat(order.getDescription())...`.
  Чи справді дійде до БД, unit-тест сказати **не може**. Це чесна межа цього рівня тестів.
- **Кейс 3.** Після `assertThatThrownBy(...)` додайте перевірку, що `order.getDescription()` лишився старим.
- **Кейс 5.** Два твердження: виняток і `verify(..., never())`. Це одна поведінка («чуже не видаляється»), тому один тест.
- **BigDecimal.** Порівнюйте через `isEqualByComparingTo("10.00")`: `equals` у `BigDecimal` враховує scale.

## `UserProfileServiceTest`

Каркас складіть самі за зразком `OrderServiceTest`: одна залежність-мок, один справжній сервіс, один `@Captor`.

| № | given | when | then |
|---|---|---|---|
| 1 | профіль існує (`findById` повертає його) | `getOrCreate(alice)` | повернуто саме його; `save` **не** викликано |
| 2 | профілю немає; `save` повертає аргумент | `getOrCreate(alice)` | у `save` передано профіль з `userId = "alice-id"` і тарифом `FREE` |

Підказки:

- Кейс 1 ловить класичну помилку: `orElse(repo.save(...))` замість `orElseGet(() -> repo.save(...))`.
  З `orElse` аргумент обчислюється **завжди**, і профіль перезаписувався б при кожному запиті. Перевірте:
  замініть у сервісі `orElseGet` на `orElse` (без лямбди) і подивіться, який тест упаде.
- Існуючий профіль зробіть з тарифом `PRO`, а не `FREE`. Інакше тест не відрізнить «повернули існуючий» від «створили новий».

## Самоперевірка

- У `createOrder` замініть `user.id()` на рядок `"hacker"`. Кейс 1 має впасти.
- У `deleteOrder` приберіть виклик `findAccessibleOrder` і видаляйте за id напряму. Мають впасти кейси 5 і, можливо, 4.
- Перегляньте всі свої `verify`. Кожен має відповідати на питання «який результат без нього не видно?».
  Якщо результат уже перевірено через `assertThat`, цей `verify` зайвий.

## 📝 Для екзамену

- **Стан чи взаємодія:** `getOrder` перевіряємо за результатом; `deleteOrder` — через `verify`, бо він `void`
  і єдиний його результат — виклик репозиторію. «Чого **не** сталося» перевіряється лише через `never()`.
- **ArgumentCaptor** потрібен, коли об'єкт народжується всередині методу. Якщо об'єкт є в тесті, досить `verify(repo).delete(order)`.
- **Межа unit-тесту:** dirty checking, транзакції, обмеження БД (`nullable = false`, довжини) тут не перевіряються.
- **Надмірний `verify`** = тест, прив'язаний до реалізації: зміните `findById` на `getReferenceById` — тест упаде, хоча поведінка та сама.
