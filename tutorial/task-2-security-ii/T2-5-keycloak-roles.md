# T2-5. Ролі Keycloak для браузерного користувача

[← до списку кроків](README.md) · попередній: [T2-4](T2-4-oauth2-login.md)

Файли:
- [KeycloakRoles.java](../../src/main/java/com/harlamis/security/KeycloakRoles.java) (заготовка вже створена)
- [KeycloakJwtAuthenticationConverter.java](../../src/main/java/com/harlamis/security/KeycloakJwtAuthenticationConverter.java)
- [SecurityConfig.java](../../src/main/java/com/harlamis/security/SecurityConfig.java)

## Проблема

Після T2-4 користувач `admin` входить через Keycloak, але `/admin-page` відповідає 403. Причин дві:

1. **Конвертер із завдання 1 тут не працює.** `KeycloakJwt...Converter` підключено до `oauth2ResourceServer`,
   тобто лише до API-ланцюга. У `oauth2Login` свій механізм побудови користувача.
2. **У ID Token немає ролей.** `oauth2Login` будує користувача з ID Token, а Keycloak за замовчуванням кладе
   `realm_access.roles` лише в Access Token.

Розв'язуємо в три частини: Keycloak, спільний помічник для ролей, мапер у `SecurityConfig`.

## Частина A. Keycloak: додати ролі в ID Token

1. Адмін-консоль → realm **practice** → пункт **Client scopes** у **лівому меню** (на рівні realm).
   Це не вкладка Client scopes усередині клієнта `practice-web`.
2. Відкрийте scope **roles** → вкладка **Mappers** → мапер **realm roles**.
   Список посторінковий (по 10 рядків), а `roles` за алфавітом далеко: гортайте на другу сторінку
   або впишіть `roles` у пошук.
3. Увімкніть **Add to ID token** → Save.

Якщо scope `roles` немає навіть у лівому меню після пошуку, напишіть: тоді створимо мапер вручну
в `practice-web-dedicated`.

Тепер claim `realm_access` буде і в ID Token. Перевірити можна так: Clients → `practice-web` → вкладка
**Client scopes** → **Evaluate** → оберіть користувача → **Generated ID token**.

## Частина B. Спільний помічник `KeycloakRoles`

Логіка «дістати ролі з `realm_access`» вже є в JWT-конвертері. Тепер вона потрібна і для ID Token.
Щоб не копіювати її, винесемо в один клас.

У `KeycloakRoles` напишіть статичний метод:

```java
public static Set<String> fromRealmAccess(Map<String, Object> realmAccess) {
    if (realmAccess == null) {
        return Set.of();
    }
    Object rolesObj = realmAccess.get("roles");
    if (!(rolesObj instanceof Collection<?> roles)) {
        return Set.of();
    }
    return roles.stream()
            .filter(String.class::isInstance)
            .map(String.class::cast)
            .map(String::toUpperCase)
            .collect(Collectors.toSet());
}
```

Це та сама логіка, що у вашому `extractRealmRoles`, з двома відмінностями:

- на вхід приходить уже дістаний `Map`, а не `Jwt`, тому метод підходить і для Access Token, і для ID Token;
- повертає «чисті» назви ролей (`ADMIN`, `USER`) без префікса `ROLE_`. Префікс додає той, кому він потрібен.

Клас зробіть `final` з приватним конструктором: це набір статичних методів, екземпляри йому не потрібні.

```java
public final class KeycloakRoles {
    private KeycloakRoles() {
    }
    // метод fromRealmAccess
}
```

Імпорти: `java.util.Collection`, `java.util.Map`, `java.util.Set`, `java.util.stream.Collectors`.

### Перевести JWT-конвертер на помічника

У `convert(Jwt jwt)` тепер можна так:

```java
Set<String> roles = KeycloakRoles.fromRealmAccess(jwt.getClaimAsMap("realm_access"));

List<SimpleGrantedAuthority> authorities = roles.stream()
        .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
        .toList();

CurrentUser principal = new CurrentUser(jwt.getSubject(), currentUser, roles);
```

Стало простіше: `roles` одразу без префікса, тому `substring("ROLE_".length())` більше не потрібен.
Метод `extractRealmRoles` після цього видаліть. (Назву класу вже виправлено на `KeycloakJwtAuthenticationConverter`.)

Перевірте, що API працює як раніше: `curl` з токеном на `/api/v1/orders/my` → 200.

## Частина C. Мапер ролей для `oauth2Login`

`GrantedAuthoritiesMapper` — інтерфейс з одним методом: отримує authorities, які Spring зібрав сам,
і повертає ті, що мають бути насправді.

У `SecurityConfig` додайте приватний метод:

```java
private GrantedAuthoritiesMapper keycloakAuthoritiesMapper() {
    return authorities -> {
        Set<GrantedAuthority> mapped = new HashSet<>(authorities);
        for (GrantedAuthority authority : authorities) {
            if (authority instanceof OidcUserAuthority oidcAuthority) {
                Map<String, Object> realmAccess = oidcAuthority.getIdToken().getClaimAsMap("realm_access");
                KeycloakRoles.fromRealmAccess(realmAccess)
                        .forEach(role -> mapped.add(new SimpleGrantedAuthority("ROLE_" + role)));
            }
        }
        return mapped;
    };
}
```

Рядок за рядком:

- `new HashSet<>(authorities)`: починаємо з того, що вже є (`OIDC_USER`, `SCOPE_...`), щоб нічого не загубити.
- Серед authorities є одна особлива, `OidcUserAuthority`. Це та сама `OIDC_USER`, але всередині неї лежить ID Token.
- `instanceof OidcUserAuthority oidcAuthority`: перевірка типу й одразу змінна потрібного типу (pattern matching).
- З ID Token дістаємо `realm_access`, перетворюємо на ролі й додаємо з префіксом `ROLE_`.

Підключіть мапер у `webSecurityFilterChain`. Замініть `.oauth2Login(Customizer.withDefaults())` на:

```java
.oauth2Login(oauth2 -> oauth2
        .userInfoEndpoint(userInfo -> userInfo.userAuthoritiesMapper(keycloakAuthoritiesMapper())))
```

Імпорти:

```java
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
```

## Перевірка

Ролі обчислюються **під час входу**, тому потрібен новий вхід: нове вікно інкогніто.

1. Увійдіть через Keycloak як `admin` → <http://localhost:8080/me>. У списку authorities з'явилися `ROLE_ADMIN` і `ROLE_USER`.
2. <http://localhost:8080/admin-page> → `Admin only`.
3. Нове вікно інкогніто, вхід як `alice` → `/admin-page` → 403.

Якщо ролей немає: перевірте частину A (мапер у Keycloak) і що вхід справді новий.

## 📝 Для екзамену (Питання 4)

**Як ролі доходять від Keycloak до коду** — тепер ви знаєте обидва шляхи:

| | API-ланцюг | Web-ланцюг |
|---|---|---|
| Звідки ролі | Access Token, claim `realm_access` | ID Token, claim `realm_access` |
| Хто перетворює | `Converter<Jwt, AbstractAuthenticationToken>` | `GrantedAuthoritiesMapper` |
| Коли обчислюються | на кожен запит | один раз при вході, далі живуть у сесії |

**Що може піти не так:**

- ролей немає в ID Token (налаштування мапера в Keycloak);
- забутий префікс `ROLE_`, і `hasRole("ADMIN")` не спрацьовує;
- **застарілі права**: у web-ланцюгу роль, яку зняли в Keycloak, діє до кінця сесії; в API — до закінчення `exp` токена.
  Тому Access Token роблять короткоживучим.
