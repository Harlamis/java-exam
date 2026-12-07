# T3-2. `OrderService`: читання й доступ (Mockito, stub'и)

[← до списку кроків](README.md) · попередній: [T3-1](T3-1-first-unit-tests.md) · теорія: [§6 test doubles](topic-intro.md#6-test-doubles-питання-12), [§7 Mockito](topic-intro.md#7-mockito), [§8 приватні методи](topic-intro.md#8-приватні-методи-питання-8)

Файли:
- [OrderService.java](../../src/main/java/com/harlamis/service/OrderService.java)
- [OrderServiceTest.java](../../src/test/java/com/harlamis/service/OrderServiceTest.java) (заготовка)

## Ідея

`OrderService` залежить від `OrderRepository`, а той — від БД. У unit-тесті БД немає, тому репозиторій підміняємо
моком і самі кажемо йому, що повертати. Справжнім лишається лише `OrderService`.

## Каркас класу

```java
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderService orderService;

    private final CurrentUser alice = new CurrentUser("alice-id", "alice", Set.of("USER"));
    // bob і admin додайте самі
}
```

| Елемент | Що робить |
|---|---|
| `@ExtendWith(MockitoExtension.class)` | вмикає Mockito для цього класу: без нього `@Mock`-поля лишаться `null` |
| `@Mock` | Mockito генерує реалізацію інтерфейсу `OrderRepository`, усі методи якої повертають «порожнє» |
| `@InjectMocks` | Mockito створює **справжній** `OrderService`, передаючи моки в конструктор (той, що від `@RequiredArgsConstructor`) |
| поля `alice`, `bob` | звичайні об'єкти. JUnit створює новий екземпляр тест-класу на кожен тест, тож вони щоразу свіжі |

Імпорти: `org.junit.jupiter.api.extension.ExtendWith`, `org.mockito.junit.jupiter.MockitoExtension`,
`org.mockito.Mock`, `org.mockito.InjectMocks`.

Якщо в частині A кроку T3-1 ви не прибрали `userProfileRepository` з `OrderService`, конструктор вимагатиме другий
аргумент і Mockito мовчки передасть `null`. Це та сама «мовчазність» `@InjectMocks` з теорії.

## Розібраний приклад

```java
@Test
void getOrder_ownOrder_returnsIt() {
    // given
    Order order = new Order("alice-id", "Book", new BigDecimal("10.00"));
    order.setId(1L);
    when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

    // when
    OrderResponse response = orderService.getOrder(1L, alice);

    // then
    assertThat(response.id()).isEqualTo(1L);
    assertThat(response.description()).isEqualTo("Book");
}
```

- `order.setId(1L)`: id зазвичай призначає БД під час `INSERT`. БД тут немає, тому ставимо самі (сетер згенерував Lombok).
- `when(мок.метод(аргументи)).thenReturn(значення)`: «коли викличуть саме з таким аргументом — поверни це».
  Для будь-якого іншого id мок і далі повертатиме `Optional.empty()`.
- `findById` повертає `Optional<Order>`, тому і в `thenReturn` потрібен `Optional.of(...)`, а не сам `order`.
- `verify(orderRepository).findById(1L)` тут **не пишемо**: якби сервіс не звернувся до репозиторію,
  він не мав би що повернути, і `assertThat` уже впав би. Перевірка стану покриває це сама.
- Статичний імпорт: `org.mockito.Mockito.when`.

## Тест-кейси

Приватний `findAccessibleOrder` тестуємо **через** `getOrder` ([§8](topic-intro.md#8-приватні-методи-питання-8)).
Відкрийте його й порахуйте шляхи: замовлення немає; є і я власник; є, я не власник, але адмін; є, я не власник і не адмін.

| № | given | when | then |
|---|---|---|---|
| 1 | замовлення `alice`, викликає `alice` | `getOrder` | повертає його (приклад вище) |
| 2 | репозиторій нічого не знаходить | `getOrder(99L, alice)` | `OrderNotFoundException` |
| 3 | замовлення `alice`, викликає `bob` | `getOrder` | `OrderNotFoundException` (не «доступ заборонено»!) |
| 4 | замовлення `alice`, викликає `admin` | `getOrder` | повертає його |
| 5 | у `alice` два замовлення | `getMyOrders(alice)` | два `OrderResponse` з правильними полями |
| 6 | у користувача немає замовлень | `getMyOrders` | порожній список, не `null` |

Підказки:

- **Кейс 2.** Нічого навчати не треба: невивчений мок сам повертає `Optional.empty()`. Перевірка винятку —
  `assertThatThrownBy(() -> ...)` з [§5](topic-intro.md#5-assertj). Додайте `.hasMessageContaining("99")`: повідомлення потрапляє клієнту в JSON.
- **Кейс 3 — головний тест цього класу.** Він захищає від IDOR (Питання 6). Спробуйте після написання тимчасово
  прибрати перевірку власника в сервісі: тест має впасти.
- **Кейс 4.** Потрібен користувач із роллю `ADMIN` і `id`, відмінним від власника.
- **Кейс 5.** Навчаєте `findAllByOwnerId("alice-id")` повертати `List.of(o1, o2)`. Для перевірки зручний
  `assertThat(result).extracting(OrderResponse::description).containsExactly(...)`.
- Створення `Order` повторюється. Винесіть у приватний метод тест-класу, наприклад `order(Long id, String ownerId)`.
  Але **stub'и (`when`) у `@BeforeEach` не виносьте**: тест, якому вони не потрібні, впаде з `UnnecessaryStubbingException`.

## Чого цей тест НЕ перевіряє

Це обов'язково треба розуміти (і сказати на екзамені):

- **`@PreAuthorize("hasRole('ADMIN')")` на `countOrders()`.** Анотацію обробляє проксі Spring, а тут Spring немає.
  Виклик `orderService.countOrders()` у unit-тесті пройде для будь-кого. Це перевіряється зрізом у [T3-5](T3-5-webmvc-slice.md).
- **`@Transactional`.** Те саме: транзакцій немає.
- **SQL.** `findAllByOwnerId` — мок. Чи правильно Spring Data будує запит із назви методу, покаже [T3-6](T3-6-datajpa-slice.md).

## Самоперевірка

- Шість зелених тестів, кожен виконується за мілісекунди.
- У `findAccessibleOrder` замініть `||` на `&&`. Які тести впали? Має впасти щонайменше два (власник і адмін). Поверніть.
- Приберіть у кейсі 3 рядок `when(...)`. Тест лишився зеленим? Тоді він перевіряв «замовлення немає», а не «чуже замовлення».
  Саме тому given має бути видно в тесті.

## 📝 Для екзамену

- **П.8:** `findAccessibleOrder` приватний; чотири його шляхи покрито чотирма тестами публічного `getOrder`.
  Якщо метод перейменувати чи вбудувати в `getOrder`, тести не зміняться.
- **П.7, приклад хорошого тесту:** кейс 3. Одна поведінка, зрозуміла назва, падає лише коли зламано правило доступу.
- **П.7, приклад поганого:** той самий тест із `verify(orderRepository, times(1)).findById(1L)` замість перевірки винятку.
  Він пройде, навіть якщо сервіс віддасть `bob` чуже замовлення.
- Сервіс приймає `CurrentUser` параметром, а не читає `SecurityContextHolder`. Тому в тесті досить `new CurrentUser(...)`.
