# T3-3. `OrderService`: запис (verify, ArgumentCaptor)

[← до списку кроків](README.md) · попередній: [T3-2](T3-2-service-with-mocks.md) · теорія: [§6 стан і взаємодія](topic-intro.md#6-test-doubles-питання-12), [§7 Mockito](topic-intro.md#7-mockito)

Файли: [OrderService.java](../../src/main/java/com/harlamis/service/OrderService.java), [OrderServiceTest.java](../../src/test/java/com/harlamis/service/OrderServiceTest.java)

## Ідея

У T3-2 результат було видно у значенні, яке метод повертає. Тепер методи **змінюють** щось через залежність:
`save`, `delete`. Результат — це сам факт виклику і те, **що** в нього передали. Для цього є `verify` і `ArgumentCaptor`.

Завдань два: по одному на кожну техніку.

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
```

Статичні імпорти: `org.mockito.Mockito.verify`, `org.mockito.Mockito.never`.

## Завдання

| № | Вид | given | when | then |
|---|---|---|---|---|
| 1 | `thenAnswer` + `ArgumentCaptor` | `save` повертає аргумент | `createOrder(request, alice)` | у `save` передано `Order` з `ownerId` = id `alice` і полями із запиту |
| 2 | виняток + `verify(never())` | замовлення `bob`, викликає `alice` | `deleteOrder` | `OrderNotFoundException`; `delete` **не** викликано |

Підказки:

- **Кейс 1.** Власник береться з `CurrentUser`, а не з тіла запиту. В `OrderRequest` поля `ownerId` немає взагалі,
  і саме це не дає клієнту створити замовлення від чужого імені. Тест фіксує це правило.
  Запит: `new OrderRequest("Book", new BigDecimal("10.00"))`.
- **Кейс 2.** Два твердження в одному тесті: це одна поведінка («чуже не видаляється»).
- **BigDecimal.** Порівнюйте через `isEqualByComparingTo("10.00")`: `equals` у `BigDecimal` враховує scale
  (`10.0` і `10.00` не рівні).

## Самоперевірка

- У `createOrder` замініть `user.id()` на рядок `"hacker"`. Кейс 1 має впасти.
- У `deleteOrder` приберіть виклик `findAccessibleOrder` і видаляйте за id напряму. Має впасти кейс 2.

## Без завдання, але знати

- **`updateOrder` не викликає `save`**: Hibernate сам зробить `UPDATE` під час коміту (dirty checking).
  У unit-тесті Hibernate немає, тому перевірити можна лише стан об'єкта. Чи дійде зміна до БД, unit-тест сказати не може.
- **`orElse` проти `orElseGet`** (`UserProfileService.getOrCreate`): аргумент `orElse(repo.save(...))` обчислюється
  **завжди**, тож профіль зберігався б при кожному запиті. Ловиться тестом «профіль існує → `verify(repo, never()).save(any())`».

## 📝 Для екзамену

- **Стан чи взаємодія:** `getOrder` перевіряємо за результатом; `deleteOrder` — через `verify`, бо він `void`
  і єдиний його результат — виклик репозиторію. «Чого **не** сталося» перевіряється лише через `never()`.
- **ArgumentCaptor** потрібен, коли об'єкт народжується всередині методу. Якщо об'єкт є в тесті, досить `verify(repo).delete(order)`.
- **Межа unit-тесту:** dirty checking, транзакції, обмеження БД тут не перевіряються.
- **Надмірний `verify`** = тест, прив'язаний до реалізації: зміните `findById` на `getReferenceById` — тест упаде, хоча поведінка та сама.
