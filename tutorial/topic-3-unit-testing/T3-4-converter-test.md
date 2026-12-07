# T3-4. Тест `KeycloakJwtAuthenticationConverter`

[← до списку кроків](README.md) · попередній: [T3-3](T3-3-verify-and-captor.md)

Файли:
- [KeycloakJwtAuthenticationConverter.java](../../src/main/java/com/harlamis/security/KeycloakJwtAuthenticationConverter.java)
- [KeycloakJwtAuthenticationConverterTest.java](../../src/test/java/com/harlamis/security/KeycloakJwtAuthenticationConverterTest.java) (заготовка)

## Ідея

Конвертер — клас зі світу Spring Security, але сам він звичайний Java-об'єкт: `new KeycloakJwtAuthenticationConverter()`,
на вхід `Jwt`, на вихід `Authentication`. Ні Spring, ні Mockito не потрібні. Єдина складність — звідки взяти `Jwt`.

## Що нового: побудова `Jwt` без Keycloak

`Jwt` — це вже **розібраний і перевірений** токен: заголовки плюс claims. У справжньому застосунку його створює
`JwtDecoder` після перевірки підпису. У тесті будуємо вручну:

```java
Jwt jwt = Jwt.withTokenValue("token")       // сирий рядок токена; у тесті будь-який
        .header("alg", "none")              // потрібен хоча б один заголовок, інакше build() кине виняток
        .subject("alice-id")                // claim "sub"
        .claim("preferred_username", "alice")
        .claim("realm_access", Map.of("roles", List.of("user", "admin")))
        .build();
```

Підпису тут немає, і це нормально: перевірка підпису — справа `JwtDecoder`, а не конвертера.
Імпорт: `org.springframework.security.oauth2.jwt.Jwt`.

Щоб не повторювати це в кожному тесті, зробіть у тест-класі приватний метод-помічник. Подумайте над сигнатурою:
які частини токена відрізняються між тестами? (Підказка: один із кейсів нижче вимагає токен **без** `preferred_username`.)

## Що повертає конвертер

Метод `convert` оголошено з типом `AbstractAuthenticationToken`. Потрібне з нього:

| Виклик | Що там має бути |
|---|---|
| `getPrincipal()` | ваш `CurrentUser` (тип повернення `Object`, тому потрібне приведення або `isEqualTo(new CurrentUser(...))`) |
| `getAuthorities()` | колекція `GrantedAuthority` з назвами `ROLE_…` |
| `getName()` | ім'я користувача |
| `isAuthenticated()` | `true` |

`CurrentUser` — `record`, тож порівнювати можна цілим об'єктом: `assertThat(auth.getPrincipal()).isEqualTo(new CurrentUser(...))`.

Для authorities зручно дістати рядки:

```java
assertThat(auth.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)      // GrantedAuthority → String
        .containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
```

## Тест-кейси

| № | given: токен | then |
|---|---|---|
| 1 | `sub`, `preferred_username`, ролі `user` і `admin` | principal = `CurrentUser(sub, username, {USER, ADMIN})` |
| 2 | той самий | authorities = `ROLE_USER`, `ROLE_ADMIN` |
| 3 | немає `preferred_username` | `username` дорівнює `sub` |
| 4 | немає `realm_access` | ролей і authorities немає; користувач при цьому автентифікований |
| 5 | будь-який | з результату можна дістати вихідний токен |

Підказки:

- **Кейси 1 і 2** — дві різні властивості одного результату. Один тест чи два, вирішіть самі й поясніть чому
  (аргумент за два: при падінні одразу видно, що зламалося — principal чи authorities).
- **Кейс 2 фіксує домовленість про префікс:** у `CurrentUser.roles` — `ADMIN`, в authorities — `ROLE_ADMIN`.
  Саме на цьому у вас раніше був баг: `isAdmin()` завжди повертав `false`.
- **Кейс 5.** Результат — це `CurrentUserAuthenticationToken`, нащадок `JwtAuthenticationToken`; у нього є `getToken()`.
  AssertJ уміє перевірити тип і продовжити ланцюжок:
  `assertThat(auth).isInstanceOfSatisfying(JwtAuthenticationToken.class, token -> assertThat(token.getToken())...)`.
- Службові ролі Keycloak (`default-roles-practice`, `offline_access`) теж стануть `ROLE_…`. Це поточна поведінка;
  тест на неї писати не обов'язково, але знати треба.

## Самоперевірка

- У конвертері приберіть запасний варіант з `jwt.getSubject()` для імені. Кейс 3 має впасти.
- Приберіть `"ROLE_" +`. Має впасти кейс 2, а кейс 1 — лишитися зеленим. Якщо впали обидва, вони перевіряють одне й те саме.

## 📝 Для екзамену

- **П.4, «що може піти не так»:** кожен пункт тепер має тест — немає `preferred_username`, немає `realm_access`,
  плутанина з префіксом `ROLE_`.
- Клас, пов'язаний із фреймворком, не обов'язково тестувати з фреймворком. Якщо його можна створити через `new`
  і дати йому вхідні дані, це звичайний unit-тест.
