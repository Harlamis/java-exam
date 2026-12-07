# T4-3. Чому не працює

[← до списку кроків](README.md) · попередній: [T4-2](T4-2-annotation-bean-post-processor.md)

Код у проєкт писати не треба. Для кожного фрагмента сформулюйте: **що станеться**, **чому** (етап життєвого циклу
або хто читає анотацію) і **як виправити**. Потім розгорніть відповідь.

## 1. Залежність у конструкторі

```java
@Service
public class ReportService {
    @Autowired
    private OrderRepository orderRepository;

    private final long initialCount;

    public ReportService() {
        this.initialCount = orderRepository.count();
    }
}
```

<details><summary>Відповідь</summary>

`NullPointerException` на старті. Поля з `@Autowired` заповнюються **після** конструктора, тож у ньому
`orderRepository == null`. Виправлення: впровадження через конструктор (`public ReportService(OrderRepository r)`)
або перенести логіку в `@PostConstruct`.
</details>

## 2. Анотація, якої «не видно»

```java
@Target(ElementType.METHOD)
public @interface Audited { }

// в обробнику:
if (method.isAnnotationPresent(Audited.class)) { ... }   // завжди false
```

<details><summary>Відповідь</summary>

Немає `@Retention(RetentionPolicy.RUNTIME)`. Типове значення — `CLASS`: анотація є в `.class`-файлі, але JVM не
завантажує її для reflection. Помилки компіляції немає, обробник просто нічого не знаходить.
</details>

## 3. Валідація, яка не спрацьовує

```java
public record OrderRequest(@NotBlank String description, @NotNull BigDecimal amount) { }

@PostMapping
public OrderResponse create(@RequestBody OrderRequest request) {
    return orderService.createOrder(request);     // приходить description = ""
}
```

<details><summary>Відповідь</summary>

Перед `@RequestBody` немає `@Valid`. Анотації на полях — метадані; без `@Valid` Spring MVC не викликає валідатор.
Друга можлива причина тієї самої симптоматики: у проєкті немає `spring-boot-starter-validation`.
</details>

## 4. Prototype усередині singleton

```java
@Component
@Scope("prototype")
public class RequestCounter {
    private int count;
    public int next() { return ++count; }
}

@Service
@RequiredArgsConstructor
public class CounterService {
    private final RequestCounter counter;        // очікуємо новий лічильник на кожен виклик
    public int handle() { return counter.next(); }
}
```

<details><summary>Відповідь</summary>

`handle()` повертає 1, 2, 3…: лічильник один на всіх. `CounterService` — singleton, його залежності впроваджуються
**один раз** під час створення, тож prototype створено рівно один. Виправлення: `ObjectProvider<RequestCounter>` і
`provider.getObject()` у методі, або `@Scope(value = "prototype", proxyMode = ScopedProxyMode.TARGET_CLASS)`.
Окремо: стан у полі singleton-біна не потокобезпечний.
</details>
