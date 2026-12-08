# T5-3. Чому `@Transactional` не працює

[← до списку кроків](README.md) · попередній: [T5-2](T5-2-self-invocation.md) · теорія: [§7](topic-intro.md#7-transactional-як-аспект-питання-16)

Код у проєкт писати не треба. Для кожного фрагмента: **що опиниться в БД**, **чому** і **як виправити**.

## 1. Імпорт замовлень

```java
@Service
public class ImportService {
    public void importAll(List<OrderRequest> requests) {
        for (OrderRequest r : requests) {
            saveOne(r);
        }
    }

    @Transactional
    public void saveOne(OrderRequest r) {
        orderRepository.save(new Order(...));
        auditRepository.save(new AuditRecord(...));     // тут іноді виняток
    }
}
```

<details><summary>Відповідь</summary>

Замовлення збережеться, запис аудиту ні: транзакції на `saveOne` немає. `importAll` викликає `this.saveOne()` повз проксі
(self-invocation), тож кожен `save` виконується у власній короткій транзакції репозиторію. Виправлення: винести `saveOne`
в інший бін або поставити `@Transactional` на `importAll` (якщо весь імпорт має бути атомарним).
</details>

## 2. Checked-виняток

```java
@Transactional
public void createWithFile(OrderRequest r) throws IOException {
    orderRepository.save(new Order(...));
    Files.writeString(path, "receipt");     // кидає IOException
}
```

<details><summary>Відповідь</summary>

Замовлення **збережеться**: типово відкат лише для `RuntimeException` і `Error`, а для checked-винятків проксі робить commit.
Виправлення: `@Transactional(rollbackFor = Exception.class)` або обгорнути в unchecked-виняток.
</details>

## 3. Проковтнутий виняток

```java
@Transactional
public void transfer(Long from, Long to, BigDecimal amount) {
    try {
        accountRepository.withdraw(from, amount);
        accountRepository.deposit(to, amount);          // кидає RuntimeException
    } catch (Exception e) {
        log.error("transfer failed", e);
    }
}
```

<details><summary>Відповідь</summary>

Гроші списано, але не зараховано, і це закомічено. Проксі вирішує про відкат за винятком, що **вийшов** із методу,
а тут він до проксі не дійшов. Виправлення: не перехоплювати, або прокинути далі після логування, або
`TransactionAspectSupport.currentTransactionStatus().setRollbackOnly()`.
</details>

## 4. Приватний метод

```java
@Service
public class OrderService {
    public void create(OrderRequest r) { doCreate(r); }

    @Transactional
    private void doCreate(OrderRequest r) { ... }
}
```

<details><summary>Відповідь</summary>

Дві причини одразу: метод `private` (CGLIB-підклас не може його перевизначити) і виклик зсередини класу.
Анотація мовчки ігнорується. Виправлення: `@Transactional` на публічний `create`.
</details>

## 5. Асинхронний шматок

```java
@Transactional
public void placeOrder(OrderRequest r) {
    Order order = orderRepository.save(new Order(...));
    CompletableFuture.runAsync(() -> stockRepository.decrease(order.getId()));
    throw new IllegalStateException("payment failed");
}
```

<details><summary>Відповідь</summary>

Замовлення відкотиться, а зменшення залишку — ні. Транзакція прив'язана до потоку через `ThreadLocal`; лямбда виконується
в іншому потоці, у власній транзакції, яка комітиться незалежно. До того ж вона може не побачити ще не закоміченого замовлення.
Виправлення: робити обидві операції в одному потоці й одній транзакції, або запускати асинхронну частину **після коміту**
(`@TransactionalEventListener(phase = AFTER_COMMIT)`), або через outbox/повідомлення.
</details>
