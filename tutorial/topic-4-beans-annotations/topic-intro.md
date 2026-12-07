# Тема 4 — Життєвий цикл бінів, анотації та reflection: теорія

Питання іспиту: **9** (анотації та reflection), **10** (власна валідація). Матеріал також потрібен для AOP (тема 5):
проксі створюються на одному з етапів життєвого циклу.

[← до кроків](README.md)

## 1. Що таке бін і контейнер

**Бін** — об'єкт, який створює і яким керує Spring (`ApplicationContext`), а не ви через `new`.
Контейнер читає описи бінів (**BeanDefinition**: клас, scope, залежності), створює об'єкти в правильному порядку
і зв'язує їх між собою (dependency injection).

Звідки беруться описи:

| Спосіб | Приклад |
|---|---|
| сканування класів зі стереотипами | `@Component`, `@Service`, `@Repository`, `@Controller`, `@Configuration` |
| фабричні методи | `@Bean` у класі `@Configuration` (ваш `SecurityFilterChain`) |
| автоконфігурація Spring Boot | `DataSource`, `ObjectMapper` — описані в бібліотеках, вмикаються умовами `@ConditionalOn…` |

`@Service`, `@Repository`, `@Controller` — це той самий `@Component` з уточненою назвою (мета-анотація, див. §5).

## 2. Життєвий цикл біна

Порядок для одного singleton-біна:

| № | Етап | Що відбувається | Ваш гачок |
|---|---|---|---|
| 0 | BeanDefinition зібрано | ще жодного об'єкта немає | `BeanFactoryPostProcessor` (міняє **описи**) |
| 1 | створення | виклик конструктора; залежності конструктора вже мають бути готові | конструктор |
| 2 | впровадження залежностей | заповнюються `@Autowired`-поля й сетери, `@Value` | — |
| 3 | Aware-інтерфейси | `BeanNameAware`, `ApplicationContextAware` | рідко потрібні |
| 4 | `postProcessBeforeInitialization` | усі `BeanPostProcessor` бачать бін | свій `BeanPostProcessor` |
| 5 | ініціалізація | `@PostConstruct` → `InitializingBean.afterPropertiesSet()` → `@Bean(initMethod=…)` | `@PostConstruct` |
| 6 | `postProcessAfterInitialization` | **тут створюються проксі** (AOP, `@Transactional`, `@Async`): метод може повернути інший об'єкт замість біна | свій `BeanPostProcessor` |
| 7 | бін готовий | лежить у контейнері, його отримують інші | — |
| 8 | знищення | під час закриття контексту: `@PreDestroy` → `DisposableBean.destroy()` → `destroyMethod` | `@PreDestroy` |

Наслідки, які питають:

- **У конструкторі `@Autowired`-поля ще `null`** (етап 1 раніше за 2). Логіку, якій потрібні залежності, пишуть
  у `@PostConstruct` або, краще, використовують **впровадження через конструктор**.
- **Впровадження через конструктор** — рекомендований спосіб: поля `final`, об'єкт не існує в недозібраному стані,
  у тесті досить `new Service(mock)`. Саме це робить ваш `@RequiredArgsConstructor`.
- **Проксі з'являється на етапі 6**, тобто в `@PostConstruct` (етап 5) ви ще працюєте з «голим» об'єктом:
  `@Transactional` на методі, викликаному з `@PostConstruct`, не діє.
- **`BeanPostProcessor` проти `BeanFactoryPostProcessor`:** перший працює з готовими **об'єктами** (кожним біном),
  другий — з **описами** до створення будь-яких об'єктів (наприклад, підставляє `${…}`).
- `@PreDestroy` викликається лише при коректному завершенні (закриття контексту), не при `kill -9`.

## 3. Scope

| Scope | Скільки екземплярів | Примітка |
|---|---|---|
| `singleton` (типовий) | один на контекст | створюється на старті; не зберігайте в полях стан запиту чи користувача |
| `prototype` | новий на кожне отримання | Spring **не викликає `@PreDestroy`** і далі біном не керує |
| `request`, `session` | один на HTTP-запит / сесію | лише у вебзастосунку |

Пастка: prototype, впроваджений у singleton, створюється **один раз** — у момент створення singleton.
Щоб діставати новий щоразу: `ObjectProvider<T>` (`provider.getObject()`) або `@Scope(proxyMode = TARGET_CLASS)`.

Дотичні анотації: `@Lazy` (створити при першому зверненні), `@Primary` і `@Qualifier` (вибір серед кількох бінів одного
типу), `@DependsOn`, `@Profile`, `@ConditionalOnProperty` / `@ConditionalOnMissingBean` (на них стоїть автоконфігурація).

## 4. Анотація — це лише метадані

Анотація **сама нічого не робить**. Це позначка в коді з параметрами. Поведінка з'являється лише тоді,
коли **хтось цю позначку прочитав** і щось зробив.

```java
@Target(ElementType.FIELD)             // де дозволено ставити
@Retention(RetentionPolicy.RUNTIME)    // до якого моменту анотація «доживає»
public @interface InjectRandomInt {
    int min() default 0;               // параметр зі значенням за замовчуванням
    int max() default 100;
}
```

| Елемент | Значення |
|---|---|
| `@interface` | оголошення анотації |
| «методи» `min()`, `max()` | параметри; використання: `@InjectRandomInt(min = 1, max = 6)`. Параметр з назвою `value` можна писати без імені |
| допустимі типи параметрів | примітиви, `String`, `Class`, enum, інша анотація, масиви цих типів |
| `@Target` | `TYPE` (клас), `FIELD`, `METHOD`, `PARAMETER`, `ANNOTATION_TYPE` (для мета-анотацій)… |
| `@Retention` | `SOURCE` — лише в коді, компілятор викидає (`@Override`, Lombok); `CLASS` — є в `.class`, але не видно в рантаймі (типове значення!); `RUNTIME` — видно через reflection |
| `@Inherited` | анотацію класу успадковують підкласи |
| `@Documented`, `@Repeatable` | потрапляє в Javadoc; можна ставити кілька разів |

**Найчастіша помилка:** забути `@Retention(RUNTIME)`. Тоді код компілюється, а reflection анотації «не бачить».

## 5. Хто і коли читає анотації (питання 9)

| Коли | Хто | Приклади |
|---|---|---|
| під час компіляції | **annotation processor** (плагін компілятора) генерує код | Lombok (`@Getter`), MapStruct |
| на старті застосунку | Spring сканує класи й через reflection читає анотації; `BeanPostProcessor` обробляє кожен бін | `@Component`, `@Autowired`, `@Value`, `@PostConstruct` |
| на старті, з підміною об'єкта | `BeanPostProcessor` повертає **проксі**, яке перехоплює виклики | `@Transactional`, `@Async`, `@Cacheable`, `@PreAuthorize` |
| під час виклику | бібліотека читає анотації об'єкта, з яким працює | Jackson (`@JsonProperty`), Hibernate Validator (`@NotNull`), Spring MVC (`@GetMapping`, `@Valid`) |

**Мета-анотація** — анотація над анотацією. `@Service` позначено `@Component`; `@RestController` = `@Controller` +
`@ResponseBody`. Spring шукає анотації з урахуванням мета-анотацій, тому можна збирати власні «складені» анотації.

## 6. Reflection API

Reflection — можливість програми в рантаймі досліджувати й змінювати власні класи: перелічити поля й методи,
прочитати анотації, викликати метод за назвою, записати в `private` поле.

```java
Class<?> type = bean.getClass();                          // вхідна точка
for (Field field : type.getDeclaredFields()) {            // усі поля цього класу, зокрема private
    InjectRandomInt a = field.getAnnotation(InjectRandomInt.class);   // null, якщо анотації немає
    if (a != null) {
        field.setAccessible(true);                        // дозволити доступ до private
        field.set(bean, 42);                              // записати значення в поле об'єкта bean
    }
}
```

| Виклик | Що робить |
|---|---|
| `getDeclaredFields()` / `getDeclaredMethods()` | члени **цього** класу з будь-яким модифікатором, без успадкованих |
| `getFields()` / `getMethods()` | лише `public`, але з успадкованими |
| `isAnnotationPresent(A.class)`, `getAnnotation(A.class)` | чи є анотація; сама анотація з параметрами |
| `setAccessible(true)` | зняти перевірку доступу |
| `field.get(obj)`, `field.set(obj, v)`, `method.invoke(obj, args)` | прочитати, записати, викликати |

Ціна reflection: повільніше за прямий виклик, помилки з'являються в рантаймі, а не при компіляції, ламає інкапсуляцію.
Тому фреймворки читають анотації **один раз на старті** й кешують результат.
`getAnnotation` бачить лише пряму анотацію; мета-анотації шукає спрингова `AnnotatedElementUtils.findMergedAnnotation`.

**Готова відповідь на питання 9:** анотація — метадані без поведінки. Щоб вона запрацювала, потрібен код-обробник:
при компіляції (annotation processor, Lombok) або в рантаймі через reflection. У Spring це роблять `BeanPostProcessor`-и
під час життєвого циклу біна: для `@Autowired` обробник знаходить анотовані поля й записує в них залежності;
для `@Transactional` — замість біна повертає проксі, яке до і після виклику методу відкриває й закриває транзакцію.
Умова: `@Retention(RUNTIME)`, і об'єкт має бути біном (створений через `new` ніхто не обробляє).

## 7. Bean Validation і власна валідація (питання 10)

**Jakarta Bean Validation** — специфікація; реалізація — **Hibernate Validator** (до Hibernate ORM стосунку не має).
Обмеження — це анотації (`@NotNull`, `@Size`, `@DecimalMin`), які читає `Validator`.

Хто запускає перевірку:

| Де | Як вмикається | Що буде при порушенні |
|---|---|---|
| тіло запиту в контролері | `@Valid` або `@Validated` перед `@RequestBody` | `MethodArgumentNotValidException` → 400 |
| параметри методу будь-якого біна | `@Validated` на класі (працює через проксі) | `ConstraintViolationException` |
| сутність JPA | автоматично перед `INSERT`/`UPDATE` | `ConstraintViolationException` |
| вручну | `validator.validate(obj)` | повертає `Set<ConstraintViolation<T>>` |

Без `@Valid` анотації на полях DTO **ніхто не читає**: це той самий принцип із §4.

### Правило на два поля

Анотація на полі бачить лише це поле. Правило «`minAmount` не більший за `maxAmount`» стосується об'єкта цілком,
тому потрібне **обмеження рівня класу**: анотація з `@Target(TYPE)` над DTO і валідатор, який отримує весь об'єкт.

Складається з двох частин:

1. **Анотація-обмеження.** Позначена `@Constraint(validatedBy = МійВалідатор.class)` і має три обов'язкові параметри:
   `message`, `groups`, `payload`.
2. **Валідатор** `implements ConstraintValidator<Анотація, ТипЩоПеревіряємо>` з методом
   `boolean isValid(T value, ConstraintValidatorContext context)`.

Правила доброго тону:

- **`null` вважати валідним**: за обов'язковість відповідає `@NotNull`. Інакше одна помилка дасть два повідомлення.
- Валідатор **без стану й без звернень до БД**, якщо можна; він може бути біном (Spring уміє впроваджувати в нього залежності).
- Помилка рівня класу не прив'язана до поля. Щоб клієнт бачив її біля конкретного поля:
  `context.disableDefaultConstraintViolation()` і
  `context.buildConstraintViolationWithTemplate(msg).addPropertyNode("maxAmount").addConstraintViolation()`.

Альтернативи: `@AssertTrue` на методі `isRangeValid()` усередині DTO (швидко, але правило не перевикористати);
перевірка в сервісі (для правил, яким потрібна БД або поточний користувач).

### Як переконатися, що працює

1. **Unit-тест валідатора через `Validator`** — без Spring:
   `Validation.buildDefaultValidatorFactory().getValidator().validate(dto)`; перевіряємо кількість і текст порушень.
   Кейси: правило порушено; виконано; межа (рівні значення); одне з полів `null`.
2. **Зріз `@WebMvcTest`**: запит із поганим тілом → 400, сервіс не викликано. Це перевіряє, що `@Valid` стоїть
   і помилка стає правильною відповіддю.

**Готова відповідь на питання 10:** обмеження рівня класу: власна анотація з `@Constraint` над DTO плюс
`ConstraintValidator`, який отримує весь об'єкт і порівнює два поля; `null` пропускаю, бо це справа `@NotNull`;
помилку прив'язую до поля через `addPropertyNode`. Перевіряю unit-тестом через `Validator` (порушено, виконано, межа,
`null`) і одним тестом вебшару, що контролер із `@Valid` повертає 400.
