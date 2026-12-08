# Тема 5 — AOP і власні анотації: практика

Питання іспиту: **13–16**. **Спершу теорія:** [topic-intro.md](topic-intro.md).

| ✔ | Крок | Що робимо | Нове |
|---|---|---|---|
| ✅ | [T5-1](T5-1-aspect-with-annotation.md) | Власна анотація `@LogExecutionTime` + аспект (тест пропускаємо) | `@Aspect`, `@Around`, `ProceedingJoinPoint`, pointcut `@annotation` |
| ✅ | [T5-2](T5-2-self-invocation.md) | Відтворити self-invocation тестом і виправити | перевірка запуском (тести пропускаємо) |
| ☐ | [T5-3](T5-3-transactional-why-not.md) | П'ять фрагментів «чому `@Transactional` не працює» (без коду) | — |

Тести цієї теми не потребують ні PostgreSQL, ні Keycloak.

Коли закінчите, напишіть «перевір тему 5».
