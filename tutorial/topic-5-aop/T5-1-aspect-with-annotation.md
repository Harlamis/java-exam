# T5-1. Власна анотація й аспект

[← до списку кроків](README.md) · теорія: [§2 терміни](topic-intro.md#2-терміни-питання-13), [§5 pointcut-вирази](topic-intro.md#5-pointcut-вирази)

Файли (пакет `com.harlamis.aop`):
- `LogExecutionTime.java` — нова анотація
- [ExecutionTimeAspect.java](../../src/main/java/com/harlamis/aop/ExecutionTimeAspect.java) (заготовка)
- `ReportDemo.java` — демо-бін
- [pom.xml](../../pom.xml)

## Ідея

Метод, позначений `@LogExecutionTime`, після виконання пише в лог свою назву й час роботи. Сам метод про це не знає.

## Крок 0. Залежність

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-aop</artifactId>
</dependency>
```

Стартер приносить `spring-aop` і `aspectjweaver` (анотації `@Aspect`, `@Around`) та вмикає автоконфігурацію проксі.
У вашому проєкті ці бібліотеки вже є транзитивно через `spring-boot-starter-data-jpa`, тому код скомпілюється й без
стартера; явна залежність потрібна, щоб AOP не зник, якщо зміниться JPA-стартер. Після зміни `pom.xml` — Reload Maven.

`@EnableAspectJAutoProxy` писати не треба: Spring Boot вмикає це сам.

## Крок 1. Анотація

Напишіть самі: ставиться над **методом**, видна в рантаймі, без параметрів. Це маркер.

## Крок 2. Аспект

Каркас і розбір:

```java
@Aspect
@Component
public class ExecutionTimeAspect {

    @Around("@annotation(com.harlamis.aop.LogExecutionTime)")
    public Object measure(ProceedingJoinPoint joinPoint) throws Throwable {
        // ваш код
    }
}
```

| Елемент | Значення |
|---|---|
| `@Aspect` | клас містить advice. Сама анотація біном клас **не робить** |
| `@Component` | тому потрібен окремо: аспект має бути біном |
| `@Around("…")` | advice виконується **замість** методу; у дужках pointcut |
| `@annotation(повна.назва.Анотації)` | обрати методи, позначені цією анотацією |
| `ProceedingJoinPoint` | «перехоплений виклик»: `proceed()` запускає справжній метод і повертає його результат |
| `Object` + `throws Throwable` | advice має повернути те, що повернув метод, і пропустити його винятки |

Імпорти: `org.aspectj.lang.annotation.Aspect`, `org.aspectj.lang.annotation.Around`, `org.aspectj.lang.ProceedingJoinPoint`.

Що написати всередині:

1. Запам'ятати час початку: `System.nanoTime()`.
2. Викликати справжній метод і зберегти результат.
3. Порахувати тривалість у мілісекундах і записати в лог разом із назвою методу:
   `joinPoint.getSignature().toShortString()` дає рядок на кшталт `ReportDemo.build()`.
4. Повернути результат.

Підказки:

- Час має логуватися **і тоді, коли метод кинув виняток**. Яка конструкція Java це гарантує?
- Формат повідомлення зробіть таким: `<назва> took <N> ms`. На нього спиратиметься тест.
- Логер: `@Slf4j` над класом.

## Крок 3. Демо-бін

`@Component` `ReportDemo` з двома публічними методами:

- `build()` — позначений `@LogExecutionTime`, повертає рядок `"report"`;
- `buildAll()` — **без** анотації, викликає `build()` і повертає результат зі знаком оклику. Знадобиться в T5-2.

## Крок 4. Тест

Аспект можна перевірити без контексту Spring: створити проксі вручну тим самим механізмом, яким це робить контейнер.

```java
@ExtendWith(OutputCaptureExtension.class)
class ExecutionTimeAspectTest {

    private ReportDemo proxy() {
        AspectJProxyFactory factory = new AspectJProxyFactory(new ReportDemo());   // target
        factory.addAspect(new ExecutionTimeAspect());                             // аспект
        return factory.getProxy();                                                // обгортка
    }

    @Test
    void annotatedMethod_logsExecutionTime(CapturedOutput output) {
        // ваш код
    }
}
```

| Елемент | Значення |
|---|---|
| `AspectJProxyFactory` | будує проксі для об'єкта з указаними аспектами. Імпорт: `org.springframework.aop.aspectj.annotation.AspectJProxyFactory` |
| `OutputCaptureExtension` | розширення Spring Boot Test, що перехоплює все надруковане в консоль під час тесту |
| `CapturedOutput output` | параметр тесту з перехопленим текстом; перевіряється як рядок: `assertThat(output).contains("…")` |

Імпорти: `org.springframework.boot.test.system.OutputCaptureExtension`, `org.springframework.boot.test.system.CapturedOutput`.

Тест один: виклик `build()` через проксі → результат `"report"` **і** в лозі є `ReportDemo.build() took`.
Обидві перевірки важливі: перша ловить забутий `return` в advice.

## Варіація (тренування переробки)

Замініть pointcut так, щоб аспект спрацьовував для **всіх публічних методів класів у пакеті `com.harlamis.aop`**,
без анотації. Синтаксис `execution(...)` — у [§5 теорії](topic-intro.md#5-pointcut-вирази). Перевірте: тепер логуються
і `build()`, і `buildAll()`. Поверніть `@annotation(...)`.

## Самоперевірка

- Приберіть `return` результату (поверніть `null`). Тест має впасти на перевірці `"report"`.
- Приберіть `@Retention(RUNTIME)` з анотації. Тест має впасти: рядка `took` немає.
- Запустіть застосунок: у лозі на старті не має бути помилок про аспекти.

## 📝 Для екзамену

- **П.13 на власному прикладі:** aspect — `ExecutionTimeAspect`; pointcut — `@annotation(LogExecutionTime)`;
  advice — `measure` з `@Around`; join point — виклик `ReportDemo.build()`; target — `ReportDemo`; proxy — те, що повертає фабрика (у застосунку — контейнер).
- `@Around` мусить повернути результат `proceed()` і не ковтати винятки.
- Власна анотація + `@annotation(...)` — найчитабельніший pointcut: у місці використання видно, що метод «особливий».
