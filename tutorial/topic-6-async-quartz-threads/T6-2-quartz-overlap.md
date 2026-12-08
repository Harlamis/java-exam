# T6-2. Quartz: завдання, довше за інтервал

[← до списку кроків](README.md) · попередній: [T6-1](T6-1-async-with-pool.md) · теорія: [§3 Quartz](topic-intro.md#3-scheduled-чи-quartz-питання-18), [§4 довгі завдання](topic-intro.md#4-довгі-й-паралельні-завдання-питання-23)

Файли (пакет `com.harlamis.async`):
- `SlowJob.java` — нове завдання
- [QuartzConfig.java](../../src/main/java/com/harlamis/async/QuartzConfig.java) (заготовка)
- [pom.xml](../../pom.xml)

## Ідея

Питання 23 у мініатюрі: завдання запускається кожні 2 секунди, а виконується 5. Спершу дивимось, що робить Quartz
за замовчуванням, потім забороняємо накладання.

## Крок 0. Залежність

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-quartz</artifactId>
</dependency>
```

Стартер створює `Scheduler` і сам реєструє всі біни типів `JobDetail` і `Trigger`. Сховище типово в пам'яті
(`spring.quartz.job-store-type=memory`), таблиці в БД не потрібні.

## Крок 1. Завдання

Клас `SlowJob extends QuartzJobBean` з одним методом:

```java
@Override
protected void executeInternal(JobExecutionContext context) {
    // лог "job started", сон 5 секунд, лог "job finished"
}
```

| Елемент | Значення |
|---|---|
| `QuartzJobBean` | спрингова база для `Job`; дозволяє впроваджувати в завдання біни. Імпорт: `org.springframework.scheduling.quartz.QuartzJobBean` |
| `JobExecutionContext` | відомості про запуск: `getFireTime()`, `getJobDetail()`, `getMergedJobDataMap()` |

`@Component` над завданням **не потрібен**: екземпляр на кожен запуск створює Quartz.
`InterruptedException` від `Thread.sleep` тут доведеться перехопити (сигнатуру батьківського методу змінити не можна);
у `catch` викличте `Thread.currentThread().interrupt()`.

## Крок 2. Опис і тригер

У `QuartzConfig` (`@Configuration`) два біни:

```java
@Bean
public JobDetail slowJobDetail() {
    return JobBuilder.newJob(SlowJob.class)
            .withIdentity("slowJob")
            .storeDurably()
            .build();
}
```

| Виклик | Значення |
|---|---|
| `newJob(SlowJob.class)` | який клас виконувати |
| `withIdentity("slowJob")` | унікальна назва завдання |
| `storeDurably()` | зберігати опис, навіть якщо до нього ще не прив'язано тригер; для біна `JobDetail` обов'язково |

Тригер напишіть самі через `TriggerBuilder.newTrigger()`:

- `.forJob(slowJobDetail)` — до якого завдання (бін `JobDetail` прийде параметром методу);
- `.withIdentity("slowJobTrigger")`;
- `.withSchedule(SimpleScheduleBuilder.simpleSchedule().withIntervalInSeconds(2).repeatForever())`;
- `.build()`.

Усі класи — з пакета `org.quartz`.

## Перевірка 1: накладання

Запустіть застосунок і подивіться лог секунд десять. Зверніть увагу на назви потоків (`…Worker-1`, `…Worker-2`, …)
і на те, скільки разів надруковано `job started` до першого `job finished`.

Питання до себе: що станеться, якщо так працюватиме хвилину, знаючи, що в пулі Quartz типово 10 потоків?

## Перевірка 2: заборона накладання

Додайте над класом `SlowJob` анотацію `@DisallowConcurrentExecution` (`org.quartz`). Перезапустіть.
Тепер `started` і `finished` чергуються, а новий запуск починається відразу після завершення попереднього:
пропущені спрацювання наздоганяються згідно з типовою misfire-політикою простого тригера.

## Варіація

Замініть простий розклад на cron «кожні 2 секунди»: `CronScheduleBuilder.cronSchedule("0/2 * * * * ?")`
і додайте `.withMisfireHandlingInstructionDoNothing()`. Формат cron у Quartz: секунди, хвилини, години, день місяця, місяць,
день тижня; один із двох «днів» має бути `?`.

## Прибирання

Завдання, яке пише в лог щодві секунди, заважатиме далі. Коли закінчите, вимкніть його: закоментуйте `@Bean` у тригера
або додайте в `application.yaml` `spring.quartz.auto-startup: false`. Код лишіть у проєкті як приклад.

## 📝 Для екзамену

- **П.23 на власному прикладі:** «Я робив завдання з інтервалом 2 с і тривалістю 5 с. Без налаштувань Quartz запускав їх
  паралельно в різних потоках пулу. Після `@DisallowConcurrentExecution` виконувався один екземпляр, а пропущені запуски ставали misfire».
- `Job` — логіка, `JobDetail` — опис, `Trigger` — розклад; до одного `JobDetail` можна прив'язати кілька тригерів.
- Для кластера: JDBC store + `isClustered=true`; тоді ж стан переживає перезапуск.
