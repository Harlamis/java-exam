# T8-4. Чому не працює (читання, без коду)

[← до списку кроків](README.md) · попередній: [T8-3](T8-3-scaling-consumers.md)

П'ять фрагментів. Спершу дайте свою відповідь, потім відкрийте.

## 1. Подія є, а замовлення немає

```java
@Transactional
public OrderResponse createOrder(OrderRequest request, CurrentUser user) {
    Order order = orderRepository.save(new Order(user.id(), request.description(), request.amount()));
    kafkaTemplate.send("orders", order.getId().toString(), "created");
    validateLimits(order);          // може кинути виняток
    return OrderResponse.from(order);
}
```

<details><summary>Відповідь</summary>

Kafka не бере участі в транзакції бази. Якщо `validateLimits` кине виняток, транзакція відкотиться, а подія вже
пішла: споживачі дізнаються про замовлення, якого не існує. Зворотний варіант (надіслати після коміту) дає «замовлення
є, події немає», якщо застосунок упаде між комітом і відправкою. Рішення: transactional outbox (подія записується в
таблицю в тій самій транзакції, окремий процес відправляє) або принаймні
`@TransactionalEventListener(phase = AFTER_COMMIT)`.

</details>

## 2. Клієнтові списали гроші двічі

```java
@KafkaListener(topics = "payments", groupId = "billing")
public void onPayment(PaymentEvent event) {
    accountRepository.decreaseBalance(event.accountId(), event.amount());
}
```

<details><summary>Відповідь</summary>

Доставка at-least-once: якщо застосунок упав після зміни балансу, але до фіксації offset, або стався rebalance,
повідомлення прийде знову. Операція «зменшити на» не ідемпотентна. Потрібна таблиця оброблених `eventId` з унікальним
індексом у тій самій транзакції, що й зміна балансу.

</details>

## 3. Статуси замовлення приходять не по порядку

```java
kafkaTemplate.send("order-status", status);   // без ключа
```

Топік має 6 партицій.

<details><summary>Відповідь</summary>

Без ключа повідомлення розкидаються по партиціях, а порядок гарантовано лише в межах однієї. `PAID` і `SHIPPED`
одного замовлення можуть прочитати різні споживачі в будь-якій послідовності. Ключем має бути id замовлення.

</details>

## 4. Додали ще чотири екземпляри сервісу, а швидше не стало

Топік має 2 партиції, було 2 екземпляри споживача, стало 6.

<details><summary>Відповідь</summary>

У групі одну партицію читає один споживач. Чотири з шести екземплярів не отримали партицій і простоюють. Треба
збільшувати кількість партицій (і пам'ятати, що це змінює розподіл ключів) або пришвидшувати сам обробник.

</details>

## 5. Споживач постійно «перепідключається», lag росте

```java
@KafkaListener(topics = "reports", groupId = "reports")
public void onReport(String id) {
    reportService.buildHugeReport(id);   // 7–10 хвилин
}
```

<details><summary>Відповідь</summary>

Між викликами `poll()` проходить більше, ніж `max.poll.interval.ms` (типово 5 хвилин). Брокер вважає споживача
мертвим, забирає партицію, починається rebalance; offset не зафіксовано, тому те саме повідомлення видається знову —
і так по колу. Рішення: слухач лише приймає завдання й передає довгу роботу далі (свій пул, Quartz, таблиця завдань),
або зменшити `max.poll.records` і збільшити `max.poll.interval.ms`. Для довгих завдань черга завдань (RabbitMQ)
часто підходить краще за Kafka.

</details>
