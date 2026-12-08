# T6-1. `@Async` зі своїм пулом

[← до списку кроків](README.md) · теорія: [§1 пули](topic-intro.md#1-потоки-запиту-і-чому-блокування-небезпечне-питання-22), [§2 @Async](topic-intro.md#2-async-питання-17)

Файли (пакет `com.harlamis.async`):
- [AsyncConfig.java](../../src/main/java/com/harlamis/async/AsyncConfig.java) (заготовка)
- `SlowReportService.java` — новий сервіс
- [PublicController.java](../../src/main/java/com/harlamis/controller/PublicController.java) — новий ендпоінт

## Ідея

Ендпоінт запускає «довгий звіт» (3 секунди) і відповідає одразу. Потім робимо пул тісним і дивимось, що стається
з п'ятим запитом. Це обидві половини питання 17: «як зробити» і «що піде не так».

## Крок 1. Конфігурація

```java
@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean
    public ThreadPoolTaskExecutor reportExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // налаштування — ваші
        return executor;
    }
}
```

| Елемент | Значення |
|---|---|
| `@EnableAsync` | вмикає обробку `@Async` (створення проксі). Без нього анотація мовчки ігнорується |
| `ThreadPoolTaskExecutor` | спрингова обгортка над `ThreadPoolExecutor`; як бін сама ініціалізується й коректно зупиняється |
| назва методу `reportExecutor` | стає назвою біна; на неї посилається `@Async("reportExecutor")` |

Сетери, які потрібні: `setCorePoolSize`, `setMaxPoolSize`, `setQueueCapacity`, `setThreadNamePrefix`.
Поставте для початку 2 / 4 / 10 і префікс `"report-"`: за префіксом ви впізнаєте потік у лозі.

Імпорти: `org.springframework.scheduling.annotation.EnableAsync`, `org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor`.

## Крок 2. Сервіс

`@Service` `SlowReportService` з методом `generate(int n)`:

- анотація `@Async("reportExecutor")` (`org.springframework.scheduling.annotation.Async`);
- лог `report {} started`, потім `Thread.sleep(3000)`, потім лог `report {} done`;
- повертає `void`.

`Thread.sleep` кидає перевірюваний `InterruptedException`; найпростіше додати `throws InterruptedException` до сигнатури.

## Крок 3. Ендпоінт

У `PublicController` додайте `GET /api/v1/public/async`: викликає `generate(n)` і повертає рядок із номером і назвою
поточного потоку (`Thread.currentThread().getName()`). Номер беріть з лічильника-поля `AtomicInteger`
(`incrementAndGet()`): контролер — singleton, звичайний `int` тут був би гонкою.

## Перевірка

```
curl http://localhost:8080/api/v1/public/async
```

- Відповідь приходить **миттєво**, а не за 3 секунди.
- У відповіді потік `http-nio-8080-exec-…`, у лозі біля `report 1 started` — потік `report-1`. Це два різні потоки.

## Варіація: переповнити пул

Поставте `core = 1`, `max = 1`, `queue = 1` і швидко виконайте п'ять запитів:

```
1..5 | ForEach-Object { curl.exe -s -o NUL -w "%{http_code}`n" http://localhost:8080/api/v1/public/async }
```

Перш ніж запускати, передбачте: скільки запитів пройде і що станеться з рештою? Потім знайдіть у лозі назву винятку.

Після цього додайте в конфігурацію політику відмови:

```java
executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
```

`CallerRunsPolicy` — «якщо пул не приймає, виконай у потоці, що викликав». Повторіть п'ять запитів: тепер усі 200,
але зверніть увагу на **час відповіді** і на назву потоку в лозі біля зайвих звітів. Чому це називають природним гальмуванням?

Поверніть розумні значення (2 / 4 / 10).

## Самоперевірка

- Приберіть `@EnableAsync`. Запит тепер відповідає за 3 секунди, у лозі потік `http-nio-…`. Жодної помилки. Поверніть.
- Поясніть порядок: чому при `core = 1, max = 4, queue = 100` другого потоку не з'явиться, доки в черзі менше ста завдань?

## 📝 Для екзамену

- **П.17:** `@EnableAsync` + окремий `ThreadPoolTaskExecutor` з **обмеженою** чергою + `@Async("назва")` на методі іншого біна.
- Порядок заповнення пулу: core → черга → max → відмова.
- Типова політика — `AbortPolicy` (`TaskRejectedException`, у вас це 500). `CallerRunsPolicy` сповільнює того, хто викликав, замість відмови.
- `@Async` — це проксі: self-invocation і `private` його вимикають.
