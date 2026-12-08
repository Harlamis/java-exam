# Туторіали до практичних завдань

Як це влаштовано:

- Кожна тема має свою папку: `topic-intro.md` з теорією і окремий `.md` на кожен крок (TODO).
- У коді стоять лише короткі мітки `// TODO [T2-4] ...` з тим самим номером. Усі мітки видно в IDEA у вікні **TODO** (`Alt+6`).
- Посилання на файли проєкту в туторіалах клікабельні (у IDEA відкривайте `.md` у режимі Preview).
- Блоки **📝 Для екзамену** — це готові тези для усної відповіді.

## Завдання

| № | Тема | Папка | Стан |
|---|---|---|---|
| 1 | Security I: JWT, resource server, два ланцюги, `CurrentUser`, захист від IDOR | [task-1-security-i](task-1-security-i/) | код готовий; тести перенесено в тему 3 (T3-5) |
| 2 | Security II: вхід через Keycloak у браузері, combining providers, ролі, logout | [task-2-security-ii](task-2-security-ii/README.md) | готово; бонус T2-8 відкритий |
| 3 | Unit testing: JUnit 5, Mockito, test slices, JaCoCo | [topic-3-unit-testing](topic-3-unit-testing/README.md) · [теорія](topic-3-unit-testing/topic-intro.md) | T3-1…T3-3 готові; T3-5…T3-7 за пріоритетом із README теми |
| 4 | Життєвий цикл бінів, анотації, reflection, власна валідація | [topic-4-beans-annotations](topic-4-beans-annotations/README.md) · [теорія](topic-4-beans-annotations/topic-intro.md) | T4-1, T4-2 готові; T4-3 — прочитати |
| 5 | AOP, власні анотації, proxy, `@Transactional` | [topic-5-aop](topic-5-aop/README.md) · [теорія](topic-5-aop/topic-intro.md) | T5-1, T5-2 готові; T5-3 — прочитати |
| 6 | Потоки й пули, `@Async`, Quartz, віртуальні потоки | [topic-6-async-quartz-threads](topic-6-async-quartz-threads/README.md) · [теорія](topic-6-async-quartz-threads/topic-intro.md) | T6-1, T6-2 готові; T6-3 — 5 хв; T6-4 — прочитати |
| 7 | Multi-module Maven, Docker, спільна база | [topic-7-maven-docker](topic-7-maven-docker/README.md) · [теорія](topic-7-maven-docker/topic-intro.md) | T7-1, T7-2 готові; T7-3 (папка `multi/`) і T7-4 відкриті |
| 8 | Messaging: Kafka, гарантії доставки, масштабування споживачів | [topic-8-messaging](topic-8-messaging/README.md) · [теорія](topic-8-messaging/topic-intro.md) | **поточне** |

## Довідка

- **[Покажчик для іспиту](exam-index.md)**: техніка → файл у проєкті → що міняти.
- [Шпаргалка: шаблон курсу `backend-template-oidc`](cheatsheet-security-template.md): що в ньому було, що недороблено і як це виправляти.
- [Налаштування Keycloak з нуля](task-1-security-i/keycloak-setup.md): Docker, realm, ролі, користувачі, токен через `curl`.
