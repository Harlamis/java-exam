# Тема 6 — `@Async`, Quartz, віртуальні потоки: практика

Питання іспиту: **17, 18, 19, 22, 23**. **Спершу теорія:** [topic-intro.md](topic-intro.md).

Тестів не пишемо: кожен крок перевіряється запуском застосунку й рядками в лозі.

| ✔ | Крок | Що робимо | Нове |
|---|---|---|---|
| ✅ | [T6-1](T6-1-async-with-pool.md) | `@Async` зі своїм пулом; переповнити пул | `@EnableAsync`, `ThreadPoolTaskExecutor` |
| ✅ | [T6-2](T6-2-quartz-overlap.md) | Завдання Quartz, довше за інтервал; заборонити накладання | `QuartzJobBean`, `JobDetail`, `Trigger`, `@DisallowConcurrentExecution` |
| ☐ | [T6-3](T6-3-virtual-threads.md) | Увімкнути віртуальні потоки й побачити різницю | `spring.threads.virtual.enabled` |
| ☐ | [T6-4](T6-4-why-it-does-not-work.md) | П'ять фрагментів «чому не працює» (без коду) | — |

Для запуску застосунку потрібні PostgreSQL і Keycloak.

Коли закінчите, напишіть «перевір тему 6».
