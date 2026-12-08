# T8-1. Надіслати й прочитати повідомлення

[← до списку кроків](README.md) · теорія: [§2 як влаштована Kafka](topic-intro.md#2-як-влаштована-kafka)

Файли:
- [pom.xml](../../pom.xml), [application.yaml](../../src/main/resources/application.yaml)
- [KafkaConfig.java](../../src/main/java/com/harlamis/messaging/KafkaConfig.java) (заготовка)
- [OrderEventListener.java](../../src/main/java/com/harlamis/messaging/OrderEventListener.java) (заготовка)
- [PublicController.java](../../src/main/java/com/harlamis/controller/PublicController.java)

## Крок 0. Залежність і налаштування

```xml
<dependency>
    <groupId>org.springframework.kafka</groupId>
    <artifactId>spring-kafka</artifactId>
</dependency>
```

Версію не вказуємо, її дає Spring Boot. У `application.yaml` під `spring:`:

```yaml
  kafka:
    bootstrap-servers: localhost:9092
    consumer:
      auto-offset-reset: earliest
```

| Властивість | Значення |
|---|---|
| `bootstrap-servers` | адреса брокера, з якої клієнт дізнається про решту кластера |
| `auto-offset-reset: earliest` | що робити **новій** групі, у якої ще немає збереженого offset: читати з початку. Типове значення `latest` — лише нові повідомлення |

Серіалізатори ключа і значення типово рядкові (`StringSerializer`), тому `KafkaTemplate<String, String>` працює
без додаткових налаштувань.

## Крок 1. Топік

У `KafkaConfig` (`@Configuration`) один бін типу `NewTopic`. Створюється через `TopicBuilder`:
`.name("orders")`, `.partitions(3)`, `.replicas(1)`, `.build()`.

| Елемент | Значення |
|---|---|
| `NewTopic` | Spring Boot під час старту сам створить топік у брокері, якщо його немає (робить це бін `KafkaAdmin`) |
| `partitions(3)` | три партиції; знадобляться в T8-3 |
| `replicas(1)` | брокер один, тож копія одна. У продакшені зазвичай 3 |

Імпорти: `org.apache.kafka.clients.admin.NewTopic`, `org.springframework.kafka.config.TopicBuilder`.

## Крок 2. Продюсер

У `PublicController` додайте поле `KafkaTemplate<String, String>` (через конструктор, як інші) і ендпоінт
`GET /api/v1/public/kafka` з двома `@RequestParam String`: `key` і `msg`. У тілі один виклик:

```java
kafkaTemplate.send("orders", key, msg);
```

| Аргумент | Значення |
|---|---|
| топік | куди |
| ключ | визначає партицію; `null` → партиції по черзі |
| значення | саме повідомлення |

`send` **не чекає** підтвердження від брокера: він повертає `CompletableFuture<SendResult<…>>`. Якщо результат
важливий, викликають `.get()` або `.whenComplete(…)`.

## Крок 3. Споживач

`OrderEventListener` — `@Component` з `@Slf4j` і одним методом:

```java
@KafkaListener(topics = "orders", groupId = "demo")
public void onMessage(ConsumerRecord<String, String> record) {
    // лог: key, value, partition, offset
}
```

| Елемент | Значення |
|---|---|
| `groupId` | consumer group. Брокер пам'ятає offset **для групи**, а не для застосунку |
| `ConsumerRecord` | повідомлення з метаданими: `key()`, `value()`, `partition()`, `offset()`, `headers()`. Якщо метадані не потрібні, параметром може бути просто `String` |

Імпорт: `org.apache.kafka.clients.consumer.ConsumerRecord`.

## Запуск

```powershell
curl.exe "http://localhost:8080/api/v1/public/kafka?key=a&msg=one"
curl.exe "http://localhost:8080/api/v1/public/kafka?key=b&msg=two"
curl.exe "http://localhost:8080/api/v1/public/kafka?key=a&msg=three"
```

## Що маєте побачити

- під час старту: `demo: partitions assigned: [orders-0, orders-1, orders-2]`;
- на кожен запит рядок слухача; у моєму прогоні ключ `a` потрапляв у партицію 1, ключ `b` — у партицію 2;
- обидва повідомлення з ключем `a` — в **одній** партиції, з offset, що зростає.

## Варіація: нова група читає з початку

Змініть `groupId` на `demo2` і перезапустіть застосунок, нічого не надсилаючи. Що з'явилося в лозі і чому?
Потім поверніть `demo`.

<details>
<summary>Відповідь</summary>

Слухач одразу отримав усі старі повідомлення. Kafka не видаляє прочитане: повідомлення лежать у журналі, а «що вже
прочитано» — це offset, збережений окремо для кожної групи. У нової групи offset немає, і `auto-offset-reset:
earliest` відправляє її на початок. Саме так новий сервіс може підключитися і прочитати всю історію подій; у RabbitMQ
це неможливо, бо підтверджене повідомлення зникає.

</details>

## 📝 Для екзамену

Мінімум для Kafka у Spring Boot: залежність `spring-kafka`, `bootstrap-servers`, `KafkaTemplate.send(топік, ключ,
значення)`, метод з `@KafkaListener(topics, groupId)`. Однаковий ключ → одна партиція → збережений порядок для цього
ключа (наприклад, ключ = id замовлення).
