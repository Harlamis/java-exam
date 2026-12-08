# Покажчик для іспиту: техніка → де це у проєкті

Відкривайте під час практичного: знайдіть техніку, відкрийте файл, переробіть під завдання.
Рядки додаються після кожної теми.

## Безпека (теми 1–2)

| Техніка | Файл | Що міняти під варіацію |
|---|---|---|
| два `SecurityFilterChain` (API з JWT + браузер із сесією) | `security/SecurityConfig.java` | `securityMatcher`, правила `requestMatchers(...)`, `hasRole` |
| JWT → власний principal і ролі | `security/KeycloakJwtAuthenticationConverter.java`, `security/KeycloakRoles.java` | назву claim, префікс ролі |
| поточний користувач у контролері | `controller/OrderController.java` (`@AuthenticationPrincipal CurrentUser`) | — |
| перевірка власника (IDOR) | `service/OrderService.java` → `findAccessibleOrder` | умову доступу; 404 чи 403 |
| авторизація на методі | `service/OrderService.java` → `@PreAuthorize` на `countOrders` | вираз SpEL |
| вхід через Keycloak у браузері, ролі, logout | `security/SecurityConfig.java` (web-ланцюг), `application.yaml` | registration/provider |
| JSON-відповіді 401/403 | `security/RestAuthEntryPoint.java`, `security/RestAccessDeniedHandler.java` | формат тіла |
| JIT-профіль користувача в БД | `service/UserProfileService.java` | поля профілю |
| єдиний формат помилок | `exception/GlobalExceptionHandler.java`, `exception/ApiError.java` | новий `@ExceptionHandler` |

## Тести (тема 3)

| Техніка | Файл | Що міняти під варіацію |
|---|---|---|
| чистий unit-тест, параметризований тест | `security/KeycloakRolesTest.java`, `security/CurrentUserTest.java` | джерело даних, перевірки |
| Mockito: `@Mock`, `@InjectMocks`, `when/thenReturn`, виняток | `service/OrderServiceTest.java` | stub і очікування |
| `ArgumentCaptor`, `thenAnswer`, `verify(never())` | `service/OrderServiceTest.java` → `createOrder…`, `deleteOrder…` | тип захопленого об'єкта |
| `@WebMvcTest` з безпекою | `controller/OrderControllerSecurityTest.java` (після T3-5) | контролери, моки, запит |
| `@DataJpaTest` | `repository/OrderRepositoryTest.java` (після T3-6) | метод репозиторію |
| JaCoCo | `pom.xml` (після T3-7) | поріг, виключення |

## Біни, анотації, валідація (тема 4)

| Техніка | Файл | Що міняти під варіацію |
|---|---|---|
| правило валідації на два поля | `validation/ValidAmountRange.java`, `validation/AmountRangeValidator.java`, `dto/OrderSearchRequest.java` | тип DTO, умову в `isValid`, поле в `addPropertyNode` |
| тест валідатора без Spring | `validation/AmountRangeValidatorTest.java` | DTO і очікувані порушення |
| власна анотація + reflection + `BeanPostProcessor` | `lifecycle/InjectRandomInt.java`, `lifecycle/InjectRandomIntBeanPostProcessor.java` | `@Target`, параметри, що робити зі знайденим полем |
| `@PostConstruct` / `@PreDestroy`, порядок життєвого циклу | `lifecycle/LifecycleDemo.java` | — |

## AOP (тема 5)

| Техніка | Файл | Що міняти під варіацію |
|---|---|---|
| власна анотація-маркер + `@Around`-аспект | `aop/LogExecutionTime.java`, `aop/ExecutionTimeAspect.java` | pointcut (`@annotation` ↔ `execution`), вид advice, що робити до/після `proceed()` |
| self-invocation і виправлення двома бінами | `aop/ReportDemo.java`, `aop/ReportDemoFacade.java`, `controller/PublicController.java` | — |
| `@Transactional`: readOnly на класі, запис на методах | `service/OrderService.java` | `rollbackFor`, `propagation` |

## Асинхронність і планувальники (тема 6)

| Техніка | Файл | Що міняти під варіацію |
|---|---|---|
| `@Async` зі своїм пулом | `config/AsyncConfig.java`, `service/SlowReportService.java` | розміри пулу, чергу, політику відмови, тип повернення (`CompletableFuture`) |
| ендпоінт, що запускає фонову роботу | `controller/PublicController.java` → `/report-async` | — |
| завдання Quartz: `Job` + `JobDetail` + `Trigger` | `quartz/SlowJob.java`, `config/QuartzConfig.java` (тригер закоментовано) | розклад (simple ↔ cron), misfire, `@DisallowConcurrentExecution` |
| віртуальні потоки | `application.yaml` → `spring.threads.virtual.enabled` (після T6-3) | — |

## Maven і Docker (тема 7)

| Техніка | Файл | Що міняти під варіацію |
|---|---|---|
| багатоетапний Dockerfile | `Dockerfile`, `.dockerignore` | базові образи, ім'я jar, порт, параметри JVM |
| застосунок + база в Compose, healthcheck | `docker-compose.yml` (після T7-2) | ще один сервіс (Kafka, Keycloak), порти, змінні середовища |
| властивість → змінна середовища | `docker-compose.yml` → `SPRING_DATASOURCE_URL` (після T7-2) | будь-яка властивість `application.yaml` |
| parent pom + бібліотека + сервіс | `multi/pom.xml`, `multi/common`, `multi/order-service` (після T7-3) | додати сервіс: папка, pom, рядок у `<modules>` |
| зібрати один модуль | `.\mvnw.cmd -f multi\pom.xml -pl order-service -am package` | ім'я модуля |

## Messaging, Kafka (тема 8)

| Техніка | Файл | Що міняти під варіацію |
|---|---|---|
| топік із партиціями | `messaging/KafkaConfig.java` → `NewTopic` (після T8-1) | назву, кількість партицій |
| продюсер | `controller/PublicController.java` → `/kafka` (після T8-1) | топік, ключ, тип значення (JSON: `JsonSerializer` у `spring.kafka.producer.value-serializer`) |
| споживач | `messaging/OrderEventListener.java` (після T8-1) | `topics`, `groupId`, тип параметра |
| повтори + DLT | `messaging/KafkaConfig.java` → `DefaultErrorHandler` (після T8-2) | `FixedBackOff` ↔ `ExponentialBackOff`, кількість спроб |
| ідемпотентний обробник | `messaging/OrderEventListener.java` → `processed` (після T8-2) | множина → таблиця з унікальним індексом |
| паралельні споживачі | `@KafkaListener(concurrency = "3")` (після T8-3) | кількість, партиції |
| брокер у Docker | `docker run -d --name practice-kafka -p 9092:9092 apache/kafka:3.9.0` | — |
