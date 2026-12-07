# T4-1. Правило валідації на два поля

[← до списку кроків](README.md) · теорія: [§7 власна валідація](topic-intro.md#7-bean-validation-і-власна-валідація-питання-10)

Файли (пакет `com.harlamis.validation` і DTO створіть самі, де немає заготовки):
- `dto/OrderSearchRequest.java` — новий
- `validation/ValidAmountRange.java` — нова анотація
- [AmountRangeValidator.java](../../src/main/java/com/harlamis/validation/AmountRangeValidator.java) (заготовка)
- [AmountRangeValidatorTest.java](../../src/test/java/com/harlamis/validation/AmountRangeValidatorTest.java) (заготовка)

## Завдання

DTO для пошуку замовлень за сумою: `OrderSearchRequest(BigDecimal minAmount, BigDecimal maxAmount)`.
Обидва поля обов'язкові. Правило: `minAmount` не більший за `maxAmount`.

## Крок 1. Анотація-обмеження

Тут вигадувати нічого, це шаблон, однаковий для будь-якого обмеження:

```java
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = AmountRangeValidator.class)
public @interface ValidAmountRange {
    String message() default "minAmount must not exceed maxAmount";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

| Елемент | Навіщо |
|---|---|
| `@Target(TYPE)` | анотацію ставимо над класом/record, бо правило стосується двох полів |
| `@Retention(RUNTIME)` | інакше валідатор її не побачить |
| `@Constraint(validatedBy = …)` | каже Hibernate Validator, який клас виконує перевірку |
| `message` | текст помилки за замовчуванням |
| `groups`, `payload` | вимагає специфікація; без них валідатор кине `ConstraintDefinitionException`. Значення завжди такі |

Імпорти: `jakarta.validation.Constraint`, `jakarta.validation.Payload`, `java.lang.annotation.*`.

## Крок 2. Валідатор (пишете самі)

Клас реалізує `ConstraintValidator<A, T>`:

- `A` — ваша анотація;
- `T` — тип, який перевіряється. Анотація стоїть над DTO, тож це сам DTO.

Метод один: `boolean isValid(T value, ConstraintValidatorContext context)`. Повертає `true`, якщо об'єкт валідний.

Підказки:

- Якщо сам об'єкт або будь-яке з двох полів `null` — поверніть `true`. За обов'язковість відповідає `@NotNull` на полях.
- `BigDecimal` порівнюють через `a.compareTo(b)`: результат від'ємний, нуль або додатний. Оператори `<`, `>` для нього не працюють.
- Рівні значення — це валідно чи ні? Вирішіть і зафіксуйте тестом.

## Крок 3. DTO

`record` з двома полями, на кожному `@NotNull`, над record — ваша `@ValidAmountRange`.

## Крок 4. Тест

`Validator` можна отримати без Spring:

```java
private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
```

`validator.validate(obj)` повертає `Set<ConstraintViolation<OrderSearchRequest>>`: порожній, якщо все гаразд.
У `ConstraintViolation` корисні `getMessage()` і `getPropertyPath()`.
Імпорти: `jakarta.validation.Validation`, `Validator`, `ConstraintViolation`.

Два тести:

| № | given | then |
|---|---|---|
| 1 | `min = 50`, `max = 10` | одне порушення з вашим повідомленням |
| 2 | `min = null`, `max = 10` | рівно одне порушення, і воно від `@NotNull`, а не від вашого правила |

Кейс 2 незвичний і тому обов'язковий: він перевіряє, що валідатор пропускає `null`.
Підказка: `assertThat(violations).extracting(ConstraintViolation::getMessage)...`.

## Варіація (тренування переробки)

Зробіть так, щоб помилка була прив'язана до поля `maxAmount`, а не до об'єкта. У `isValid` перед `return false`:

```java
context.disableDefaultConstraintViolation();
context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
        .addPropertyNode("maxAmount")
        .addConstraintViolation();
```

`disableDefault…` скасовує стандартне порушення рівня класу, ланцюжок нижче створює нове, прив'язане до поля.
Перевірте в тесті: `getPropertyPath().toString()` тепер `"maxAmount"`.

## Самоперевірка

- Приберіть з анотації `@Retention(RUNTIME)`. Тест 1 має впасти: порушень нуль.
- У валідаторі приберіть перевірку на `null`. Тест 2 має впасти (`NullPointerException` або два порушення).

## 📝 Для екзамену

- Обмеження на два поля = анотація рівня класу + `ConstraintValidator`, що отримує весь об'єкт.
- `null` валідний для всіх обмежень, крім `@NotNull`: одна причина — одне повідомлення.
- Щоб правило спрацювало в контролері, потрібен `@Valid` перед `@RequestBody`. Без нього анотації на DTO ніхто не читає.
- Правила, яким потрібна БД чи поточний користувач, перевіряють у сервісі, а не у валідаторі DTO.
