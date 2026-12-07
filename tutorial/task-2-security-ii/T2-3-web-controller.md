# T2-3. Сторінки для перевірки входу: `WebController`

[← до списку кроків](README.md) · попередній: [T2-2](T2-2-client-registration.md)

Файл: [WebController.java](../../src/main/java/com/harlamis/controller/WebController.java) (заготовка вже створена)

## Навіщо

Зараз у браузерному ланцюгу немає жодної сторінки: після логіну ви бачите 404. Щоб спостерігати, **хто** увійшов
і **які в нього права**, зробимо три прості адреси. HTML-шаблони не потрібні, вистачить тексту і JSON.

| Адреса | Доступ | Що показує |
|---|---|---|
| `/` | усі | текст «публічна сторінка» |
| `/me` | залогінені | ім'я, тип principal і список authorities |
| `/admin-page` | роль ADMIN | текст «лише для адмінів» |

Шляхи навмисно **не** починаються з `/api`, тому їх обробляє web-ланцюг (№2), а не API-ланцюг.

## Крок 1. Анотація класу

Над `public class WebController` поставте `@RestController`.
`@RequestMapping` на класі не потрібен: шляхи задамо на методах.

## Крок 2. Публічна сторінка

```java
@GetMapping("/")
public String home() {
    return "Public home page";
}
```

Шлях `/` уже відкрито в `SecurityConfig` правилом `.requestMatchers("/", "/public/**", "/error").permitAll()`.

## Крок 3. Сторінка «хто я»

```java
@GetMapping("/me")
public Map<String, Object> me(Authentication authentication) {
    return Map.of(
            "name", authentication.getName(),
            "principalType", authentication.getPrincipal().getClass().getSimpleName(),
            "authorities", authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .sorted()
                    .toList());
}
```

Що тут відбувається:

- Параметр `Authentication authentication` Spring MVC підставляє сам: це об'єкт із `SecurityContextHolder`.
- `getName()` — ім'я користувача.
- `getPrincipal().getClass().getSimpleName()` — **клас** об'єкта principal. Він буде різним для різних способів входу,
  і саме це ми хочемо побачити.
- `getAuthorities()` — права. Перетворюємо кожне на рядок, сортуємо і збираємо в список.
- `Map.of(...)` Jackson перетворить на JSON.

Тут ми свідомо беремо `Authentication`, а не `@AuthenticationPrincipal CurrentUser`: у web-ланцюгу principal
не є `CurrentUser` (його створює лише JWT-конвертер API-ланцюга).

## Крок 4. Сторінка для адміна

```java
@GetMapping("/admin-page")
@PreAuthorize("hasRole('ADMIN')")
public String adminPage() {
    return "Admin only";
}
```

## Імпорти

```java
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
```

`Authentication` потрібен саме з `org.springframework.security.core`.

## Перевірка

Відкрийте вікно браузера в режимі інкогніто, щоб не заважали старі cookie.

1. <http://localhost:8080/> → текст сторінки без логіну.
2. <http://localhost:8080/me> → редірект на `/login` → увійдіть як `web` / `web` → JSON:
   ```json
   {"name":"web","principalType":"User","authorities":["ROLE_USER"]}
   ```
3. <http://localhost:8080/admin-page> → 403: у користувача `web` немає ролі ADMIN.

Запам'ятайте `principalType: User` і список authorities: у [T2-4](T2-4-oauth2-login.md) порівняєте їх із входом через Keycloak.

## 📝 Для екзамену (Питання 4)

Тип principal залежить від способу входу:

| Спосіб входу | Клас principal |
|---|---|
| форма логіну (`formLogin`) | `User` (реалізація `UserDetails`) |
| Keycloak у браузері (`oauth2Login`) | `DefaultOidcUser` |
| JWT в API (`oauth2ResourceServer`) | у нас `CurrentUser`, бо так робить наш конвертер; стандартно був би `Jwt` |

Тому код, який пише `(User) authentication.getPrincipal()`, ламається, щойно додають другий спосіб входу.
Безпечніше спиратися на `Authentication` (ім'я, authorities) або зводити все до власного типу на кшталт `CurrentUser`.
