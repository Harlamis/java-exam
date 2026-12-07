# T2-1. Confidential-клієнт `practice-web` у Keycloak

[← до списку кроків](README.md)

Код у цьому кроці не пишемо, усе робиться в адмін-консолі Keycloak: <http://localhost:8180> (realm **practice**).

## Навіщо ще один клієнт

«Клієнт» у Keycloak — це застосунок, який просить токени. У вас уже є `practice-cli`, але він не підходить:

| | `practice-cli` (є) | `practice-web` (створюємо) |
|---|---|---|
| Тип | public: секрету немає | **confidential**: має секрет |
| Як отримує токени | password grant: логін і пароль шле сам клієнт | **authorization code**: користувач логіниться на сторінці Keycloak |
| Хто бачить пароль користувача | клієнт | лише Keycloak |
| Для чого | ручні тести через `curl` | вхід у браузері |

Наш Spring-застосунок працює на сервері й може безпечно зберігати секрет, тому він confidential-клієнт.
Public-клієнти — це ті, де секрет сховати неможливо: SPA в браузері, мобільні застосунки.

## Кроки

1. **Clients → Create client.**
   - Client type: `OpenID Connect`
   - Client ID: `practice-web`
   - Next

2. **Capability config.**
   - Client authentication: **ON** (це й робить клієнт confidential)
   - Authentication flow: лишіть позначеним лише **Standard flow** (так Keycloak називає Authorization Code Flow)
   - **Direct access grants** зніміть: цьому клієнту password grant не потрібен
   - Next

3. **Login settings.**
   - Valid redirect URIs: `http://localhost:8080/login/oauth2/code/keycloak`
   - Valid post logout redirect URIs: `http://localhost:8080/`
   - решту полів лишіть порожніми
   - Save

4. **Скопіюйте секрет.** Вкладка **Credentials** → поле **Client Secret** → іконка копіювання.
   Він знадобиться в [T2-2](T2-2-client-registration.md).

## Звідки взялася адреса redirect URI

`/login/oauth2/code/{registrationId}` — стандартна адреса, на якій Spring Security чекає повернення користувача
з кодом. `keycloak` у кінці — це назва реєстрації, яку ви задасте в `application.yaml` на наступному кроці.
Якщо назвете реєстрацію інакше, зміниться й ця адреса.

## Перевірка

У списку Clients є `practice-web`, на вкладці Credentials видно секрет. Більше перевіряти поки нічого.

## 📝 Для екзамену (Питання 1)

**Чому redirect URI має збігатися точно.** Після логіну Keycloak відправляє браузер на redirect URI з кодом
авторизації. Якби Keycloak приймав будь-яку адресу, зловмисник підсунув би жертві посилання зі своїм redirect URI
і отримав би чужий код. Тому Keycloak відправляє код лише на заздалегідь зареєстровані адреси.

**Чому секрет не потрапляє в браузер.** Код авторизації обмінюється на токени окремим запитом від сервера
застосунку до Keycloak (back channel). Саме в цьому запиті застосунок доводить секретом, що він — це він.
Перехоплений у браузері код без секрету нічого не вартий.
