# Тема 3 — Unit testing: практика

Лекція: *Mockito, test slices, JaCoCo*. Екзаменаційні питання: **7**, **8**, **11**, **12**.

**Спершу теорія:** [topic-intro.md](topic-intro.md). Кроки нижче посилаються на її розділи.

## Як влаштовані кроки

Готових тестів тут немає. У кожному кроці є:

- **що нового** — анотації, методи й параметри, яких ви ще не бачили, з поясненням кожного;
- **один розібраний приклад** на нову техніку;
- **перелік тест-кейсів** словами (given / when / then). Код до них пишете ви;
- **самоперевірка** і тези для екзамену.

У тест-класах уже стоять мітки `// TODO [T3-…]`, їх видно у вікні **TODO** (`Alt+6`).

## Кроки

| ✔ | Крок | Що робимо | Нове |
|---|---|---|---|
| ☐ | [T3-1](T3-1-first-unit-tests.md) | Підготовка; тести `KeycloakRoles` і `CurrentUser` | JUnit 5, AssertJ, параметризовані тести |
| ☐ | [T3-2](T3-2-service-with-mocks.md) | `OrderService`: читання й доступ | `@Mock`, `@InjectMocks`, `when/thenReturn`, винятки |
| ☐ | [T3-3](T3-3-verify-and-captor.md) | `OrderService`: запис; `UserProfileService` | `verify`, `never`, `ArgumentCaptor`, `thenAnswer` |
| ☐ | [T3-4](T3-4-converter-test.md) | `KeycloakJwtAuthenticationConverter` | побудова `Jwt` у тесті |
| ☐ | [T3-5](T3-5-webmvc-slice.md) | Зріз вебшару з безпекою (колишній T1-11) | `@WebMvcTest`, `MockMvc`, `@MockitoBean` |
| ☐ | [T3-6](T3-6-datajpa-slice.md) | Зріз JPA для `OrderRepository` | `@DataJpaTest`, `TestEntityManager` |
| ☐ | [T3-7](T3-7-jacoco.md) | Покриття: звіт, поріг, що він показує і чого ні | JaCoCo |

## Як запускати

- Один тест або клас: зелений трикутник ліворуч від назви в IDEA (`Ctrl+Shift+F10`).
- Усі тести: `.\mvnw test`
- Один клас з термінала: `.\mvnw test "-Dtest=OrderServiceTest"`

Кроки T3-1…T3-5 не потребують ні PostgreSQL, ні Keycloak. T3-6 потребує запущений `practice-pg`.

## Коли закінчите

Напишіть «перевір тему 3». Я перегляну тести, приберу мітки виконаних кроків і позначу їх у таблиці.
