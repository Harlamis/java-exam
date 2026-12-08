# Тема 8 — Messaging (Kafka): практика

Питання іспиту: **25, 26, 27, 28**. **Спершу теорія:** [topic-intro.md](topic-intro.md).

Тестів не пишемо: кожен крок перевіряється запуском застосунку й рядками в лозі. Практика на Kafka, бо три питання з
чотирьох саме про неї; RabbitMQ — лише в теорії (порівняння).

| ✔ | Крок | Що робимо | Нове |
|---|---|---|---|
| ☐ | [T8-1](T8-1-produce-consume.md) | Надіслати повідомлення з ендпоінта і прочитати його слухачем | `KafkaTemplate`, `@KafkaListener`, `NewTopic`, ключ → партиція |
| ☐ | [T8-2](T8-2-retries-dlt-idempotency.md) | Повідомлення, що падає: повтори, DLT; дублікат: ідемпотентний обробник | `DefaultErrorHandler`, `DeadLetterPublishingRecoverer` |
| ☐ | [T8-3](T8-3-scaling-consumers.md) | Три споживачі на три партиції; що буде з четвертим | `concurrency`, consumer group |
| ☐ | [T8-4](T8-4-why-it-does-not-work.md) | П'ять фрагментів «чому не працює» (без коду) | — |

Kafka в Docker (контейнер `practice-kafka` вже створено й запущено; якщо його немає):

```powershell
docker run -d --name practice-kafka -p 9092:9092 apache/kafka:3.9.0
```

Для запуску застосунку потрібні також PostgreSQL і Keycloak, як завжди.

Коли закінчите, напишіть «перевір тему 8».
