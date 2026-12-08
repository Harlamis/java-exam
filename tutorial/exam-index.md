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
| власна анотація-маркер + `@Around`-аспект | `aop/LogExecutionTime.java`, `aop/ExecutionTimeAspect.java` (після T5-1) | pointcut (`@annotation` ↔ `execution`), вид advice, що робити до/після `proceed()` |
| тест аспекту без контексту | `aop/ExecutionTimeAspectTest.java` (після T5-1) | target, аспект, перевірка логу |
| self-invocation і виправлення двома бінами | `aop/ReportDemo.java`, `aop/ReportFacade.java` (після T5-2) | — |
| `@Transactional`: readOnly на класі, запис на методах | `service/OrderService.java` | `rollbackFor`, `propagation` |
