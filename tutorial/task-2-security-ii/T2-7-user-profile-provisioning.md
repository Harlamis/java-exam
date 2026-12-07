# T2-7. Створення `UserProfile` при першому зверненні

[← до списку кроків](README.md) · попередній: [T2-6](T2-6-logout.md)

Файли:
- [UserProfileService.java](../../src/main/java/com/harlamis/service/UserProfileService.java) (заготовка вже створена)
- [OrderService.java](../../src/main/java/com/harlamis/service/OrderService.java)
- [OrderController.java](../../src/main/java/com/harlamis/controller/OrderController.java)

## Проблема

Користувачі створюються в Keycloak, а тариф лежить у нашій таблиці `user_profiles`. Зараз рядки в цій таблиці
ніхто не створює: `getMyTier` просто повертає `FREE`, якщо профілю немає. Отже, змінити комусь тариф неможливо,
бо нема чого змінювати.

Типове рішення — **just-in-time provisioning**: профіль створюється, коли користувач уперше приходить у застосунок.

## Крок 1. `UserProfileService`

Тариф — це не про замовлення, тому логіку виносимо з `OrderService` в окремий сервіс.

Анотації класу:

```java
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
```

Поле:

```java
private final UserProfileRepository userProfileRepository;
```

Метод «знайти або створити»:

```java
@Transactional
public UserProfile getOrCreate(CurrentUser user) {
    return userProfileRepository.findById(user.id())
            .orElseGet(() -> userProfileRepository.save(new UserProfile(user.id(), SubscriptionTier.FREE)));
}
```

- `@Transactional` без `readOnly` потрібен саме тут: метод може писати в БД, а на класі стоїть `readOnly = true`.
- `orElseGet(...)` приймає лямбду, яка виконається **лише якщо** профілю немає. З `orElse(...)` новий об'єкт
  створювався б і зберігався щоразу.
- `new UserProfile(user.id(), SubscriptionTier.FREE)` — це конструктор від `@AllArgsConstructor`.

Метод для контролера:

```java
@Transactional
public SubscriptionTier getMyTier(CurrentUser user) {
    return getOrCreate(user).getSubscriptionTier();
}
```

Тут теж `@Transactional` без `readOnly`. Причина — self-invocation: `getMyTier` викликає `getOrCreate`
напряму, в обхід проксі, тому анотація на `getOrCreate` при такому виклику **не діє**. Діє транзакція того
методу, який викликали ззовні. Детально це буде в Темі 5 (Питання 14 і 16).

Імпорти: `com.harlamis.model.SubscriptionTier`, `com.harlamis.model.UserProfile`,
`com.harlamis.repository.UserProfileRepository`, `com.harlamis.security.CurrentUser`,
`lombok.RequiredArgsConstructor`, `org.springframework.stereotype.Service`,
`org.springframework.transaction.annotation.Transactional`.

## Крок 2. Прибрати старе з `OrderService`

Видаліть із `OrderService` метод `getMyTier` і поле `userProfileRepository`, а також імпорти, що стали зайвими
(`Ctrl+Alt+O`).

## Крок 3. Оновити `OrderController`

Додайте друге поле:

```java
private final UserProfileService userProfileService;
```

і в методі `getMyTier` викликайте `userProfileService.getMyTier(currentUser)`.

## Перевірка

Це заодно наочна демонстрація Питання 5.

1. Отримайте токен `alice` і викличте `/api/v1/orders/my/tier` → `"FREE"`.
2. Подивіться в базу: рядок з'явився.
   ```powershell
   docker exec practice-pg psql -U postgres -d practice -c "select * from user_profiles"
   ```
3. Змініть тариф прямо в базі:
   ```powershell
   docker exec practice-pg psql -U postgres -d practice -c "update user_profiles set subscription_tier = 'PRO'"
   ```
4. Викличте `/api/v1/orders/my/tier` з **тим самим токеном** → `"PRO"`.

Тариф змінився миттєво, без нового токена. Якби він лежав у JWT, старий токен казав би `FREE` аж до закінчення `exp`.

## 📝 Для екзамену

**Питання 5. Keycloak чи база застосунку.** У базі застосунку, бо:

1. Keycloak відповідає за ідентичність (хто ти, як довів). Тариф — доменний стан нашого продукту.
2. Claim у JWT застаріває: зміну видно лише після оновлення токена. Щойно ви це перевірили.
3. З базою можна робити запити й звіти («скільки в нас PRO»), зв'язувати з платежами, змінювати у фонових завданнях.

Зв'язок між двома світами — `sub` з токена як первинний ключ профілю.

**Питання 33 (на потім).** У `getOrCreate` є гонка: два одночасні перші запити одного користувача обидва
не знайдуть профіль і обидва спробують вставити рядок. Один впаде на унікальності первинного ключа.
Дані це не зіпсує (ключ захищає), але один із запитів отримає 500. Як робити такі операції ідемпотентними —
Тема 11.

**Альтернативи.** Створювати профіль у момент входу (слухач події успішної автентифікації) або синхронізувати
користувачів з Keycloak подіями. JIT простіший і не вимагає зв'язку від Keycloak до застосунку.
