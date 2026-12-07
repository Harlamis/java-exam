# T4-2. Власна анотація і `BeanPostProcessor`

[← до списку кроків](README.md) · попередній: [T4-1](T4-1-class-level-validation.md) · теорія: [§2 життєвий цикл](topic-intro.md#2-життєвий-цикл-біна), [§4 анотації](topic-intro.md#4-анотація--це-лише-метадані), [§6 reflection](topic-intro.md#6-reflection-api)

Файли (пакет `com.harlamis.lifecycle`):
- `InjectRandomInt.java` — нова анотація
- [InjectRandomIntBeanPostProcessor.java](../../src/main/java/com/harlamis/lifecycle/InjectRandomIntBeanPostProcessor.java) (заготовка)
- `LifecycleDemo.java` — новий демо-бін

## Ідея

Один маленький приклад, який показує відразу і питання 9, і життєвий цикл: анотація над полем нічого не робить,
доки ваш `BeanPostProcessor` не прочитає її через reflection і не запише значення в поле.
Демо-бін друкує значення поля на різних етапах, і в лозі видно порядок.

## Крок 1. Анотація `@InjectRandomInt`

Напишіть самі за зразком із [§4 теорії](topic-intro.md#4-анотація--це-лише-метадані): ставиться над полем, видна в рантаймі,
має два параметри `min` і `max` типу `int` зі значеннями за замовчуванням.

## Крок 2. `BeanPostProcessor`

Інтерфейс `org.springframework.beans.factory.config.BeanPostProcessor` має два методи з реалізацією за замовчуванням:

```java
Object postProcessBeforeInitialization(Object bean, String beanName)   // до @PostConstruct
Object postProcessAfterInitialization(Object bean, String beanName)    // після @PostConstruct; тут Spring створює проксі
```

| Що | Пояснення |
|---|---|
| викликається | для **кожного** біна в контексті, тому всередині треба фільтрувати |
| `bean` | уже створений об'єкт із заповненими залежностями |
| повернене значення | об'єкт, який піде далі. Зазвичай той самий `bean`; **повернути `null` не можна** |
| реєстрація | достатньо зробити клас біном (`@Component`); Spring сам розпізнає інтерфейс |

Вам потрібен перший метод: значення має бути в полі до `@PostConstruct`.

Що зробити всередині (API розібрано в [§6 теорії](topic-intro.md#6-reflection-api)):

1. Перебрати оголошені поля класу біна.
2. Для кожного дістати анотацію `InjectRandomInt`; якщо її немає — пропустити.
3. Згенерувати число в межах з анотації: `ThreadLocalRandom.current().nextInt(min, max + 1)` (верхня межа не включається).
4. Відкрити доступ до поля і записати значення.
5. Повернути `bean`.

Підказки:

- `field.set(bean, value)` кидає перевірюваний `IllegalAccessException`. Щоб не писати `try/catch`, є спринговий
  `ReflectionUtils.setField(field, bean, value)` (`org.springframework.util.ReflectionUtils`).
- Параметри анотації читаються як методи: `annotation.min()`.

## Крок 3. Демо-бін `LifecycleDemo`

`@Component` з полем `int`, позначеним вашою анотацією (наприклад, від 10 до 20), і трьома місцями з логом:

| Де | Що надрукувати |
|---|---|
| конструктор | `"1. constructor: {}"` зі значенням поля |
| метод з `@PostConstruct` | `"2. @PostConstruct: {}"` зі значенням поля |
| метод з `@PreDestroy` | `"3. @PreDestroy"` |

Логер: `@Slf4j` (Lombok) над класом дає поле `log`. Імпорти: `jakarta.annotation.PostConstruct`, `jakarta.annotation.PreDestroy`.
Методи можуть бути будь-якої видимості, без параметрів, `void`.

## Перевірка

Запустіть застосунок і знайдіть у лозі три рядки:

```
1. constructor: 0
2. @PostConstruct: 17        ← число у ваших межах
...
3. @PreDestroy               ← після зупинки кнопкою Stop
```

Перш ніж запускати, спробуйте передбачити, що буде в першому рядку і чому.

## Варіація (тренування переробки)

Перенесіть свою логіку з `postProcessBeforeInitialization` у `postProcessAfterInitialization`. Що тепер надрукує
`@PostConstruct`? Поясніть через таблицю етапів і поверніть назад.

## Самоперевірка

- Приберіть з анотації `@Retention(RUNTIME)`: у `@PostConstruct` буде `0`, і жодної помилки. Це та сама «мовчазна» поломка.
- Створіть `new LifecycleDemo()` вручну (наприклад, у `main` після `run`) і подивіться в лог: `@PostConstruct` не викликано,
  поле `0`. Об'єкт поза контейнером ніхто не обробляє.

## 📝 Для екзамену

- **П.9 на власному прикладі:** «Анотація `@InjectRandomInt` сама нічого не робить. Мій `BeanPostProcessor` для кожного біна
  перебирає поля через reflection, знаходить анотацію, читає її параметри й записує значення в поле. Так само Spring
  обробляє `@Autowired` і `@Value`».
- **Порядок:** конструктор → впровадження залежностей → `postProcessBeforeInitialization` → `@PostConstruct` →
  `postProcessAfterInitialization` (проксі) → робота → `@PreDestroy`.
- У конструкторі поля, які заповнює контейнер, ще порожні. Звідси рекомендація впроваджувати залежності через конструктор.
- `@PreDestroy` для `prototype`-бінів не викликається.
