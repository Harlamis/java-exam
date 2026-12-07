# T3-1. Підготовка і перші unit-тести

[← до списку кроків](README.md) · теорія: [§3 анатомія](topic-intro.md#3-анатомія-тесту), [§4 JUnit 5](topic-intro.md#4-junit-5-jupiter), [§5 AssertJ](topic-intro.md#5-assertj)

Файли:
- [OrderService.java](../../src/main/java/com/harlamis/service/OrderService.java)
- [JavaExamApplicationTests.java](../../src/test/java/com/harlamis/JavaExamApplicationTests.java)
- [KeycloakRolesTest.java](../../src/test/java/com/harlamis/security/KeycloakRolesTest.java) (заготовка)
- [CurrentUserTest.java](../../src/test/java/com/harlamis/security/CurrentUserTest.java) (заготовка)

## Частина A. Прибирання перед тестами

**1. Мертвий код в `OrderService`.** Після T2-7 тариф віддає `UserProfileService`, але в `OrderService` лишилися
метод `getMyTier` і поле `userProfileRepository`. Їх ніхто не викликає. Видаліть обидва (і зайві імпорти: `Ctrl+Alt+O`).
Для тестів це важливо: кожна залежність у конструкторі — це ще один мок, який доведеться створити.

**2. `JavaExamApplicationTests`.** `@SpringBootTest` піднімає весь застосунок, тому йому потрібні PostgreSQL **і** Keycloak
(OAuth2-клієнт звертається до `issuer-uri` під час старту). Такий тест не може бути частиною швидкого набору.
Поки що вимкніть його:

```java
@Disabled("потребує PostgreSQL і Keycloak; повернемо в темі Testcontainers")
```

Імпорт: `org.junit.jupiter.api.Disabled`. Рядок-причина обов'язковий за змістом: через пів року ніхто не згадає, чому тест вимкнено.

## Частина B. Де лежать тести і як їх називати

- Тест-клас лежить у **тому ж пакеті**, що й клас, але під `src/test/java`. Так тест бачить package-private члени.
- Назва: `<Клас>Test`. Maven (плагін Surefire) запускає класи з назвами `*Test`, `*Tests`, `Test*`.
- Швидко створити: курсор на назві класу → `Ctrl+Shift+T` → Create New Test.

## Частина C. `KeycloakRolesTest`

Це найпростіший вид тесту: статичний метод без залежностей. Нічого не мокаємо.

### Розібраний приклад

```java
class KeycloakRolesTest {

    @Test
    void fromRealmAccess_rolesInAnyCase_returnsUppercased() {
        // given
        Map<String, Object> realmAccess = Map.of("roles", List.of("user", "Admin"));

        // when
        Set<String> roles = KeycloakRoles.fromRealmAccess(realmAccess);

        // then
        assertThat(roles).containsExactlyInAnyOrder("USER", "ADMIN");
    }
}
```

- Клас і методи без `public`: JUnit 5 цього не вимагає.
- `Map.of("roles", ...)` повторює структуру claim `realm_access` з токена Keycloak.
- `containsExactlyInAnyOrder` — «рівно ці елементи, порядок неважливий». Для `Set` порядок не визначений, тому
  `containsExactly` тут давав би випадкові падіння.
- Імпорти: `org.junit.jupiter.api.Test`, `static org.assertj.core.api.Assertions.assertThat`.

### Тест-кейси, які напишіть самі

Спершу відкрийте [KeycloakRoles.java](../../src/main/java/com/harlamis/security/KeycloakRoles.java) і порахуйте
гілки: кожен `if` — це щонайменше один окремий тест.

| № | given | then |
|---|---|---|
| 1 | `realmAccess == null` | порожній набір |
| 2 | у мапі немає ключа `roles` | порожній набір |
| 3 | `roles` — не колекція (наприклад рядок `"admin"`) | порожній набір |
| 4 | у списку є не-рядок (число) | його пропущено, решта на місці |
| 5 | дві ролі, що відрізняються лише регістром (`"user"`, `"USER"`) | один елемент |

Підказки:

- Для кейса 4 `List.of("user", 42)` має тип `List<Object>` — годиться. `Map.of(...)` і `List.of(...)` **не приймають `null`**
  (кинуть `NullPointerException`); якщо захочете перевірити `null` усередині списку, беріть `Arrays.asList("user", null)`.
- Кейси 1–3 мають однаковий результат і різний вхід. Це кандидати на **параметризований** тест
  ([§4](topic-intro.md#4-junit-5-jupiter)): `@ParameterizedTest` + `@MethodSource`. Метод-джерело має бути `static`
  і повертати `Stream<Map<String, Object>>`. `Stream.of(...)` теж не любить одиночний `null`, тому `null`-випадок
  простіше лишити окремим тестом або додати анотацією `@NullSource`. Спочатку напишіть три звичайні тести;
  об'єднувати чи ні — вирішите самі.

## Частина D. `CurrentUserTest`

`CurrentUser` — це `record` з компактним конструктором (`roles = Set.copyOf(roles)`). Тут цікаві три речі:

| № | Що перевірити | Навіщо |
|---|---|---|
| 1 | `hasRole` повертає `true` для наявної ролі й `false` для відсутньої | базова поведінка |
| 2 | `isAdmin()` для користувача з `ADMIN` і без | саме цей метод вирішує доступ до чужих замовлень |
| 3 | якщо після створення `CurrentUser` змінити **вихідний** набір ролей, ролі користувача не змінюються | захисна копія: чужий код не може «дописати» собі `ADMIN` |
| 4 | `roles().add("ADMIN")` кидає `UnsupportedOperationException` | набір незмінний |

Підказки:

- Для кейса 3 вихідний набір має бути змінюваним: `new HashSet<>(Set.of("USER"))`. `Set.of(...)` сам незмінний,
  і тест нічого б не довів.
- Перевірка винятку ([§5](topic-intro.md#5-assertj)): `assertThatThrownBy(() -> ...).isInstanceOf(...)`. У лямбді — рівно та дія,
  яка має впасти.
- Перевіряти `equals`/`hashCode`/гетери `record` не треба: це код компілятора, а не ваш.

## Самоперевірка

- Запустіть обидва класи: усі тести зелені, час виконання — мілісекунди.
- **Зламайте код навмисно**: приберіть `.map(String::toUpperCase)` у `KeycloakRoles` або `Set.copyOf` у `CurrentUser`.
  Має впасти хоча б один тест. Якщо все зелене, тест цю поведінку не перевіряє. Поверніть код назад.
- Прочитайте назви тестів у вікні Run, не заглядаючи в код. Чи зрозуміло з них, що вміє клас?

## 📝 Для екзамену

- Тест без Spring і без моків — найдешевший і найнадійніший. Логіку варто писати так, щоб її можна було тестувати саме так
  (чисті функції, `record`, статичні помічники без стану).
- «Зламай код — тест має впасти» — це ручна версія **mutation testing** ([§11](topic-intro.md#11-покриття-і-jacoco-питання-11)).
