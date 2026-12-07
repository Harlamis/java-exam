# Практичне завдання №2 — Security II

Лекція: *combining providers, security context customization, login UI integration*.
Екзаменаційні питання: **1** (OAuth2/OIDC і вхід через Keycloak), **3** (кілька ланцюгів), **4** (поточний користувач), **5** (де зберігати дані користувача).

## Що змінюється порівняно із завданням 1

У завданні 1 токен ви отримували вручну через `curl` (password grant) і слали в API.
Тепер у **браузерному** ланцюгу користувач натискає «увійти», потрапляє на сторінку Keycloak і повертається вже залогіненим.
Це Authorization Code Flow з Питання 1, і ви простежите його крок за кроком у DevTools.

```
API-ланцюг (/api/**)      — без змін: Bearer JWT, stateless
Web-ланцюг (усе інше)     — було: formLogin
                            стане: formLogin + oauth2Login (Keycloak) + ролі з Keycloak + logout через Keycloak
```

## Кроки

Ідіть по порядку: кожен крок спирається на попередні.

| ✔ | Крок | Що робимо | Де |
|---|---|---|---|
| ✅ | [T2-1](T2-1-keycloak-web-client.md) | Confidential-клієнт `practice-web` у Keycloak | адмін-консоль Keycloak |
| ✅ | [T2-2](T2-2-client-registration.md) | Реєстрація клієнта в `application.yaml`, секрет через змінну середовища | `application.yaml` |
| ✅ | [T2-3](T2-3-web-controller.md) | Сторінки `/`, `/me`, `/admin-page` для перевірки входу | `WebController` 🆕 |
| ✅ | [T2-4](T2-4-oauth2-login.md) | `oauth2Login` поруч із `formLogin`; простежити flow у браузері | `SecurityConfig` |
| ✅ | [T2-5](T2-5-keycloak-roles.md) | Ролі Keycloak для браузерного користувача | Keycloak, `KeycloakRoles` 🆕, `SecurityConfig` |
| ✅ | [T2-6](T2-6-logout.md) | Вихід, який завершує і сесію Keycloak | Keycloak, `SecurityConfig` |
| ✅ | [T2-7](T2-7-user-profile-provisioning.md) | Створення `UserProfile` при першому зверненні | `UserProfileService` 🆕 |
| ☐ | [T2-8](T2-8-audience-validation.md) | Бонус: перевірка `aud` у токені | Keycloak, `application.yaml` |

## Перед початком

- Запущені контейнери `practice-pg` і `practice-kc` (`docker ps`).
- Застосунок стартує і проходить ручну перевірку із завдання 1.
- У Keycloak: `bob` має лише роль `user`, `admin` — ролі `user` і `admin`.

## Про що варто знати заздалегідь

**Keycloak тепер потрібен для старту застосунку.** Resource server звертався до `issuer-uri` ліниво.
OAuth2-клієнт (крок T2-2) робить це **під час старту**: якщо Keycloak не запущено, застосунок не підніметься.

**Наслідок для тестів.** З тієї ж причини тести, що піднімають контекст Spring, після T2-2 теж потребуватимуть
Keycloak або окремого тестового налаштування. Розберемо це в Темі 2 разом з відкладеним T1-11.

## Стан

Кроки T2-1…T2-7 виконано й перевірено. T2-8 (бонус, перевірка `aud`) лишився відкритим: мітка в `application.yaml` на місці, можна повернутися будь-коли.
