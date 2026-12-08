# T6-4. Чому не працює

[← до списку кроків](README.md) · попередній: [T6-3](T6-3-virtual-threads.md)

Код у проєкт писати не треба. Для кожного фрагмента: **що станеться**, **чому**, **як виправити**.

## 1. Лист після реєстрації

```java
@Service
public class RegistrationService {
    public void register(UserDto dto) {
        userRepository.save(new User(dto));
        sendWelcomeEmail(dto.email());      // має бути асинхронно
    }

    @Async
    public void sendWelcomeEmail(String email) { mailClient.send(email); }   // 5 секунд
}
```

<details><summary>Відповідь</summary>

`register` триває 5 секунд: `sendWelcomeEmail` викликано як `this.…`, повз проксі, тому він виконується синхронно.
Виправлення: винести надсилання в окремий бін. Друга можлива причина тієї ж поведінки — немає `@EnableAsync`.
</details>

## 2. Зниклий виняток

```java
@Async
public void exportOrders(Long userId) {
    List<Order> orders = orderRepository.findAllByOwnerId(userId.toString());
    fileStorage.write(orders);      // кидає IOException, обгорнутий у RuntimeException
}
```

Користувач скаржиться, що файл не з'явився. У відповіді API — 202, помилок не видно.

<details><summary>Відповідь</summary>

Метод `void` виконується в іншому потоці, і виняток нема кому повернути: контролер давно відповів. Типово Spring лише
пише його в лог через `SimpleAsyncUncaughtExceptionHandler`. Виправлення: повертати `CompletableFuture`, зберігати статус
завдання (успіх/помилка) у БД, налаштувати `AsyncUncaughtExceptionHandler` і алерти.
</details>

## 3. Хто користувач?

```java
@Async
public void auditAction(String action) {
    String user = SecurityContextHolder.getContext().getAuthentication().getName();   // NullPointerException
    auditRepository.save(new AuditRecord(user, action));
}
```

<details><summary>Відповідь</summary>

`SecurityContext` зберігається в `ThreadLocal` потоку запиту; у потоці пулу він порожній, `getAuthentication()` повертає `null`.
Виправлення: передати користувача параметром (`auditAction(CurrentUser user, String action)`) — найпростіше й найявніше;
або обгорнути виконавець у `DelegatingSecurityContextAsyncTaskExecutor`.
</details>

## 4. Нічний звіт двічі

```java
@Scheduled(cron = "0 0 2 * * *")
public void nightlyReport() {
    reportService.buildAndEmail();
}
```

Після того як застосунок розгорнули у двох екземплярах, клієнти отримують два листи.

<details><summary>Відповідь</summary>

`@Scheduled` спрацьовує в кожному екземплярі незалежно: координації між ними немає. Виправлення: ShedLock
(`@SchedulerLock`) або Quartz із JDBC store у кластерному режимі; додатково зробити саму операцію ідемпотентною
(наприклад, унікальний запис «звіт за дату X надіслано»).
</details>

## 5. Усі завдання затримуються

```java
@Scheduled(fixedRate = 1000)
public void heartbeat() { log.info("alive"); }

@Scheduled(fixedRate = 60000)
public void syncCatalog() { catalogClient.downloadAll(); }     // іноді 40 секунд
```

`alive` іноді не з'являється в лозі по 40 секунд.

<details><summary>Відповідь</summary>

Типово всі `@Scheduled`-методи виконує **один потік**. Поки `syncCatalog` чекає, `heartbeat` не може запуститися.
Виправлення: `spring.task.scheduling.pool.size` більше одного; довгу роботу винести в `@Async` чи окремий виконавець;
timeout на HTTP-виклик.
</details>
