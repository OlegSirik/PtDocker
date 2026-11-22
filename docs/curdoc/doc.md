# Страховая платформа

## Архитектура, безопасность и доменная модель

### Техническая описание системы

Рабочая редакция v1.0 — 2026


---



---


# Содержание

1. Назначение и границы платформы
2. Архитектурный стиль
3. Общая архитектура системы
4. Модульная структура backend
5. Frontend и пользовательский интерфейс
6. Аутентификация
7. Авторизация
8. Tenant и разделение рабочих сред
9. Product Domain
10. Pricing, Calculator и Rules (обзор)
11. Quote и Policy lifecycle
12. Страховой контракт (каноническая модель)
13. Схема договора → продуктовая группа → продукт
14. Настройка продукта: каталог рычагов
15. Калькулятор, quote/save и тестирование
16. Unified Contract Data Model
17–27. Документы, номера, платежи, API, deployment, ADR, …

Канон **продуктовой** документации — главы **§9 и §13–15**. Runtime quote/save детально: `PoliTechAPI/docs/POLICY_QUOTE_SAVE.md`.

---


# 1. Назначение и границы платформы

Платформа предназначена для автоматизации страхового бизнеса: управления страховыми продуктами, расчёта стоимости, подготовки и выпуска страховых договоров, хранения документов, работы с платежами и поддержки дополнительных страховых процессов.
В текущем техническом контексте платформа строится как единое backend-приложение с модульным разделением ответственности. Это позволяет сохранять единый транзакционный контур и одновременно разделять домены на уровне Java-модулей.

## Что является центральным объектом

Центральным бизнес-объектом выступает страховой контракт/полис. Он связывает продукт, застрахованный объект, участников договора, покрытия, тарифные параметры, документы и финансовые данные.

## Граница ответственности

- Продукт определяет, что и на каких условиях страхуется.

- Calculator вычисляет стоимость на основе тарифных данных и формул.

- Rules применяет бизнес-правила и проверки.

- Policy фиксирует результат оформления как исторический snapshot.

- Files отвечает за документы и объектное хранилище.

- Payments содержит финансовый контур; точный provider lifecycle требует дальнейшей фиксации.


---


# 2. Архитектурный стиль

Текущая архитектура определяется как modular monolith: один backend runtime, внутри которого существуют отдельные Gradle-модули с собственными зонами ответственности.

```text
Client / Browser / Partner
          |
          v
      HTTP API
          |
          v
+-----------------------------------------------+
|                 Backend                       |
|                                               |
| api | auth | product | calculator | rules    |
| process | numbers | files | payments | db    |
+-----------------------+-----------------------+
                        |
                        v
                   PostgreSQL

```


## Почему модульный монолит

- Единая транзакционная модель для критических страховых операций.

- Меньше инфраструктурной сложности, чем у набора микросервисов.

- Явные границы доменов можно сохранить внутри кода.

- При необходимости отдельный модуль впоследствии может стать самостоятельным сервисом.

Микросервисная декомпозиция не должна считаться текущим фактом. Она может быть будущей эволюцией, но не является описанием сегодняшнего runtime.

---


# 3. Общая архитектура системы


```text
                    +----------------------+
                    |       Frontend        |
                    | Angular / TypeScript  |
                    +----------+-----------+
                               |
                               v
                    +----------------------+
                    |      pt-api           |
                    | REST / OpenAPI        |
                    +----------+-----------+
                               |
        +----------------------+----------------------+
        |          |            |          |           |
        v          v            v          v           v
     pt-auth   pt-product   pt-calculator pt-rules  pt-process
        |          |            |          |           |
        +----------+------------+----------+-----------+
                               |
             +-----------------+------------------+
             |                 |                  |
             v                 v                  v
         pt-numbers         pt-files          pt-payments
             |                 |                  |
             +-----------------+------------------+
                               |
                               v
                         pt-db / PostgreSQL

```

Frontend — Angular/TypeScript. Backend — Java 21 / Spring Boot 3.3.x. Хранилище данных — PostgreSQL. Для файлов используется MinIO, для PDF-операций — PDFBox. Для миграций в текущем backend-контексте используется Flyway.

## Технологический контур


Слой | Технология / компонент

|---|---|

|Frontend|Angular / TypeScript|

|Backend|Java 21, Spring Boot 3.3.2|

|API|Spring Web, Springdoc OpenAPI|

|Persistence|Spring Data JPA / PostgreSQL|

|Security|Spring Security, JWT-related components, Keycloak configuration|

|Migrations|Flyway|

|Files|MinIO, PDFBox|

|Rules|CEL|

|Build|Gradle 8.7|

|Runtime|Docker, Corretto 21 Alpine|


---


# 4. Модульная структура backend


Модуль | Ответственность

|---|---|

|pt-api|API и внешние HTTP-контракты|

|pt-auth|Аутентификация, авторизация, Account/Privilege/Scope|

|pt-db|Доступ к данным и persistence|

|pt-numbers|Генерация номеров|

|pt-process|Процессные операции и orchestration|

|pt-product|Страховые продукты и версии продуктов|

|pt-calculator|Тарифный расчёт|

|pt-files|Файлы, документы, object storage|

|pt-payments|Платёжный контур|

|pt-rules|Бизнес-правила и CEL|

|pt-launcher|Сборка/запуск приложения|

Это разделение является архитектурной границей модульного монолита. Оно не означает наличие отдельного deployable-сервиса на каждый модуль.

## Направление зависимостей

API вызывает прикладные модули; прикладные модули используют persistence и инфраструктурные компоненты через определённые границы. Главная цель — не допустить превращения модульного монолита в неструктурированный общий слой.

---


# 5. Frontend и пользовательский интерфейс

Frontend построен на Angular/TypeScript. В текущем контексте используются Angular Router, Angular Material, RxJS, Chart.js и интеграция с Keycloak. Для ввода договора параллельно существуют **policy-entry** (блочный shell) и legacy **Formly**-формы.

Маршрутизация содержит tenantId как часть URL-контекста. Это важно: tenant является не только внутренним параметром backend, но и частью пользовательского контекста frontend.

```text
/:tenantId/...
       |
       +-- authGuard
       |
       +-- TenantGuard
       |
       +-- tenant-scoped application UI
```

Таким образом, frontend должен передавать и поддерживать tenant context, а backend обязан независимо проверять принадлежность текущего principal к tenant scope. Нельзя считать URL единственным механизмом изоляции.

## 5.1. Экраны продуктового контура (as-is)

| Экран | Назначение | Подробнее |
|-------|------------|-----------|
| Contract schema (admin) | CRUD атрибутов схемы + LLM preview/apply | §13 / §13.5.1 |
| LOB / business-line edit | Продуктовая группа: value/list, covers, TEXT, коэффициенты | §13–14 |
| Product | Версия продукта: vars, пакеты, validators, CEL, Test | §13–15 |
| Calculator | Формулы и таблицы коэффициентов пакета | §15 |
| Policy-entry | Ввод котировки/полиса блоками UI | §14 |
| Formly forms | Legacy путь ввода по product.vars | §14 |

---


# 6. Аутентификация

Аутентификация в платформе определяет, каким образом запрос связывается с конкретным пользователем или техническим клиентом. При этом схема аутентификации является частью конфигурации рабочего пространства Tenant, но не обязана быть одинаковой для всех клиентов этого Tenant.

Такое разделение позволяет сохранить простую модель для обычного случая, когда весь Tenant работает по одной схеме, и одновременно поддержать интеграционные и локальные программы, которым требуется другой способ подключения.

> **Статус раздела.** Архитектурная модель (Tenant `authType` + Client override) соответствует коду. Конкретные схемы и степень их готовности описаны в §6.4 и §6.10 **по фактической реализации** (`pt-auth`), а не как целевой идеал. Целевые расширения (SAML, полноценный OIDC JWKS, OAuth Proxy) помечены отдельно.

## 6.1. Схема аутентификации Tenant

Каждый Tenant имеет основную схему аутентификации. Она используется по умолчанию для клиентов, для которых не задано специальное правило.

Например, Tenant может быть настроен на работу через JWT:

```text
Tenant Company
    authType = LOCAL_JWT
```

В этом случае обычные пользователи и клиенты Tenant используют JWT-аутентификацию.

Схема аутентификации является свойством Tenant, поскольку именно Tenant определяет рабочую среду, в которой находятся пользователи, продукты, договоры и другие данные. Вместе с Tenant определяется и способ, которым запрос получает идентичность для этой рабочей среды.

Однако Tenant-level настройка не является жёстким ограничением для каждого клиента.

## 6.2. Переопределение схемы для клиента

Для конкретного клиента может быть задан собственный тип аутентификации.

Таким образом, эффективная схема определяется следующим образом:

```text
Client authType задан?
        │
       Да ──────→ используется Client authType
        │
       Нет
        │
        ↓
используется Tenant authType
```

Например, основной Tenant может работать через JWT:

```text
Tenant Company
    authType = LOCAL_JWT
```

При этом внутри Tenant может существовать локальная программа, для которой неудобно реализовывать пользовательский JWT-контур. Для неё создаётся отдельный Client:

```text
Client local-program
    authType = APIKEY
```

В результате один Tenant может одновременно принимать:

```text
Web application
    → JWT

Mobile application
    → JWT

Local integration program
    → API key in HTTP header
```

При этом все три клиента работают с одним Tenant и используют одну область данных.

Это позволяет не создавать отдельный Tenant только ради технической особенности конкретной интеграции.

## 6.3. Client как источник технической идентичности

Client представляет конкретное приложение, программу или интеграционный канал, через который выполняются запросы.

Для клиента могут быть определены:

* идентификатор клиента;
* тип аутентификации;
* параметры аутентификации;
* разрешённые API;
* ограничения доступа;
* rate limit;
* другие параметры интеграции.

Важно различать **клиента** и **пользователя**.

Пользователь является субъектом работы в системе. Клиент определяет приложение или технический канал, через который этот субъект либо интеграционная программа обращается к платформе.

Для некоторых схем клиент может быть техническим субъектом сам по себе. Например, локальная программа может обращаться к API с API key без интерактивного пользователя.

Поэтому результатом аутентификации должен быть не просто факт успешной проверки credentials, а определённая identity, которую последующие механизмы авторизации смогут связать с Account, Client и Tenant.

## 6.4. Поддерживаемые схемы

В коде enum `ru.pt.auth.model.AuthType` содержит:

```text
LOCAL_JWT
JWT
HEADERS
APIKEY
KEYCLOAK
NONE
```

Для каждой схемы ниже указано, **что реализовано сейчас** и **что остаётся целевым**.

### LOCAL_JWT — основная рабочая схема

JWT выпускается платформой (`JwtTokenUtil`) и проверяется backend через `LocalJwtAuthenticationStrategy`:

* извлекается Bearer-токен из `Authorization`;
* вызывается `jwtTokenUtil.validateToken(jwt)`;
* из claims читаются `username` (login) и `client_id`;
* опционально учитывается заголовок `X-Account-Id`.

Фронтенд (`PoliTechFront`) в текущем виде работает именно через REST login + Bearer JWT (`AuthService`), а не через Angular Keycloak adapter (код Keycloak во фронте отключён / закомментирован).

Эндпоинты выдачи токена: `POST /api/v1/{tenantCode}/auth/login`, `/token`, `/refresh-token`.

```text
Client
   │
   │ Authorization: Bearer <JWT>
   ▼
AccountResolutionFilter
   │
   └── LocalJwtAuthenticationStrategy
         ├── validateToken
         ├── set login + client_id in RequestContext
         └── AccountResolverService → Account / Acting Account
```

### JWT — внешний / tenant-configured JWT

Отдельный тип `AuthType.JWT` (`JwtAuthenticationStrategy`). Предназначен для JWT, выпущенных вне локального контура платформы.

As-is:

* есть заготовка per-tenant `auth_config` (`issuer`, `jwks_uri`);
* при наличии `issuer` проверяется совпадение claim `iss`;
* **проверка подписи через JWKS пока не подключена** — используется тот же `JwtTokenUtil.validateToken` (legacy);
* в комментарии кода прямо указано, что JWKS integration — следующий шаг.

### KEYCLOAK

В коде это **не** отдельный OAuth Proxy перед приложением, а стратегия `KeycloakIdentityStrategy` внутри filter chain.

As-is:

* ожидается Bearer JWT;
* проверяются expiration, опционально `iss` и `aud`/`azp` из tenant `auth_config`;
* **полноценная проверка подписи JWKS / Keycloak realm keys не реализована**.

Целевая модель с OAuth Proxy (проверка до backend) остаётся допустимым deployment-вариантом, но **текущий код backend сам разбирает JWT** и не предполагает обязательный proxy.

### HEADERS

Стратегия `HeaderAuthenticationStrategy` ожидает заголовки:

```text
X-Client-Id
X-User-Id
X-Account-Id   (опционально)
```

As-is: при отсутствии `X-Client-Id` / `X-User-Id` выбрасывается ошибка, но **значения headers не записываются в `RequestContext`** — стратегия фактически незавершена. Использовать в production нельзя без доработки и без гарантии, что backend недоступен напрямую извне.

### APIKEY

`ApiKeyIdentityStrategy` — машинная аутентификация по API key в HTTP header (типично `X-API-Key`). Подходит для локальных интеграционных программ при Tenant с `LOCAL_JWT` и Client override на `APIKEY`.

### NONE

`NoAuthenticationStrategy` / ветка в `AccountResolutionFilter`: при `authType == NONE` filter пропускает resolve identity. Режим не отменяет другие ограничения платформы; применять только для явно публичных контуров.

## 6.5. Эффективная схема аутентификации

Для каждого запроса система определяет effective auth type.

Правило в коде (`AccountResolutionFilter`):

```text
effectiveAuthType =
    если есть заголовок X-Client-ID и у Client задан authType
        → Client.authType
    иначе
        → Tenant.authType
```

То есть Client имеет приоритет над Tenant. Client подбирается по `X-Client-ID` в контексте уже разрешённого Tenant.

| Tenant  | Client        | Client authType | Effective authType |
| ------- | ------------- | --------------- | ------------------ |
| Company | web           | —               | LOCAL_JWT          |
| Company | mobile        | —               | LOCAL_JWT          |
| Company | local-program | APIKEY          | APIKEY             |
| Company | keycloak-app  | KEYCLOAK        | KEYCLOAK           |

Это позволяет одной рабочей среде поддерживать несколько способов подключения без дублирования Tenant.

## 6.6. Аутентификация и авторизация

Аутентификация отвечает на вопрос:

> Кто обращается к платформе?

Авторизация отвечает на вопрос:

> Что этому субъекту разрешено делать?

Tenant и Client участвуют в определении контекста запроса, но не заменяют модель Account и прав (роли / Resource+Action / ProductRole).

После успешной аутентификации платформа должна получить контекст, на основании которого выполняются последующие проверки:

```text
Authentication
      ↓
Identity
      ↓
Tenant Context
      ↓
Account / Client
      ↓
Role + Resource/Action (+ ProductRole)
      ↓
Data Scope (Account hierarchy)
      ↓
Business operation
```

Поэтому успешный API key или валидный JWT сами по себе ещё не означают разрешение на выполнение любой операции.

## 6.7. Tenant, Client и Account

Три понятия имеют разные роли.

**Tenant** определяет рабочее пространство и используемую по умолчанию схему аутентификации.

**Client** определяет приложение или технический канал, через который выполняется обращение. Client может переопределить схему Tenant.

**Account** определяет пользователя (логин привязан к Account) и его роль / область данных внутри Tenant.

Например:

```text
Tenant: Company
    authType = LOCAL_JWT

Account: ivanov
    nodeType / role = ACCOUNT | PRODUCT_ADMIN | ...

Client: web
    authType = inherited

Client: local-program
    authType = APIKEY
```

Для запроса из web-приложения эффективной схемой будет `LOCAL_JWT`.

Для запроса от `local-program` эффективной схемой будет `APIKEY`.

После аутентификации оба запроса могут попасть в один и тот же Tenant, но дальше их доступ определяется соответствующей identity, Account, Client и набором разрешений.

## 6.8. Конфигурация аутентификации

Конфигурация Tenant должна задавать схему по умолчанию и необходимые параметры этой схемы.

Например:

```text
Tenant
├── authType
├── authentication parameters
└── clients
    ├── Client A
    │   └── authType = inherit
    ├── Client B
    │   └── authType = APIKEY
    └── Client C
        └── authType = KEYCLOAK
```

При этом параметры, которые имеют смысл только для конкретного authentication type, не должны смешиваться между собой.

Например, для JWT могут потребоваться параметры issuer, audience и ключи проверки, для API key — способ передачи и идентификации ключа, а для Keycloak — параметры доверенного OAuth Proxy и соответствующего authentication layer.

Tenant Admin может управлять доступной ему конфигурацией Tenant и Client в пределах возможностей, разрешённых платформой.

Platform Admin определяет, какие схемы вообще доступны платформе, какие ограничения действуют и какие механизмы безопасности обязательны.

## 6.9. Архитектурный принцип

Основной принцип модели можно сформулировать следующим образом:

> **Tenant задаёт authentication policy по умолчанию, Client может переопределить её для конкретного канала доступа.**

Это позволяет одновременно сохранить единый security-контекст Tenant и избежать требования использовать один и тот же authentication mechanism для всех приложений.

В результате модель поддерживает как простой вариант:

```text
Tenant
    └── все Clients используют LOCAL_JWT
```

так и смешанный вариант:

```text
Tenant
    ├── Web Client          → LOCAL_JWT
    ├── Mobile Client       → LOCAL_JWT
    ├── Keycloak Client     → KEYCLOAK
    └── Local Program       → APIKEY
```

## 6.10. Текущее состояние реализации (as-is)

### Filter chain (`SecurityConfig`)

Порядок фильтров в `pt-auth`:

```text
TenantResolutionFilter
    ↓
AccountResolutionFilter      ← выбор strategy по effective AuthType, resolve identity + accounts
    ↓
IdentityResolutionFilter
    ↓
TenantImpersonationFilter    ← SYS_ADMIN: X-Imp-Tenant
    ↓
ContextCleanupFilter
```

`TenantResolutionFilter` определяет Tenant (код из path `/api/v1/{tenantCode}/...` и связанных правил).

`AccountResolutionFilter` — центральная точка AuthN: выбирает `IdentitySourceStrategy`, вызывает `resolveIdentity`, затем `AccountResolverService.resolveAccounts()`.

`TenantImpersonationFilter` позволяет `SYS_ADMIN` временно работать в контексте другого Tenant через заголовок `X-Imp-Tenant`.

### Login / token API

* `POST /api/v1/{tenantCode}/auth/login` — парольная аутентификация через password authenticator, привязанный к authType.
* `POST /api/v1/{tenantCode}/auth/token` — **выдаёт JWT по `clientId` + `userLogin` без проверки пароля** (служебный / упрощённый контур; в production должен быть ограничен или убран).
* `POST /api/v1/{tenantCode}/auth/refresh-token`, `/set-password` — вспомогательные операции.

### Frontend

* Основной путь: REST JWT (`AuthService` + interceptor с `Authorization: Bearer`).
* `TenantGuard` **фактически отключён** (`return true` до проверок) — сопоставление `tenantId` в URL с tenant логина не enforced.
* Angular Keycloak adapter в UI не является активным путём входа.

### Что соответствует архитектуре

* Tenant `auth_type` + Client `auth_type` override через `X-Client-ID`.
* Strategy pattern по `AuthType`.
* Разделение Tenant → identity → Account resolution.
* Request-scoped контекст (`RequestContext`) вместо разбора JWT в бизнес-слое.

### Что не доведено

* JWKS / cryptographic verify для `JWT` и `KEYCLOAK`.
* Завершение `HEADERS` (запись identity в контекст).
* Единый DTO enum auth types на всех слоях (backend `AuthType`, API refs `TenantAuthType` / client DTO — наборы расходятся; в client DTO могут отсутствовать `JWT` / `KEYCLOAK`).
* Жёсткая изоляция `/auth/token` от публичного доступа.
* Фронтовый `TenantGuard`.

---


# 7. Авторизация

# 7. Authorization

Аутентификация отвечает на вопрос, кто обращается к платформе. Авторизация отвечает на другой вопрос: что именно этому субъекту разрешено делать и с какими данными он может работать.

В платформе эти две задачи разделены. После того как запрос получил идентичность и был связан с Tenant, Client и Account, начинается собственно авторизация.

> **Статус раздела.** Иерархия Account + `actingAccountId` + `AuthZMatrix` (Resource/Action) — реализованный фундамент. Модель «Privilege entity / ABAC / explicit deny» в коде **отсутствует**: права задаются статически в `AuthZMatrix` и (частично) ProductRole. Детали as-is — §7.20; рекомендации по рефакторингу — §7.22.

Модель авторизации построена вокруг нескольких независимых проверок. Сам факт наличия роли ещё не означает доступ ко всем данным, а доступ к данным ещё не означает право выполнить над ними любую операцию.

В результате эффективное право определяется как пересечение нескольких условий:

```text
Authenticated User
        │
        ├── Tenant context
        │
        ├── Account / Acting Account
        │
        ├── System role
        │
        ├── Account hierarchy
        │
        └── Product privileges
                 │
                 ▼
          Authorization decision
```

Такой подход позволяет отдельно управлять тем, **кто пользователь**, **какую область данных он видит** и **какие операции ему разрешены**.

## 7.1. Контекст авторизации

Основным объектом, который передаётся между модулями платформы, является `AuthenticatedUser`.

Интерфейс определяет контекст, необходимый для последующих проверок:

```text
AuthenticatedUser
├── id
├── username
├── tenantId
├── tenantCode
├── accountId
├── accountName
├── actingAccountId
├── clientId
├── clientName
├── userRole
├── productRoles
├── accountPath
└── dataScope
```

Таким образом, авторизация не должна самостоятельно разбирать JWT или другой authentication credential.

Authentication layer формирует identity, а authorization layer получает уже подготовленный контекст.

Это принципиальное разделение:

```text
Authentication
    ↓
Identity
    ↓
Tenant + Client + Account
    ↓
Authorization
```

В контексте пользователя присутствуют два связанных, но разных идентификатора Account:

* `accountId` — аккаунт, к которому непосредственно привязан пользователь;
* `actingAccountId` — аккаунт, от имени которого пользователь выполняет текущую работу.

Это позволяет поддерживать иерархическую модель доступа.

## 7.2. Account как основа области данных

В текущей реализации `Account` является не просто пользовательской записью. Account представляет узел иерархии, через который определяется принадлежность данных и область доступа.

В проекте предусмотрены следующие типы узлов:

```text
TENANT
    │
    └── CLIENT
          │
          └── GROUP
                │
                └── ACCOUNT
                      │
                      └── SUB
```

Отдельно существуют административные типы:

```text
SYS_ADMIN
TNT_ADMIN
CLIENT_ADMIN
GROUP_ADMIN
PRODUCT_ADMIN
```

В `AccountEntity` это отражается полями:

```text
id
tid
client_id
parent_id
node_type
name
id_path
```

Особенно важны `parent_id` и `id_path`.

`parent_id` определяет непосредственного родителя узла.

`id_path` хранит путь в иерархии и используется как часть механизма работы с иерархическими правами.

Таким образом, структура Account одновременно является структурой организационного подчинения и структурой доступа к данным.

## 7.3. Иерархический доступ

Одной роли недостаточно, чтобы определить доступ к конкретному объекту.

Перед проверкой права на действие система должна определить, имеет ли текущий `actingAccount` отношение к Account, которому принадлежит ресурс.

В `AuthorizationServiceImpl` это реализовано через проверку:

```text
accountDataService.isParent(parentId, childId)
```

Для обычных ресурсов логика имеет вид:

```text
actingAccount
      │
      ▼
resourceAccount
```

Доступ разрешается, если текущий рабочий Account находится на соответствующем уровне выше или совпадает с Account ресурса.

Например:

```text
CLIENT
  │
  └── GROUP
        │
        └── ACCOUNT A
              │
              └── SUB A1
```

Если пользователь действует из `GROUP`, ему могут быть доступны объекты `ACCOUNT A` и `SUB A1`.

Если пользователь действует из `ACCOUNT A`, его область ограничивается соответствующей веткой.

Таким образом, Account hierarchy отвечает прежде всего на вопрос:

> **К каким данным пользователь вообще может иметь доступ?**

Это отдельная проверка и она не заменяется ролью.

## 7.4. Acting Account

В модели существует различие между пользователем и текущей рабочей точкой иерархии.

`accountId` определяет Account, к которому пользователь привязан.

`actingAccountId` определяет Account, от имени которого выполняется операция.

Это особенно важно для административных и иерархических сценариев.

Например:

```text
User
  accountId = 105

Account hierarchy
  100
   └── 105
       └── 110
```

Пользователь может быть связан с одним Account, но работать в контексте другого разрешённого Account.

Поэтому проверки доступа используют именно `actingAccountId`, когда необходимо определить текущую область работы.

Архитектурно это позволяет разделить:

```text
WHO
  = Principal Account

WHERE
  = Acting Account

WHAT
  = Permission

ON WHAT
  = Resource
```

Именно такое разделение заложено в интерфейсе `AuthenticatedUser`.

## 7.5. Роли и крупнозернистые права

Для операций верхнего уровня используется роль пользователя.

В коде присутствуют два связанных набора ролей.

`UserRole` содержит:

```text
SYS_ADMIN
TNT_ADMIN
CLIENT_ADMIN
GROUP_ADMIN
PRODUCT_ADMIN
SALES
DEFAULT_USER
```

`AuthZ.Role`, используемый непосредственно матрицей авторизации, содержит:

```text
SYS_ADMIN
TNT_ADMIN
GROUP_ADMIN
PRODUCT_ADMIN
ACCOUNT
SUB
```

Это означает, что модель ролей в проекте сейчас находится в стадии унификации: доменная модель `UserRole` и модель, используемая `AuthZMatrix`, не полностью совпадают.

Фактическая проверка в `AuthorizationServiceImpl` выполняется через:

```text
AuthZMatrix.roleHasPermission(
    role,
    resourceType,
    action
)
```

`AuthZMatrix` является статической матрицей, определённой в коде.

Она связывает:

```text
Role
    ↓
ResourceType
    ↓
Action
```

Например, для `TNT_ADMIN` определён набор разрешений на Tenant, Client, Product, Account, Contract и другие ресурсы.

Для обычного `ACCOUNT` в матрице определены, в частности:

```text
POLICY:SELL
POLICY:QUOTE

PRODUCT:VIEW
PRODUCT:SELL
PRODUCT:QUOTE

INS_COMPANY:VIEW
```

Таким образом, роль задаёт базовый набор возможностей.

## 7.6. Resource и Action

Авторизация в платформе строится вокруг пары:

```text
ResourceType + Action
```

В `AuthZ` определены следующие типы ресурсов:

```text
TENANT
CLIENT
CLIENT_PRODUCTS
TENANT_ADMIN
LOB
PRODUCT
ACCOUNT
ACCOUNT_PRODUCT
TOKEN
LOGIN
POLICY
POLICY_ADDON
CONTRACT
FILE
INS_COMPANY
```

Доступные действия:

```text
ALL
VIEW
LIST
MANAGE
GO2PROD
CREATE
QUOTE
SELL
TEST
```

Некоторые действия имеют специальное бизнес-значение.

`MANAGE` используется как обобщённое управление объектом.

`VIEW` означает просмотр полного объекта.

`LIST` предназначен для доступа к списку.

`GO2PROD` связан с переводом версии продукта в production.

`QUOTE` и `SELL` относятся непосредственно к страховым операциям.

`TEST` используется для доступа к расчётам по DEV-версии продукта.

В итоге проверка выглядит концептуально так:

```text
Can user perform

    PRODUCT : VIEW

or

    PRODUCT : SELL

or

    POLICY : QUOTE
```

Это позволяет отделять доступ к объекту от конкретной операции над ним.

## 7.7. Product Privileges

Общей роли недостаточно для управления продажами страховых продуктов.

Поэтому в платформе существует отдельный уровень продуктовых прав.

Таблица `acc_product_roles` связывает:

```text
Tenant
Client
Account
Product
Role Account
```

и хранит отдельные признаки:

```text
can_read
can_quote
can_policy
can_addendum
can_cancel
can_prolongate
```

Таким образом, для конкретного Account и продукта можно определить отдельный набор бизнес-операций.

Например:

```text
Account: SALES_01
Product: CASCO

can_read       = true
can_quote      = true
can_policy     = true
can_addendum   = false
can_cancel     = false
can_prolongate = true
```

Это означает, что пользователь может работать с продуктом, но набор разрешённых операций над ним ограничен.

Для получения продуктового права используется `AccountProductRoles`.

Интерфейс прямо предусматривает поиск права с учётом иерархии:

```text
getProductRole(accountId, productId)
```

В `AuthorizationServiceImpl` продуктовая проверка сопоставляет бизнес-действия с соответствующими флагами:

```text
VIEW  → canRead
QUOTE → canQuote
SELL  → canPolicy
```

Поэтому Product Role является отдельным механизмом относительно системной роли.

## 7.8. Два уровня проверки

Фактическая авторизация ресурса выполняется минимум в двух измерениях.

Первое — **область данных**:

```text
Есть ли у actingAccount доступ к Account,
к которому относится ресурс?
```

Второе — **право на действие**:

```text
Разрешено ли роли выполнять это действие
над данным типом ресурса?
```

В `AuthorizationServiceImpl` эти проверки выполняются последовательно.

Упрощённо:

```text
Request
   │
   ▼
resourceAccount
   │
   ├── Account hierarchy check
   │
   ▼
role/resource/action check
   │
   ▼
Authorized
```

Если иерархическая проверка не проходит, возвращается `ForbiddenException`.

Если роль не имеет соответствующего разрешения, также возвращается `ForbiddenException`.

Следовательно:

```text
Authorization =
    Data Scope
    AND
    Action Permission
```

Одна из этих проверок не заменяет другую.

## 7.9. Особый случай Product и INS_COMPANY

Для некоторых ресурсов направление иерархической проверки отличается.

В коде отдельно обработаны:

```text
PRODUCT
INS_COMPANY
```

Для них предполагается, что ресурс принадлежит клиентскому уровню, поэтому проверка выполняется в обратном направлении относительно обычного ресурса:

```text
resourceAccount
      │
      ▼
user.accountId
```

Это отражает отличие владения продуктом от владения обычным пользовательским портфелем.

Таким образом, иерархическая авторизация зависит не только от наличия `accountId`, но и от типа ресурса.

Это важная часть текущей реализации и её нельзя свести к одному универсальному SQL-фильтру.

## 7.10. Product access и Process Flow

Product privileges используются не только при непосредственном открытии продукта.

Они участвуют в бизнес-процессах Quote и Policy.

В `ProcessOrchestratorService` авторизация разделяет операции:

```text
PRODUCT:QUOTE
PRODUCT:SELL
```

Дополнительно используется:

```text
POLICY:TEST
```

для доступа к расчёту по DEV-версии.

Получается следующая схема:

```text
Quote
  │
  ├── PRODUCT:QUOTE
  │
  └── POLICY:TEST
        ↓
      DEV

Sell
  │
  ├── PRODUCT:SELL
  │
  └── POLICY:TEST
        ↓
      DEV
```

То есть право на выполнение страховой операции и право работать с конкретной версией продукта являются отдельными аспектами авторизации.

## 7.11. Привязка пользователя к Account

Пользователь не получает Account непосредственно из собственной записи.

В базе существует отдельная связь:

```text
acc_logins
      │
      │ user_login + tenant
      ▼
acc_account_logins
      │
      ├── client_id
      ├── account_id
      └── is_default
```

Один пользователь может иметь несколько привязок к Account.

При разрешении контекста система использует:

```text
Tenant
+
Client
+
User Login
```

После этого находится список доступных Account.

Если Account передан явно через контекст запроса, он используется дальше для проверки.

Если Account не передан, выбирается Account с:

```text
is_default = true
```

Если default Account не найден, используется первый доступный Account.

Таким образом, пользовательская identity и область данных не являются одним и тем же объектом.

```text
Login
   ↓
AccountLogin
   ↓
Account
   ↓
Account hierarchy
```

## 7.12. Client как часть authorization context

Client участвует не только в аутентификации.

Он также используется при определении того, к каким Account имеет доступ пользователь.

Это особенно важно для одного пользователя, работающего через разные интеграционные каналы.

Связь:

```text
Tenant
   │
   └── Client
          │
          └── AccountLogin
                 │
                 └── Account
```

означает, что один и тот же login может иметь разные доступные Account в зависимости от Client.

Поэтому authorization context нельзя строить только по `userLogin`.

Минимальный контекст поиска Account:

```text
Tenant + Client + Login
```

Это является важной частью текущей модели.

## 7.13. Административные роли

Административные роли используются для управления различными уровнями системы.

В проектной модели выделены:

```text
SYS_ADMIN
TNT_ADMIN
CLIENT_ADMIN
GROUP_ADMIN
PRODUCT_ADMIN
```

Их назначение следует из иерархии:

```text
SYS_ADMIN
    │
    └── Tenant
          │
          └── Client
                │
                └── Group
                      │
                      └── Account
```

`SYS_ADMIN` относится к уровню платформы.

`TNT_ADMIN` управляет Tenant.

`CLIENT_ADMIN` относится к клиентскому уровню.

`GROUP_ADMIN` управляет группой.

`PRODUCT_ADMIN` связан с управлением продуктовым конструктором.

Однако фактическая матрица `AuthZMatrix` пока не полностью соответствует этому набору ролей. В частности, в ней используются `ACCOUNT` и `SUB` вместо `SALES`, а `CLIENT_ADMIN` и некоторые другие значения отсутствуют.

Это следует рассматривать как текущее техническое состояние реализации, а не как окончательную модель.

## 7.14. Проверки на уровне сервисов

Основным механизмом доменной авторизации является `AuthorizationService`.

Проверки выполняются непосредственно в сервисах перед выполнением операции.

В текущем проекте такие проверки присутствуют, в частности, для:

```text
Client
Account
Account Product
Login
Token
Contract Schema
Product
LOB
Policy / Process
```

Например:

```text
getAccountById()
    → ACCOUNT:VIEW

createAccount()
    → ACCOUNT:MANAGE

grantProduct()
    → ACCOUNT_PRODUCT:MANAGE

getProductVersion()
    → PRODUCT:VIEW

quote()
    → PRODUCT:QUOTE

sell()
    → PRODUCT:SELL
```

Это важнее, чем наличие только controller-level защиты.

Даже если API вызывается не непосредственно через существующий controller, бизнес-сервис должен сохранять собственную проверку доступа.

## 7.15. Проверки на уровне Controller

Дополнительно используется Spring Security `@PreAuthorize`.

В текущем проекте такие проверки применяются, например, к административным API:

```text
TenantManagementController
ProductRoleManagementController
LoginManagementController
ClientConfigurationController
```

Например, операции Tenant Administration доступны ограниченному набору административных ролей.

Таким образом, в платформе существуют два уровня:

```text
HTTP / Controller
        ↓
Spring Security / @PreAuthorize
        ↓
Service
        ↓
AuthorizationService
```

Controller-level проверка обеспечивает раннее отсечение явно запрещённых вызовов.

Service-level проверка защищает саму бизнес-операцию и её область данных.

## 7.16. ProductRole и Role — разные понятия

Важно не смешивать две модели.

**Role** отвечает за общие возможности пользователя:

```text
PRODUCT_ADMIN
TNT_ADMIN
ACCOUNT
...
```

**ProductRole** отвечает за конкретный продукт:

```text
Product
    +
Account
    +
canRead
canQuote
canPolicy
canAddendum
canCancel
canProlongate
```

Например, пользователь может иметь право:

```text
PRODUCT:VIEW
```

но не иметь:

```text
PRODUCT:SELL
```

или иметь системное право выполнять продажу, но не иметь `canPolicy` для конкретного продукта.

Поэтому конечное бизнес-право может потребовать одновременно нескольких условий.

## 7.17. Портфель как область видимости данных

В проектной документации Account также описывается как портфель договоров.

Договор связан с Account, и пользователь видит данные в соответствии со своей позицией в Account hierarchy.

Концептуально:

```text
Tenant
   │
   └── Client
         │
         └── Group
               │
               ├── Account A
               │    └── contracts
               │
               └── Account B
                    └── contracts
```

Если пользователь работает на уровне Account A, он не должен автоматически видеть договоры Account B.

Если пользователь имеет права на Group, область может распространяться на дочерние Account.

Именно поэтому авторизация и data access тесно связаны, но не являются одним механизмом.

Authorization определяет допустимый scope.

Data access должен использовать этот scope при выборке данных.

## 7.18. Access через Account Token

В системе существует отдельный механизм `acc_account_tokens`.

Такой token связан с:

```text
Tenant
Client
Account
```

и предназначен для сценариев, когда продажи выполняются через публичные сайты или другие каналы, но необходимо определить, в какой портфель должны попадать создаваемые договоры.

Особенность этого механизма — ограниченная область использования.

Такой канал предназначен для записи в определённый Account и не должен использоваться для получения данных этого портфеля.

Таким образом:

```text
Public channel
      │
      ▼
Account Token
      │
      ▼
Target Account
      │
      ▼
New contract
```

Это отдельный механизм от пользовательского доступа к данным.

## 7.19. Разделение Authentication и Authorization

Архитектурно система разделяет ответственность следующим образом.

Authentication определяет:

```text
кто?
```

и формирует:

```text
Tenant
Client
Login
Identity
Account context
```

Authorization определяет:

```text
можно ли?
```

и проверяет:

```text
Account hierarchy
+
Role permissions
+
Product privileges
+
Resource
+
Action
```

В итоге полный путь запроса можно представить так:

```text
HTTP Request
      │
      ▼
Authentication
      │
      ▼
Identity Resolution
      │
      ├── Tenant
      ├── Client
      ├── Login
      └── Account
      │
      ▼
Authorization
      │
      ├── Account hierarchy
      ├── Role
      ├── Resource
      ├── Action
      └── Product privileges
      │
      ▼
Business Service
      │
      ▼
Data
```

Такое разделение позволяет менять механизм аутентификации, не переписывая доменную авторизацию.

## 7.20. Текущее состояние реализации

На текущем состоянии проекта авторизация уже имеет рабочий фундамент:

* существует `AuthenticatedUser` / `UserDetailsImpl`;
* существует Tenant context и Client context;
* существует Account hierarchy (`AccountNodeType`: TENANT → CLIENT → GROUP → ACCOUNT → SUB + admin-типы SYS_ADMIN, TNT_ADMIN, CLIENT_ADMIN, GROUP_ADMIN, PRODUCT_ADMIN);
* существует `actingAccountId`;
* существует `AuthorizationService` / `AuthorizationServiceImpl`;
* существует статическая `AuthZMatrix` (ResourceType → applicable Actions; Role → permissions);
* существует проверка Resource + Action через `roleHasPermission`;
* существует Product Role API (`checkProductAction`), но не всегда вызывается из основного `check()`;
* существуют service-level проверки и частично `@PreAuthorize`;
* существует отдельный механизм Account Token;
* существует разделение области данных (hierarchy/`isParent`) и разрешённых операций (matrix).

При этом ряд элементов ещё не является окончательной реализацией.

В частности:

1. `UserRole` / `AccountNodeType` и `AuthZ.Role` содержат пересекающиеся, но не синхронизированные наборы ролей; маппинг хрупкий (`AuthZ.Role.valueOf(user.getUserRole())`).
2. Отдельной сущности Privilege / ACL в БД нет — права зашиты в `AuthZMatrix` (в матрице есть временные `// ToDo - delete it just to test` permissions).
3. `CustomPermissionEvaluator` — placeholder, не реализует проверку прав.
4. Проверка `AuthZMatrix.isApplicable()` в `AuthorizationServiceImpl` закомментирована.
5. Вызов `checkProductAction()` из основного `check()` закомментирован / не всегда активен.
6. Часть административных `@PreAuthorize` закомментирована или в переходном состоянии.
7. Explicit deny / override policy engine отсутствует.
8. На фронте tenant-изоляция маршрутов (`TenantGuard`) не enforced.

Поэтому текущую архитектуру следует описывать как:

```text
Authorization
=
Account Hierarchy
+
Role Matrix (AuthZMatrix)
+
Product Roles (частично)
+
Resource / Action Checks (частично)
```

а не как полностью реализованный ABAC/Policy Engine.

## 7.21. Архитектурный принцип

Главный принцип текущей модели можно сформулировать так:

> **Право пользователя определяется не одной ролью, а сочетанием его рабочей области и разрешённых действий.**

Account hierarchy отвечает за область данных:

```text
WHERE
```

Role и Resource/Action отвечают за общие возможности:

```text
WHAT
```

Product Role отвечает за конкретные страховые продукты:

```text
WHAT ON WHICH PRODUCT
```

А `actingAccountId` определяет текущую рабочую точку пользователя:

```text
FROM WHERE
```

В результате авторизационное решение можно представить как:

```text
Principal
    │
    ▼
Acting Account
    │
    ├── Data Scope
    │
    ▼
Resource
    │
    ▼
Action
    │
    ├── System Role
    │
    └── Product Role
           │
           ▼
      Authorization
```

Именно эта модель должна оставаться основой дальнейшего развития авторизации: **иерархия Account определяет область данных, системные права определяют общие операции, а Product Role уточняет разрешения для конкретного страхового продукта.**

## 7.22. Оптимизация и рефакторинг (AuthN / AuthZ / Tenant)

Ниже — практические улучшения по коду `pt-auth` / фронту, без смены целевой модели.

### Критично для безопасности

1. **Довести crypto-verify JWT** для `JWT` и `KEYCLOAK` (JWKS), не полагаться на parse + `iss`/`exp` alone.
2. **Закрыть или защитить** `POST .../auth/token` (сейчас JWT без пароля).
3. **Завершить или отключить** `HEADERS` strategy; в незавершённом виде опасна.
4. **Включить `TenantGuard`** на фронте (сейчас early `return true`).
5. **Убрать test-permissions** из `AuthZMatrix` (`ToDo - delete it just to test`).

### Согласованность модели

6. **Единый enum AuthType** на слоях: `AuthType` (pt-auth), `TenantAuthType`, Client DTO — сейчас расходятся.
7. **Единый Role enum**: связать `AccountNodeType` admin-роли и `AuthZ.Role` явным маппингом, без `valueOf` по строке.
8. **Включить** `isApplicable()` и `checkProductAction()` в основной `check()`, либо удалить мёртвый код.
9. **Реализовать или удалить** `CustomPermissionEvaluator` — не оставлять placeholder в Spring Security path.

### Упрощение filter chain

10. **AccountResolutionFilter vs IdentityResolutionFilter**: сейчас resolve identity фактически внутри Account filter; имена и ответственность размыть — либо переименовать, либо реально разнести шаги (resolve auth type → identity → account → impersonation).
11. **Дублирование `X-Account-Id`**: парсится и в filter, и в `LocalJwtAuthenticationStrategy` — оставить одно место.
12. **RequestContext cleanup**: убедиться, что `ContextCleanupFilter` покрывает все ThreadLocal/request attributes при ошибках mid-chain.

### Данные и изоляция Tenant

13. **Гарантировать `tid` в запросах репозиториев** (filter/specification), а не только «в целевой архитектуре».
14. **Импersonation (`X-Imp-Tenant`)**: явно логировать audit; ограничить список impersonable tenants.
15. Tenant technical config (§8.7): as-is в БД в основном `auth_type` (+ связанные auth_config); file storage / LLM / rate limits — целевые, не выдавать за реализованные.

### Frontend

16. Синхронизировать login tenant с route `:tenantId`.
17. Не смешивать отключённый Keycloak-код с REST JWT — либо удалить мёртвый adapter, либо оформить feature-flag.

Приоритет внедрения: пункты 1–5 → 6–9 → остальное.

---


# 8. Tenant и разделение рабочих сред

В многопользовательской системе недостаточно определить, кто имеет доступ к конкретной операции. Необходимо ещё определить, **в каком рабочем пространстве пользователь работает и с какими данными и настройками он взаимодействует**.

Для этого в платформе используется понятие **Tenant**.

> **Статус раздела.** Логическая модель Tenant (`tid`, изоляция рабочих сред, связь с Account) соответствует коду (`TenantEntity`, path `{tenantCode}`, `TenantResolutionFilter`). Расширенная «техническая конфигурация Tenant» (§8.7: file storage, LLM, rate limits, SAML) — **целевая**; as-is в сущности Tenant в первую очередь `code`, `name`, `auth_type` (+ auth_config / связанные client-настройки). См. §8.8.

Tenant представляет собой изолированную область данных, настроек и пользователей. При этом Tenant не обязан напрямую соответствовать юридическому лицу. Он может представлять любую группу пользователей, для которой требуется отдельное рабочее пространство.

Это делает Tenant универсальным механизмом разделения системы. В одном случае он разделяет разные организации, в другом — филиалы одной организации, линии бизнеса или рабочие среды. В некоторых случаях разделение может использоваться даже для разграничения данных по уровню безопасности.

Например, в системе могут существовать:

```text
Company
Company-branch-1
Company-branch-2

Company-auto
Company-medical
Company-accident

Company-prod
Company-dev

Company-prod
Company-pages
```

Все эти объекты являются Tenant. Для платформы принцип их изоляции одинаков.

## 8.1. Tenant как рабочее пространство

Tenant определяет, **с какими данными и настройками работает группа пользователей**.

Внутри Tenant находятся пользователи, продукты, версии продуктов, правила, тарифы, договоры, документы и другие данные платформы.

```text
Tenant
 ├── Users
 ├── Products
 ├── Product Versions
 ├── Quotes
 ├── Policies
 ├── Documents
 ├── Settings
 └── Other Data
```

Главным признаком принадлежности данных является `tid`.

В целевой архитектуре `tid` присутствует во всех таблицах, содержащих tenant-owned данные. Это позволяет определить принадлежность записи непосредственно, не восстанавливая её через цепочку связанных объектов.

Таким образом, запрос к данным всегда выполняется в контексте конкретного Tenant:

```text
Request
   ↓
Authentication
   ↓
Tenant Context
   ↓
Authorization
   ↓
tid
   ↓
Repository
   ↓
Tenant Data
```

Tenant становится частью контекста выполнения системы.

## 8.2. Разделение пользователей и рабочих сред

Самое простое применение Tenant — разделение по организациям.

Например, одна платформа обслуживает несколько страховых компаний:

```text
Tenant: Company-A
Tenant: Company-B
Tenant: Company-C
```

У каждого Tenant свои пользователи, продукты, договоры, документы и настройки.

Но организационная принадлежность — только один из возможных критериев.

### Филиалы и подразделения

Внутри одной организации может потребоваться дополнительная изоляция по филиалам:

```text
Company
 ├── Company-Moscow
 ├── Company-SPB
 └── Company-Kazan
```

В этом случае разные группы сотрудников работают в разных Tenant. Данные одного филиала не становятся автоматически доступными другому филиалу.

Такой вариант особенно полезен, когда филиалы должны самостоятельно управлять продуктами, пользователями, настройками или другими данными.

### Линии бизнеса

Другой естественный критерий — направление страхового бизнеса.

Например, в одной организации разные группы сотрудников занимаются:

```text
Company-auto
Company-medical
Company-accident
Company-cargo
```

Сотрудники, работающие с автострахованием, получают своё рабочее пространство, сотрудники медицинского направления — другое, а сотрудники НС — третье.

Это позволяет разделить не только пользователей, но и саму конфигурацию продуктов. В Tenant автострахования могут находиться одни продукты, тарифы и правила, а в Tenant медицинского направления — совершенно другие.

При этом отдельная модель `BusinessLine` не обязательна для самой задачи изоляции. Если бизнесу требуется полноценное самостоятельное пространство, Tenant уже предоставляет такой механизм.

### Разделение по уровню безопасности

Tenant может использоваться и там, где причиной разделения является не организационная структура, а требования к безопасности.

Например, основные страховые продукты и договоры могут находиться в рабочем Tenant:

```text
Company-prod
```

А публичные лендинги и API-коды — в другом:

```text
Company-pages
```

В `Company-pages` могут размещаться продукты или настройки, предназначенные для внешнего взаимодействия: лендинги, публичные страницы, специальные API-коды и связанные с ними данные.

Такое разделение позволяет не смешивать основной рабочий контур с данными, которые по своей природе должны быть доступны более широкому кругу пользователей или внешним каналам.

При этом `Company-pages` не является каким-то специальным типом Tenant. Это обычный Tenant, которому организация назначила другое назначение и соответствующий набор пользователей, прав и данных.

### Разделение рабочих сред

Тем же способом можно организовать разные среды работы с продуктами:

```text
Company
Company-dev
Company-test
```

Здесь `Company-dev` может использоваться для разработки и настройки продуктов, а `Company` — для рабочей деятельности.

Для приложения между ними нет принципиальной разницы. Оба являются Tenant и обладают одинаковой моделью изоляции.

Это означает, что `dev`, `test`, `prod`, `pages`, `auto`, `medical` или название филиала не требуют отдельной архитектурной сущности.

**Tenant задаёт рабочее пространство, а его назначение определяется тем, какие пользователи, данные и настройки в него помещены.**

## 8.3. Tenant и группы пользователей

Таким образом, Tenant следует рассматривать прежде всего как **группу пользователей с общей областью данных и настроек**.

Группа может быть сформирована по разным признакам:

```text
                    Tenant
                       │
        ┌──────────────┼──────────────┐
        │              │              │
   Organization     Business       Security
        │              │              │
     Company        Auto/Medical    Prod/Pages
        │
      Branch
```

Эти признаки не являются взаимоисключающими.

Одна организация может иметь отдельные Tenant для филиалов. Внутри другого набора Tenant можно разделить линии бизнеса. Для некоторых данных одновременно может потребоваться отдельное рабочее пространство с более высоким уровнем изоляции.

Поэтому Tenant не следует трактовать как синоним организации.

**Организация — это бизнес-понятие.**
**Tenant — это техническая область совместной работы и изоляции.**

Одна организация может иметь много Tenant, каждый из которых предназначен для своей группы пользователей и своего набора данных.

## 8.4. Tenant и Account

Tenant определяет рабочее пространство, но внутри него всё равно необходимо управлять правами пользователей.

Для этого используется Account.

Если Tenant отвечает на вопрос:

> В каком пространстве работает пользователь?

то Account отвечает на вопрос:

> Кто именно этот пользователь и какие действия ему разрешены?

Поэтому Account существует внутри контекста Tenant:

```text
Tenant
  └── Account
       ├── Account
       ├── Account
       └── Account
```

Account может отражать организационную структуру, подразделения и другие уровни доступа.

При этом Account не заменяет Tenant. Даже если два пользователя имеют одинаковые права, но находятся в разных Tenant, они работают с разными областями данных.

## 8.5. Физическое хранение

Tenant является логическим понятием и не требует отдельной базы данных.

Несколько Tenant могут находиться в одной PostgreSQL:

```text
PostgreSQL
 ├── Company
 ├── Company-dev
 ├── Company-medical
 ├── Company-auto
 └── Company-pages
```

Изоляция обеспечивается через `tid` и правила доступа к данным.

Это позволяет начинать с общей базы данных и не связывать бизнес-модель с конкретным способом физического размещения.

При необходимости Tenant может стать естественной единицей масштабирования или дополнительной физической изоляции. Например, особо чувствительные Tenant могут быть размещены отдельно от Tenant, предназначенных для внешних страниц и публичных интеграций.

При этом прикладная модель остаётся прежней:

```text
Tenant
  ↓
tid
  ↓
Tenant Data
```

Способ физического хранения становится инфраструктурной деталью.

## 8.6. Архитектурный принцип

Tenant — это универсальный механизм разделения пользователей, данных и настроек.

Он может использоваться для:

* разделения разных организаций;
* разделения филиалов одной организации;
* разделения линий бизнеса;
* разделения рабочих сред `dev`, `test`, `prod`;
* разделения основного рабочего контура и внешних страниц или API;
* дополнительной изоляции данных с различными требованиями безопасности.

При этом сама модель остаётся одинаковой:

```text
                     Tenant
                        │
              ┌─────────┴─────────┐
              │                   │
           Users                Data
              │                   │
              └─────────┬─────────┘
                        │
                       tid
```

Название Tenant и его назначение могут различаться, но технический принцип остаётся одним: **каждый Tenant представляет самостоятельную область совместной работы группы пользователей с собственной областью данных и настроек**.

Это позволяет не создавать отдельную сущность для каждого нового варианта разделения. Если появляется новая группа пользователей, которой требуется самостоятельное пространство данных и настроек, она может получить собственный Tenant.

Именно поэтому Tenant является не просто механизмом multi-tenancy, а базовым способом организации рабочих пространств платформы.

## 8.7. Техническая конфигурация Tenant

Если Tenant является самостоятельным рабочим пространством, возникает следующий вопрос: **что именно можно настроить независимо для каждого Tenant?**

Ответ должен быть шире, чем просто список пользователей и продуктов. Tenant должен иметь собственную техническую конфигурацию, которая определяет, каким образом пользователи подключаются к системе, где хранятся их файлы, какие внешние интерфейсы доступны и какие ограничения применяются к потреблению ресурсов.

Эта конфигурация принадлежит Tenant и не должна требовать изменения глобальной конфигурации приложения.

Управлять такой конфигурацией должен пользователь с административными полномочиями внутри Tenant — **Tenant Admin**.

Условно настройки можно разделить на несколько групп.

### Аутентификация

Tenant может самостоятельно определять способ аутентификации пользователей.

**As-is (код):** поле `TenantEntity.authType` / client override; enum `AuthType` = `LOCAL_JWT | JWT | HEADERS | APIKEY | KEYCLOAK | NONE`. Параметры схем (issuer, audience, jwks_uri и т.п.) хранятся в tenant auth_config там, где стратегия это читает. Подробности готовности схем — §6.4 и §6.10.

**Целевое расширение** (ещё не как полноценный admin UI / единый config API):

```text
authentication
├── type
├── parameters
└── policies
```

Примеры целевых профилей:

```text
LOCAL_JWT
  └── password policy / token TTL

JWT / KEYCLOAK (OIDC)
  ├── issuer
  ├── audience
  ├── jwks_uri
  └── clientId (IdP)

SAML                          ← не реализовано в AuthType
  ├── entityId
  ├── metadata
  └── certificate
```

Секреты (`clientSecret`, API keys) не должны возвращаться через обычный API чтения настроек в открытом виде.

Таким образом, Tenant может иметь собственную схему подключения пользователей, не меняя глобальную конфигурацию платформы. Конкретный набор реализованных типов — только из `AuthType`, не из целевого списка SAML/OIDC «в полном объёме».

### Хранилище файлов

Аналогичный принцип применяется к файловому хранилищу.

Tenant может иметь собственный тип хранилища и параметры подключения:

```text id="j5n2rx"
fileStorage
├── type
└── parameters
```

Например:

```text id="v6c8mw"
S3
  ├── endpoint
  ├── bucket
  ├── region
  └── credentials

MINIO
  ├── endpoint
  ├── bucket
  └── credentials

LOCAL
  └── path
```

Таким образом, разные Tenant могут использовать разные хранилища, не смешивая свои файлы.

Как и для аутентификации, секретные параметры должны храниться защищённым способом и не возвращаться клиенту в открытом виде.

### LLM и внешние сервисы

Tenant-specific должны быть и настройки внешних сервисов, если они используются бизнес-функциями платформы.

Например, LLM-конфигурация может включать:

```text id="e2w7kc"
llm
├── provider
├── model
├── endpoint
├── timeout
└── apiKey
```

При этом API-ключ является секретом и должен храниться отдельно от обычных параметров конфигурации в защищённом виде.

Этот же принцип может применяться к другим внешним интеграциям:

```text id="n7p4qa"
Tenant
 ├── Authentication
 ├── File Storage
 ├── LLM
 ├── External APIs
 └── Other Integrations
```

Не каждая интеграция обязана поддерживаться каждым Tenant. Возможность использования конкретного сервиса определяется конфигурацией и разрешениями платформы.

### API

Tenant может иметь собственную конфигурацию API-доступа.

Здесь важно разделять два понятия.

Первое — **API платформы**, через который пользователи и внешние системы обращаются к Tenant.

Второе — **внешние API и интеграции**, которые сам Tenant использует для взаимодействия с другими системами.

Для API Tenant могут настраиваться:

```text id="k9r5fz"
api
├── enabled
├── authentication
├── rateLimit
├── allowedOrigins
└── integration settings
```

Например, для публичного Tenant `pages` может быть разрешён ограниченный API-доступ, тогда как для основного рабочего Tenant набор доступных API может быть значительно уже.

API-ключи и другие секреты также относятся к защищённым параметрам Tenant.

### Ограничения ресурсов

Некоторые параметры Tenant задают не функциональность, а допустимое потребление ресурсов.

Например:

```text id="c3x8vn"
limits
├── databaseSize
├── fileStorageSize
├── apiRateLimit
├── requestSize
└── other quotas
```

Здесь важно различать **настройку** и **ограничение платформы**.

Например, максимальный размер базы данных может быть установлен платформой для конкретного Tenant:

```text
database quota = 100 GB
```

Tenant Admin может видеть текущее использование и, возможно, запросить изменение квоты, но не обязательно должен иметь возможность самостоятельно установить произвольное значение.

То же относится к rate limit.

Tenant может иметь собственный лимит:

```text
100 requests / second
```

но фактический диапазон допустимых значений должен контролироваться платформой.

Это позволяет Tenant Admin управлять параметрами в пределах предоставленного ему тарифа или политики платформы.

### Что входит в Tenant Configuration

В результате техническую конфигурацию Tenant можно представить следующим образом:

```text id="h4q8mz"
Tenant Configuration
│
├── Authentication
│   ├── type
│   └── parameters
│
├── File Storage
│   ├── type
│   └── parameters
│
├── External Services
│   ├── LLM
│   └── other integrations
│
├── API
│   ├── access
│   ├── authentication
│   └── rate limits
│
└── Resource Limits
    ├── database quota
    ├── file storage quota
    └── request limits
```

При этом не все настройки являются свободно изменяемыми.

Часть параметров может задаваться только платформой, часть — Tenant Admin, а некоторые значения могут быть доступны для просмотра, но не для изменения.

Поэтому для каждой настройки следует определить не только значение, но и **кто имеет право им управлять**.

### Tenant Admin

Tenant Admin является владельцем административной конфигурации Tenant.

Его зона ответственности может включать:

* пользователей и их доступ;
* способ аутентификации;
* настройки файлового хранилища;
* настройки внешних интеграций;
* LLM;
* API-доступ;
* rate limits в разрешённых пределах;
* просмотр использования ресурсов;
* доступные квоты и другие технические параметры Tenant.

При этом Tenant Admin не должен автоматически получать права администратора всей платформы.

Это принципиальное разделение:

```text id="s6k2wp"
Platform Admin
      │
      ├── manages platform
      ├── defines available capabilities
      └── defines limits
              │
              ↓
         Tenant Admin
              │
              ├── manages Tenant
              ├── configures allowed capabilities
              └── manages Tenant users
```

Платформа определяет, **что вообще разрешено Tenant**, а Tenant Admin определяет, **как разрешённые возможности используются внутри его рабочего пространства**.

Например, платформа может разрешить Tenant использовать S3, MinIO и локальное хранилище. Tenant Admin выбирает S3 и задаёт параметры конкретного хранилища.

Или платформа может установить максимальный rate limit в 1000 запросов в секунду, а Tenant Admin выбрать значение 200 запросов в секунду.

Такой принцип позволяет сохранить управляемость платформы и одновременно сделать Tenant действительно самостоятельным рабочим пространством.

В итоге Tenant становится не только контейнером бизнес-данных, но и **самостоятельным контекстом конфигурации системы**.

```text id="p7m3xd"
Tenant
│
├── Users
├── Business Data
├── Products
├── Documents
│
└── Technical Configuration
    ├── Authentication
    ├── File Storage
    ├── LLM
    ├── API
    ├── Integrations
    └── Resource Limits
```

Именно это позволяет использовать одну платформу для существенно разных сценариев: от обычной рабочей среды страховой компании до отдельного Tenant для разработки, специализированной линии бизнеса или публичных страниц.

## 8.8. Текущее состояние Tenant в коде (as-is)

### Разрешение Tenant на запросе

1. URL вида `/api/v1/{tenantCode}/...`.
2. `TenantResolutionFilter` поднимает Tenant в `RequestContext`.
3. Далее AuthN/AuthZ работают уже внутри этого Tenant (кроме impersonation).

### Создание Tenant

`TenantService` при создании Tenant заводит базовую иерархию Account (в т.ч. узлы `SYS_ADMIN` / `TNT_ADMIN` / `PRODUCT_ADMIN` / default `ACCOUNT` в зависимости от сценария) — Tenant сразу получает каркас админ-структуры, а не только запись в таблице tenants.

### Impersonation

`TenantImpersonationFilter` + заголовок `X-Imp-Tenant` для `SYS_ADMIN`: смена рабочего Tenant без повторного логина. Это платформенный механизм, не «обычный» user feature.

### Что верно в модели §8.1–8.6

* Tenant = логическое рабочее пространство, не обязательно юрлицо.
* Изоляция через `tid`, общая PostgreSQL допустима.
* Account живёт внутри Tenant и не заменяет Tenant.
* Один Tenant — много Clients с разным authType.

### Что ещё целевое

* Полный tenant-admin UI для file storage / LLM / quotas / rate limits (§8.7).
* Гарантированный `tid` на **всех** tenant-owned таблицах и во всех repository queries (нужен аудит схемы и сервисов).
* Фронтовая проверка, что route tenant = login tenant.

---


# 9. Product Domain

Продукт — конфигурация страхового предложения внутри Tenant. Иерархия:

```text
Tenant
  └── Contract schema (mt_attribute_def)     ← словарь полей договора
  └── LOB / продуктовая группа              ← линия бизнеса, mpVars, covers, …
        └── Product
              └── Product Version (DEV | PROD)
                    ├── vars, packages, validators, CEL, …
                    └── Calculator (на пакет)
```

- **Схема договора** — источник новых атрибутов на уровне тенанта (§13).
- **LOB** — шаблон группы продуктов: состав полей, покрытия, тексты (§13–14).
- **Версия продукта** — зафиксированный снимок для расчёта и продажи (§14–15).

## Версионирование (as-is)

В коде `versionStatus`: **`DEV`** и **`PROD`**.

- Изменения конфигурации версии — только в **DEV** (`getVersion4Update`).
- Публикация: операция **GO2PROD** копирует DEV → PROD.
- Новая DEV после PROD: словарь из LOB + перенос продуктовых флагов с предыдущей PROD (см. §13).

Опубликованная PROD не должна меняться задним числом: старый договор ссылается на `productVersion`, на которой был оформлен.

Подробно: **§13** (каскад словаря), **§14** (рычаги), **§15** (калькулятор, quote/save, тест).

---


# 10. Pricing, Calculator и Rules

Краткий обзор. Детали — **§15**.

- **Calculator** — формулы и таблицы коэффициентов на пакет; пишет премии/СС во vars договора.
- **Rules (CEL)** — конфигурируемые условия над vars без Java-кода процесса.
- **Validators** — декларативные проверки QUOTE/SAVE (не CEL).

Среды: DEV — настройка и тест; PROD — продажа по опубликованной версии. Quote и save используют один каркас договора; различие — lifecycle и шаги оркестратора (§11, §15).

---


# 11. Quote и Policy lifecycle

```text
JSON договора
    ├── POST …/sales/quotes   → расчёт, статус QUOTE
    └── POST …/sales/policies → валидация, расчёт, номер, запись (ISSUED | UNDERWRITING → …)
```

## Статусы (as-is)

| Статус | Смысл |
|--------|--------|
| `QUOTE` | Черновик расчёта |
| `UNDERWRITING` | Требует ручного рассмотрения (целевой soft-gate на save) |
| `ISSUED` | Выпущен |
| `PAID` | Оплачен |

## Quote и Policy

- **Quote** — предварительный расчёт и предложение.
- **Policy** — зафиксированный договор; Party / IO хранятся как snapshot.

Если Party создана через `masterPartyId`, изменение Master Data после выпуска не меняет уже существующий полис.

Пайплайн шагов и хранение JSON: **§15** и `PoliTechAPI/docs/POLICY_QUOTE_SAVE.md`.

---


# 12. Страховой контракт

## 12.1. Общая концепция

Страховой контракт — это бизнес-модель, описывающая страхуемую ситуацию, параметры страхования и данные, необходимые для расчёта и оформления договора.

Контракт должен быть независим от конкретного способа передачи данных. Поэтому в платформе разделяются две модели:

1. **каноническая модель данных** — нормализованное бизнес-представление страхового контракта;
2. **транспортная модель** — формат, в котором данные поступают во внутренний API или из внешней системы.

Каноническая модель используется внутри расчётного и бизнес-слоя. Она является основой для:

* расчёта страховой премии;
* применения правил;
* проверки обязательности данных;
* формирования документов;
* работы с договором после его оформления;
* обращения к значениям в формулах.

Транспортная модель предназначена для обмена данными. Она может иметь структуру, удобную для внешнего API, интеграции или конкретного канала продаж.

Общий поток преобразования выглядит следующим образом:

```text
Transport Model
      ↓
Mapping
      ↓
Canonical Model
      ↓
Calculation / Rules / Business Logic
      ↓
Policy / Quote
```

Таким образом, формулы и бизнес-правила не должны зависеть от конкретного JSONPath транспортного протокола.

---

## 12.2. Каноническая модель данных

### 12.2.1. Назначение

Каноническая модель является единым представлением страхового контракта внутри платформы.

Она описывает бизнес-смысл данных, а не способ их передачи.

Например, во внешнем запросе телефон может передаваться как массив:

```json
"phones": [
  {
    "typeCode": "MOBILE",
    "value": "79211112233",
    "isPrimary": true
  }
]
```

В канонической модели это один бизнес-атрибут:

```text
PolicyHolder
└── phone
```

При mapping транспортная модель преобразуется в соответствующее каноническое значение.

Каноническая модель не должна содержать транспортные признаки, которые нужны только для выбора или идентификации передаваемого элемента.

---

### 12.2.2. Правила канонической модели

Для канонической модели применяются следующие правила.

**Первое правило — модель является семантической.**

Каждое поле должно описывать бизнес-значение, а не особенности конкретного протокола.

**Второе правило — каноническая модель не содержит transport metadata.**

В неё не входят:

* `partyId`;
* `masterPartyId`;
* `isPrimary`;
* транспортные `externalId`;
* технические идентификаторы конкретного массива.

**Третье правило — единичные бизнес-значения представлены единичными атрибутами.**

Например:

```text
phone
email
document
address
```

Если транспорт передаёт несколько вариантов, mapping должен определить, какой из них соответствует каноническому значению.

**Четвёртое правило — массив используется только там, где множественность является частью бизнес-модели.**

Например:

```text
drivers[]
transport[]
flightSegments[]
covers[]
risks[]
```

При этом несколько транспортных элементов могут преобразовываться в один канонический элемент.

**Пятое правило — каждый элемент канонической модели имеет уникальный код.**

Код является стабильным идентификатором бизнес-атрибута и используется, в частности, в формулах.

---

### 12.2.3. Уникальные коды элементов

Каждый элемент канонической модели получает уникальный `code`.

Код должен позволять однозначно определить принадлежность атрибута соответствующей бизнес-сущности.

Для верхнеуровневых объектов используются префиксы:

| Префикс | Область        |
| ------- | -------------- |
| `ph_`   | Policy Holder  |
| `pl_`   | Policy         |
| `io_`   | Insured Object |

Например:

```text
ph_person_firstName
ph_person_lastName
ph_person_birthDate
ph_person_age

pl_startDate
pl_endDate
pl_durationYears
pl_durationMonths
pl_durationDays

io_packageCode
io_sumInsured
io_vehicle_vin
```

Код не является JSONPath.

Например:

```text
ph_person_age
```

является каноническим кодом, а:

```text
$.policyHolder.person.age
```

является путём в конкретном представлении данных.

Это позволяет изменять транспортную структуру, не меняя формулы, использующие канонические коды.

---

## 12.3. Структура канонического контракта

Общая структура:

```text
Contract
├── Policy
├── Policy Holder
└── Insured Object
```

На уровне API конкретные объекты могут быть представлены в JSON-структуре, отличающейся от внутренней канонической структуры.

Концептуально контракт состоит из:

```text
Contract
├── policy
│   ├── productCode
│   ├── startDate
│   ├── endDate
│   ├── issueDate
│   ├── currencyCode
│   ├── installmentType
│   ├── durationYears
│   ├── durationMonths
│   └── durationDays
│
├── policyHolder
│   ├── person?
│   ├── organization?
│   ├── document?
│   ├── address?
│   ├── phone?
│   └── email?
│
└── insuredObject
    ├── party?
    ├── person?
    ├── organization?
    ├── document?
    ├── address?
    ├── phone?
    ├── email?
    ├── vehicle?
    ├── vehicleDocument?
    ├── vehicleOwner?
    ├── drivers[]
    ├── cargo?
    ├── carrier?
    ├── transport[]
    ├── delivery?
    ├── vessel?
    ├── consumerElectronics?
    ├── flightSegments[]
    ├── packageCode?
    ├── sumInsured?
    ├── deductibleCode?
    ├── premiumTotal?
    ├── covers[]
    └── *Attributes
```

Не все элементы присутствуют одновременно. Состав `InsuredObject` зависит от страхового продукта.

---

## 12.4. Policy

`Policy` содержит общие параметры страхового договора: идентификаторы, сведения о страховом продукте, срок страхования, даты оформления и оплаты, статус договора, а также финансовые параметры договора.

| Атрибут | Тип | Описание |
|---|---|---|
| `draftId` | string | Идентификатор черновика договора |
| `publicId` | string | Идентификатор договора в виде UUID, для доступа по ссылке|
| `policyNumber` | string | Номер страхового договора |
| `productCode` | string | Код страхового продукта |
| `productVersion` | string | Версия страхового продукта |
| `statusCode` | string | Код статуса договора |
| `waitingPeriod` | string | Период ожидания начала действия страхового покрытия |
| `policyTerm` | string | Срок страхования в формате ISO 8601 Duration, например `P1Y2M` |
| `startDate` | datetime | Дата и время начала страхования |
| `endDate` | datetime | Дата и время окончания страхования |
| `issueDate` | datetime | Дата оформления договора |
| `createDate` | datetime | Дата и время создания договора в системе |
| `paymentDate` | datetime | Дата оплаты страховой премии |
| `cancellationDate` | datetime | Дата расторжения договора |
| `premium` | number | Общая страховая премия по договору |
| `currencyCode` | string | Код валюты страхового договора |
| `installmentType` | string | Код схемы оплаты страховой премии |
| `termYears` | integer | Количество полных лет страхования |
| `termMonths` | integer | Срок страхования в месяцах, используемый для тарификации |
| `termDays` | integer | Количество дней страхования |


`policyAttributes` дополнительные аттрибуты на уровне договора необходимы для заключения договора страхования

| Атрибут | Тип | Описание |
|---|---|---|
| `previousPolicyNumber` | string | Номер предыдущего страхового договора, если договор оформляется на основании ранее заключённого договора |

---

## 12.5. Policy Holder

`PolicyHolder` — сторона договора, заключающая договор страхования и являющаяся страхователем.

В зависимости от продукта страхователем может быть физическое или юридическое лицо.

Каноническая модель:

```text
PolicyHolder
├── person?
├── organization?
├── document?
├── address?
├── phone?
└── email?
```

В канонической модели `document`, `address`, `phone` и `email` являются единичными значениями.

Если транспортная модель передаёт несколько документов, адресов или телефонов, mapping должен определить элемент, который будет использован в канонической модели.

---

## 12.6. Person

`Person` содержит данные физического лица.

| Атрибут         | Тип     | Описание                                |
| --------------- | ------- | --------------------------------------- |
| `lastName`      | string  | Фамилия                                 |
| `firstName`     | string  | Имя                                     |
| `middleName`    | string  | Отчество                                |
| `birthDate`     | date    | Дата рождения                           |
| `age`           | integer | Возраст на соответствующую дату расчёта |
| `fullName`      | string  | Полное имя для отображения и печати     |
| `birthPlace`    | string  | Место рождения                          |
| `citizenship`   | string  | Гражданство, ISO 3166-1 alpha-2         |
| `gender`        | string  | Пол                                     |
| `maritalStatus` | string  | Семейное положение                      |
| `inn`           | string  | ИНН физического лица                    |
| `snils`         | string  | СНИЛС                                   |
| `externalId`    | string  | Внешний идентификатор                   |

`age` является свойством `Person` в канонической модели.

Он не выделяется в отдельный `calculationAttributes`, поскольку возраст является бизнес-атрибутом физического лица, который может быть вычислен на основании `birthDate` и даты, относительно которой выполняется расчёт.

Например:

```text
ph_person_birthDate
ph_person_age
```

### Справочник `gender`

| Код | Значение |
| --- | -------- |
| `F` | Женский  |
| `M` | Мужской  |

### Справочник `maritalStatus`

| Код             | Значение           |
| --------------- | ------------------ |
| `SINGLE`        | Не состоит в браке |
| `MARRIED`       | Состоит в браке    |
| `DIVORCED`      | Разведён(а)        |
| `WIDOWED`       | Вдовец / вдова     |
| `UNKNOWN`       | Неизвестно         |
| `NOT_SPECIFIED` | Не указано         |

---

## 12.7. Organization

`Organization` содержит сведения о юридическом лице или иной организации.

| Атрибут                 | Тип    | Описание                      |
| ----------------------- | ------ | ----------------------------- |
| `legalForm`             | string | Организационно-правовая форма |
| `shortName`             | string | Краткое наименование          |
| `fullName`              | string | Полное наименование           |
| `countryOfRegistration` | string | Страна регистрации            |
| `inn`                   | string | ИНН                           |
| `kpp`                   | string | КПП                           |
| `ogrn`                  | string | ОГРН                          |
| `okpo`                  | string | ОКПО                          |
| `bik`                   | string | БИК                           |
| `externalId`            | string | Внешний идентификатор         |

`bik` является необязательным атрибутом, поскольку БИК относится к банковским реквизитам и может отсутствовать у организации.

`countryOfRegistration` определяет страну регистрации организации и не является отдельным универсальным признаком налогового или иного вида резидентства.

---

## 12.8. Document

`Document` содержит сведения о документе, связанном с соответствующим объектом или участником договора.

| Атрибут          | Тип     | Описание                                          |
| ---------------- | ------- | ------------------------------------------------- |
| `typeCode`       | string  | Тип документа                                     |
| `serial`         | string  | Серия документа                                   |
| `number`         | string  | Номер документа                                   |
| `dateIssue`      | date    | Дата выдачи                                       |
| `validTo`        | date    | Дата окончания действия                           |
| `whom`           | string  | Кем выдан                                         |
| `departmentCode` | string  | Код подразделения                                 |
| `countryCode`    | string  | Код страны документа                              |
| `isPrimary`      | boolean | Признак основного документа в транспортной модели |
| `externalId`     | string  | Внешний идентификатор                             |

В канонической модели `isPrimary` и транспортный `externalId` не являются частью бизнес-описания документа.

Для канонической модели выбирается конкретный `document`, соответствующий бизнес-контексту.

Для документов, удостоверяющих личность, `typeCode` должен быть сопоставлен со справочником видов документов, удостоверяющих личность, например СПДУЛ ФНС.

Для других видов документов используются соответствующие справочники платформы.

Важно разделять:

* документы, удостоверяющие личность;
* документы, подтверждающие квалификацию;
* регистрационные документы организации;
* документы транспортного средства;
* иные документы.

Не следует использовать один внешний классификатор как универсальный справочник всех типов документов.

---

## 12.9. Address

`Address` содержит структурированные сведения об адресе.

| Атрибут         | Тип    | Описание                                  |
| --------------- | ------ | ----------------------------------------- |
| `typeCode`      | string | Тип адреса                                |
| `countryCode`   | string | Код страны, ISO 3166-1 alpha-2            |
| `region`        | string | Регион, область, край, республика и т. п. |
| `city`          | string | Город или населённый пункт                |
| `street`        | string | Улица, переулок, проспект и т. п.         |
| `house`         | string | Номер дома                                |
| `building`      | string | Номер строения, корпуса и т. п.           |
| `apartment`     | string | Номер квартиры                            |
| `room`          | string | Номер комнаты                             |
| `postalCode`    | string | Почтовый индекс                           |
| `kladrCode`     | string | Код адресного объекта по КЛАДР            |
| `fiasCode`      | string | Идентификатор адресного объекта в ФИАС    |
| `garCode`       | string | Идентификатор адресного объекта в ГАР     |
| `addressLine`   | string | Адресная строка в локальном формате       |
| `addressLineEn` | string | Адресная строка на английском языке       |
| `externalId`    | string | Внешний идентификатор                     |

В канонической модели `Address` является единичным значением.

Транспортная модель может содержать несколько адресов и признак `isPrimary`. При mapping выбирается адрес, соответствующий каноническому значению.

`addressLine` предназначен для отображения и печати. Структурированные поля используются для машинной обработки.

### Справочник `typeCode`

| Код             | Значение          | Описание                                     |
| --------------- | ----------------- | -------------------------------------------- |
| `LEGAL`         | Юридический       | Юридический адрес организации                |
| `REGISTRATION`  | Адрес регистрации | Адрес регистрации физического лица           |
| `RESIDENTIAL`   | Адрес проживания  | Фактический адрес проживания                 |
| `POSTAL`        | Почтовый          | Адрес для корреспонденции                    |
| `ACTUAL`        | Фактический       | Фактический адрес организации                |
| `TEMPORARY`     | Временный         | Адрес временного пребывания                  |
| `ORIGIN`        | Отправление       | Адрес отправления                            |
| `TRANSSHIPMENT` | Перегрузка        | Адрес промежуточной перегрузки или перевалки |
| `DESTINATION`   | Назначение        | Адрес назначения                             |
| `OTHER`         | Другой            | Иной тип адреса                              |

Для транспортного маршрута значения `ORIGIN`, `TRANSSHIPMENT` и `DESTINATION` могут использоваться совместно.

---

## 12.10. Phone

В канонической модели `phone` является единичным значением.

| Атрибут | Тип    | Описание       |
| ------- | ------ | -------------- |
| `phone` | string | Номер телефона |

Например:

```text
ph_phone
```

В транспортной модели телефон может передаваться массивом:

```json
"phones": [
  {
    "typeCode": "MOBILE",
    "value": "79211112233",
    "isPrimary": true,
    "externalId": "EXT-PHONE-001"
  }
]
```

`isPrimary` используется транспортным mapping для определения значения `phone`, которое должно попасть в каноническую модель.

### Справочник `typeCode`

| Код      | Значение  |
| -------- | --------- |
| `MOBILE` | Мобильный |
| `HOME`   | Домашний  |
| `WORK`   | Рабочий   |
| `FAX`    | Факс      |
| `OTHER`  | Другой    |

---

## 12.11. Email

В канонической модели `email` является единичным значением.

| Атрибут | Тип    | Описание                |
| ------- | ------ | ----------------------- |
| `email` | string | Адрес электронной почты |

Например:

```text
ph_email
```

Транспортная модель может передавать несколько адресов:

```json
"emails": [
  {
    "typeCode": "WORK",
    "value": "test@vsk.ru",
    "isPrimary": true,
    "externalId": "EXT-EMAIL-001"
  }
]
```

### Справочник `typeCode`

| Код        | Значение |
| ---------- | -------- |
| `PERSONAL` | Личный   |
| `WORK`     | Рабочий  |
| `OTHER`    | Другой   |

---

## 12.12. Insured Object

`InsuredObject` описывает объект страхования и связанные с ним параметры.

В зависимости от продукта объектом страхования может быть:

* физическое лицо;
* транспортное средство;
* груз;
* имущество;
* электронное устройство;
* путешествие;
* иной объект.

Общая структура:

```text
InsuredObject
├── person?
├── organization?
├── document?
├── address?
├── phone?
├── email?
├── vehicle?
├── vehicleDocument?
├── vehicleOwner?
├── drivers[]
├── cargo?
├── carrier?
├── transport[]
├── delivery?
├── vessel?
├── consumerElectronics?
├── flightSegments[]
├── packageCode?
├── sumInsured?
├── deductibleCode?
├── premiumTotal?
├── covers[]
├── cascoAttributes?
├── accidentAttributes?
├── medicalAttributes?
├── cargoAttributes?
└── ...future *Attributes
```

Состав конкретного `InsuredObject` определяется продуктом и его версией.

---

## 12.13. Party

`Party` в канонической модели представляет сторону или участника страхового контекста.

При этом каноническая модель не содержит транспортных ссылок:

```text
partyId
masterPartyId
```

Эти поля относятся к транспортному протоколу и обрабатываются до формирования канонической модели.

Если транспорт содержит ссылку:

```json
"party": {
  "partyId": "CP-010",
  "masterPartyId": "PARTY-010"
}
```

она должна быть разрешена до mapping в полный объект `Party`.

После разрешения в каноническую модель передаются непосредственно бизнес-данные:

```text
Party
├── person / organization
├── document
├── address
├── phone
└── email
```

`partyId` и `masterPartyId` не должны становиться частью формульного пространства канонической модели.

---

## 12.14. packageCode, страховая сумма, премия и франшиза

### 12.14.1. packageCode

`packageCode` определяет выбранный пакет страхования.

Пакет является частью конфигурации конкретной версии страхового продукта.

Он может определять:

* набор покрытий;
* набор рисков;
* доступные опции;
* тариф;
* лимиты;
* правила андеррайтинга;
* обязательность дополнительных данных;
* печатные формы и документы.

В контракте передаётся код:

```text
io_packageCode
```

а не копия конфигурации пакета.

Например:

```json
"packageCode": "21"
```

Изменение конфигурации опубликованного продукта не должно изменять уже оформленный договор. Для этого используется версия продукта, с которой был оформлен договор.

---

### 12.14.2. sumInsured

`sumInsured` на уровне `InsuredObject` представляет общую страховую сумму или общий лимит ответственности объекта.

```text
io_sumInsured
```

Например:

```json
"sumInsured": 2627469
```

Отдельное покрытие также может иметь собственную страховую сумму:

```text
covers[].sumInsured
```

Таким образом, необходимо различать:

* общую страховую сумму объекта;
* страховую сумму или лимит конкретного покрытия.

---

### 12.14.3. premiumTotal

`premiumTotal` является результатом расчёта.

```text
io_premiumTotal
```

Он представляет общую страховую премию по объекту.

Если премия рассчитывается по отдельным покрытиям:

```text
premiumTotal = Σ covers[].premium
```

`premiumTotal` не является самостоятельным тарифным параметром.

---

### 12.14.4. deductibleCode

Франшиза задаётся кодом:

```text
deductibleCode
```

Использование отдельного объекта `deductible` не требуется.

Код франшизы связывает контракт с соответствующей конфигурацией продукта.

На уровне `InsuredObject`:

```text
io_deductibleCode
```

На уровне покрытия:

```text
covers[].deductibleCode
```

Размер, тип и правила применения франшизы определяются конфигурацией продукта по соответствующему коду.

---

### 12.14.5. Наследование deductibleCode

Для покрытия действует правило:

```text
Coverage.deductibleCode != null
    → используется deductibleCode покрытия

Coverage.deductibleCode == null
    → используется InsuredObject.deductibleCode
```

Таким образом, покрытие может переопределить общую франшизу объекта.

---

### 12.14.6. Параметры покрытия

Каждое покрытие относится к конфигурации конкретной версии продукта.

Покрытие может определять:

* страховую сумму;
* набор рисков;
* выбранную опцию;
* франшизу;
* страховую премию.

---

### 12.14.7. covers

`covers[]` является частью `InsuredObject`.

```text
InsuredObject
└── covers[]
    ├── coverCode
    ├── option
    ├── sumInsured
    ├── risks[]
    ├── deductibleCode?
    └── premium
```

| Атрибут          | Тип      | Описание                                              |
| ---------------- | -------- | ----------------------------------------------------- |
| `coverCode`      | string   | Код страхового покрытия                               |
| `option`         | string   | Код выбранной опции покрытия                          |
| `sumInsured`     | number   | Страховая сумма или лимит ответственности по покрытию |
| `risks`          | string[] | Коды страховых рисков                                 |
| `deductibleCode` | string   | Код франшизы покрытия                                 |
| `premium`        | number   | Страховая премия по покрытию                          |

`risks` является простым массивом кодов:

```json
{
  "coverCode": "CASCO_DAMAGE",
  "risks": [
    "ACCIDENT",
    "THEFT",
    "FIRE"
  ]
}
```

Отдельный объект `Risk` для данной модели не требуется.

---

## 12.15. Vehicle

`Vehicle` используется для транспортных продуктов.

| Атрибут               | Тип     | Описание                         |
| --------------------- | ------- | -------------------------------- |
| `vin`                 | string  | VIN                              |
| `bodyNumber`          | string  | Номер кузова                     |
| `chassisNumber`       | string  | Номер шасси                      |
| `usedSince`           | date    | Дата начала эксплуатации         |
| `mileage`             | number  | Пробег                           |
| `cost`                | number  | Стоимость транспортного средства |
| `manufactureDate `    | date    | Дата выпуска                     |
| `isRegistered`        | boolean | Признак регистрации   |
| `categoryCode`        | string  | Категория транспортного средства |
| `typeCode`            | string  | Тип транспортного средства       |

### Vehicle Model

| Атрибут          | Тип    | Описание            |
| ---------------- | ------ | ------------------- |
| `brand`          | string | Марка               |
| `model`          | string | Модель              |
| `horsePower`     | number | Мощность            |
| `engineTypeCode` | string | Тип двигателя       |
| `engineVolume`   | number | Объём двигателя     |
| `doors`          | number | Количество дверей   |
| `bodyTypeCode`   | string | Тип кузова          |
| `gearTypeCode`   | string | Тип коробки передач |

---

## 12.16. Vehicle Document

`VehicleDocument` содержит регистрационные сведения транспортного средства.

| Атрибут       | Тип    | Описание      |
| ------------- | ------ | ------------- |
| `typeCode`    | string | Тип документа |
| `serial`      | string | Серия         |
| `number`      | string | Номер         |
| `dateIssue`   | date   | Дата выдачи   |
| `whom`        | string | Кем выдан     |
| `countryCode` | string | Страна выдачи |

В зависимости от продукта может использоваться, например, электронный паспорт транспортного средства или иной регистрационный документ.

---

## 12.17. Vehicle Owner

`vehicleOwner` представляет владельца транспортного средства.

Владелец может быть физическим или юридическим лицом.

Структура соответствует общей модели Party:

```text
VehicleOwner
├── person?
├── organization?
├── document?
├── address?
├── phone?
└── email?
```

Транспортные ссылки `partyId` и `masterPartyId` обрабатываются до формирования канонической модели.

---

## 12.18. Drivers

`drivers[]` представляет список водителей транспортного средства.

В отличие от `phone`, `email`, `document` и `address`, множественность водителей является бизнес-свойством модели.

```text
InsuredObject
└── drivers[]
    └── Party
```

Для каждого водителя могут передаваться:

* персональные данные;
* документ;
* водительское удостоверение;
* контактные данные;
* иные атрибуты, необходимые продукту.

---

## 12.19. Cargo

`Cargo` используется для страхования грузов.

Он описывает страхуемый груз и его основные характеристики.

Конкретный набор атрибутов зависит от продукта и конфигурации страхования груза.

Груз может быть связан с:

```text
Cargo
├── carrier
├── transport[]
└── delivery
```

При этом `delivery` является самостоятельным элементом `InsuredObject`, поскольку информация о маршруте может использоваться не только для грузового страхования.

---

## 12.20. Carrier

`carrier` представляет перевозчика.

Перевозчик является `Party`:

```text
Carrier
├── person?
└── organization?
```

В большинстве коммерческих перевозок перевозчик представлен организацией.

---

## 12.21. Transport

`transport[]` представляет последовательность транспортных средств или способов перевозки.

Массив необходим для мультимодальных перевозок и случаев перегрузки.

Например:

```json
"transport": [
  {
    "typeCode": "ROAD",
    "vehicle": {}
  },
  {
    "typeCode": "SEA",
    "vessel": {}
  },
  {
    "typeCode": "ROAD",
    "vehicle": {}
  }
]
```

Тип транспорта:

| Код     | Значение        |
| ------- | --------------- |
| `ROAD`  | Автомобильный   |
| `SEA`   | Морской         |
| `RAIL`  | Железнодорожный |
| `AIR`   | Воздушный       |
| `OTHER` | Другой          |

Конкретный состав справочника может расширяться.

---

## 12.22. Vessel

`Vessel` используется для морского или речного транспорта.

| Атрибут        | Тип     | Описание         |
| -------------- | ------- | ---------------- |
| `name`         | string  | Название судна   |
| `imo`          | string  | IMO-номер        |
| `flagCountry`  | string  | Страна флага     |
| `typeCode`     | string  | Тип судна        |
| `year`         | integer | Год постройки    |
| `callSign`     | string  | Позывной         |
| `registryPort` | string  | Порт регистрации |
| `tonnage`      | number  | Тоннаж           |
| `deadweight`   | number  | Дедвейт          |
| `owner`        | Party   | Владелец         |
| `operator`     | Party   | Оператор         |

---

## 12.23. Delivery

`delivery` содержит информацию о маршруте или условиях доставки.

```text
Delivery
├── origin
├── transshipment[]
└── destination
```

Для маршрута могут использоваться адреса:

```text
ORIGIN
TRANSSHIPMENT
DESTINATION
```

Промежуточных точек перегрузки может быть несколько.

В транспортном JSON это может быть представлено массивом адресов:

```json
"addresses": [
  {
    "typeCode": "ORIGIN"
  },
  {
    "typeCode": "TRANSSHIPMENT"
  },
  {
    "typeCode": "TRANSSHIPMENT"
  },
  {
    "typeCode": "DESTINATION"
  }
]
```

Mapping преобразует их в соответствующие элементы канонического `Delivery`.

---

## 12.24. Consumer Electronics

`consumerElectronics` представляет бытовую или потребительскую электронную технику как объект страхования.

Он является базовым объектом модели, а не `*Attributes`-расширением.

Конкретный набор характеристик определяется соответствующим продуктом.

---

## 12.25. Flight Segments

Для страхования пассажира и путешествий перелёт может состоять из нескольких сегментов.

Поэтому `flightSegments[]` является массивом в канонической модели.

```text
InsuredObject
└── flightSegments[]
```

| Атрибут             | Тип      | Описание                 |
| ------------------- | -------- | ------------------------ |
| `ticketPrice`       | number   | Стоимость билета         |
| `currencyCode`      | string   | Валюта стоимости         |
| `departureAirport`  | string   | Аэропорт отправления     |
| `arrivalAirport`    | string   | Аэропорт прибытия        |
| `departureDateTime` | datetime | Дата и время отправления |
| `arrivalDateTime`   | datetime | Дата и время прибытия    |
| `airline`           | string   | Авиакомпания             |

Каждый элемент представляет отдельный сегмент путешествия.

---

## 12.26. Специализированные атрибуты страхования

Базовая модель `InsuredObject` содержит общие бизнес-объекты.

Специфические для конкретного вида страхования параметры представлены отдельными объектами `*Attributes`.

Общий принцип:

```text
InsuredObject
├── common data
├── common objects
├── cascoAttributes?
├── accidentAttributes?
├── medicalAttributes?
├── cargoAttributes?
└── future *Attributes
```

Отдельный универсальный контейнер:

```text
programAttributes
```

не используется.

Новый вид страхования добавляет собственный именованный объект:

```text
propertyAttributes
petAttributes
travelAttributes
...
```

Такой подход позволяет расширять модель без изменения семантики общих объектов.

---

## 12.27. CascoAttributes

`cascoAttributes` содержит параметры, специфичные для каско.

| Атрибут             | Тип     | Описание                       |
| ------------------- | ------- | ------------------------------ |
| `coverageTerritory` | string  | Территория страхового покрытия |
| `isAutostart`       | boolean | Признак наличия автозапуска    |
| `purpose`           | string  | Код цели использования         |
| `usingType`         | string  | Код типа использования         |

Пример:

```json
"cascoAttributes": {
  "coverageTerritory": "RU",
  "isAutostart": false,
  "purpose": "3",
  "usingType": "4"
}
```

---

## 12.28. AccidentAttributes

`accidentAttributes` содержит параметры, специфичные для страхования от несчастных случаев.

Для такого продукта `insuredObject` может представлять непосредственно застрахованное физическое лицо.

Концептуально:

```text
InsuredObject
├── person
├── document
├── address
├── phone
├── email
└── accidentAttributes
```

Отдельный объект `insuredPerson` не требуется.

---

## 12.29. MedicalAttributes

`medicalAttributes` содержит параметры, специфичные для медицинского страхования.

Застрахованное лицо также может быть представлено непосредственно через `Person` внутри `InsuredObject`.

```text
InsuredObject
├── person
├── document
├── address
├── phone
├── email
└── medicalAttributes
```

---

## 12.30. CargoAttributes

`cargoAttributes` содержит параметры, специфичные для конкретного продукта страхования груза.

Он является специализированным расширением, а не универсальным контейнером для произвольных параметров.

Общие объекты:

```text
cargo
carrier
transport[]
delivery
```

остаются самостоятельными элементами `InsuredObject`.

---

## 12.31. Типовые варианты страховых продуктов

Одна и та же каноническая модель должна поддерживать различные типы страхования.

### Каско

```text
InsuredObject
├── vehicle
├── vehicleDocument
├── vehicleOwner
├── drivers[]
├── cascoAttributes
├── packageCode
├── sumInsured
├── deductibleCode
└── covers[]
```

### Несчастный случай

```text
InsuredObject
├── person
├── document
├── address
├── phone
├── email
├── accidentAttributes
└── covers[]
```

### Медицинское страхование

```text
InsuredObject
├── person
├── document
├── address
├── phone
├── email
├── medicalAttributes
└── covers[]
```

### Страхование груза

```text
InsuredObject
├── cargo
├── carrier
├── transport[]
├── delivery
├── cargoAttributes
└── covers[]
```

### Страхование путешествия / авиаперелёта

```text
InsuredObject
├── person
├── flightSegments[]
└── covers[]
```

Эти варианты являются примерами использования общей модели. Конкретный набор обязательных атрибутов определяется конфигурацией продукта и его версии.

---

## 12.32. Дефолтная транспортная модель

Дефолтная транспортная модель предназначена для внешнего API и обмена данными с каналами продаж.

Она может быть более подробной и менее нормализованной, чем каноническая модель.

Основные особенности:

* допускает массивы там, где каноническая модель содержит единичное значение;
* содержит transport metadata;
* может содержать ссылки на Master Data;
* может содержать внешние идентификаторы;
* может быть адаптирована под требования внешнего API.

Дефолтная транспортная модель не является канонической моделью бизнеса.

---

## 12.33. Transport metadata

К транспортным метаданным относятся:

```text
partyId
masterPartyId
isPrimary
externalId
```

Они используются для передачи и разрешения данных, но не являются частью канонической семантики страхового контракта.

### partyId

`partyId` идентифицирует Party в транспортном контексте.

### masterPartyId

`masterPartyId` указывает на источник Master Data, из которого должны быть получены данные Party.

Если `masterPartyId` заполнен, перед mapping ссылка должна быть разрешена в соответствующий объект Master Data.

После разрешения в каноническую модель передаются сами бизнес-данные.

Каноническая модель не должна выполнять динамическое повторное разрешение `masterPartyId`.

Для уже созданного договора данные являются snapshot.

---

## 12.34. Транспортные массивы

Транспортный протокол может использовать массивы для сущностей, которые в канонической модели представлены одним значением.

Например:

```text
Transport
└── policyHolder
    ├── documents[]
    ├── addresses[]
    ├── phones[]
    └── emails[]
```

Каноническая модель:

```text
PolicyHolder
├── document
├── address
├── phone
└── email
```

Такое различие позволяет транспортному API принимать несколько вариантов данных, не усложняя внутреннюю модель.

---

## 12.35. isPrimary

`isPrimary` является транспортным атрибутом.

Он используется, когда транспортная модель содержит несколько экземпляров объекта, а канонической модели требуется одно значение.

Например:

```json
"phones": [
  {
    "typeCode": "MOBILE",
    "value": "79211112233",
    "isPrimary": true
  },
  {
    "typeCode": "WORK",
    "value": "74951234567",
    "isPrimary": false
  }
]
```

Mapping выбирает:

```text
phone = "79211112233"
```

`isPrimary` не является частью канонического атрибута `phone`.

Аналогично механизм может использоваться для:

* документов;
* адресов;
* телефонов;
* email.

Не следует автоматически добавлять `isPrimary` ко всем массивам.

Например, `drivers[]`, `transport[]` и `flightSegments[]` являются множественными бизнес-объектами, а не набором альтернатив одного значения.

---

## 12.36. externalId

`externalId` используется транспортным протоколом для связи передаваемого объекта с внешней системой.

Он может присутствовать, например, у:

* Party;
* Document;
* Address;
* Phone;
* Email.

`externalId` не является формульным идентификатором канонической модели.

Если внешний идентификатор необходим для интеграционного процесса, он должен сохраняться в транспортном или интеграционном контексте.

---

## 12.37. Mapping транспортной модели

Mapping является частью описания транспортной модели.

Его задача — преобразовать входные данные транспортного протокола в каноническую модель.

Общий процесс:

```text
Transport JSON
      ↓
Resolve transport references
      ↓
Select required elements
      ↓
Transform values
      ↓
Canonical Model
```

Например:

```text
policyHolder.phones[]
        ↓
isPrimary = true
        ↓
policyHolder.phone
```

или:

```text
policyHolder.party.masterPartyId
        ↓
Master Data lookup
        ↓
full Party
        ↓
canonical PolicyHolder
```

---

## 12.38. JSONPath в mapping

Для описания соответствия транспортных данных канонической модели используется JSONPath.

Например:

```text
Transport JSONPath
$.policyHolder.person.birthDate
        ↓
Canonical code
ph_person_birthDate
```

Другой пример:

```text
$.policyHolder.phones[?(@.isPrimary == true)].value
        ↓
ph_phone
```

Для документов:

```text
$.policyHolder.documents[?(@.isPrimary == true)]
        ↓
ph_document
```

Таким образом, mapping связывает:

```text
JSONPath
    ↓
Canonical Code
```

а не:

```text
JSONPath
    ↓
Formula
```

Формулы работают только с каноническими кодами.

---

## 12.39. Пример mapping

Для транспортной модели:

```json
{
  "policyHolder": {
    "party": {
      "partyId": "CP-010",
      "masterPartyId": "PARTY-010"
    },
    "person": {
      "firstName": "Иван",
      "lastName": "Иванов",
      "birthDate": "1990-01-10"
    },
    "documents": [
      {
        "typeCode": "PASSPORT",
        "number": "123456",
        "isPrimary": true
      }
    ],
    "phones": [
      {
        "typeCode": "MOBILE",
        "value": "79211112233",
        "isPrimary": true
      }
    ],
    "emails": [
      {
        "typeCode": "WORK",
        "value": "test@example.com",
        "isPrimary": true
      }
    ]
  }
}
```

mapping может выглядеть концептуально следующим образом:

| Transport JSONPath                            | Canonical code        | Правило                   |
| --------------------------------------------- | --------------------- | ------------------------- |
| `$.policyHolder.person.firstName`             | `ph_person_firstName` | Прямое копирование        |
| `$.policyHolder.person.lastName`              | `ph_person_lastName`  | Прямое копирование        |
| `$.policyHolder.person.birthDate`             | `ph_person_birthDate` | Прямое копирование        |
| `$.policyHolder.documents[?(@.isPrimary)].*`  | `ph_document`         | Выбор основного документа |
| `$.policyHolder.phones[?(@.isPrimary)].value` | `ph_phone`            | Выбор основного телефона  |
| `$.policyHolder.emails[?(@.isPrimary)].value` | `ph_email`            | Выбор основного email     |

До выполнения mapping:

```text
masterPartyId
      ↓
Master Data
      ↓
Party data
```

После разрешения ссылка не требуется для расчётной модели.

---

## 12.40. Канонические коды и формулы

Канонические коды используются в формулах как стабильные ссылки на бизнес-атрибуты.

Например:

```text
ph_person_age
ph_person_birthDate
pl_durationYears
io_sumInsured
io_vehicle_vin
```

Формула не должна зависеть от JSONPath транспортного API.

Например, вместо:

```text
$.policyHolder.person.age > 25
```

используется:

```text
ph_person_age > 25
```

Преимущество такого подхода состоит в том, что транспортная модель может изменяться без необходимости изменения формул.

Например, следующие транспортные модели могут приводить к одному каноническому значению:

```text
Transport v1
    ↓
ph_person_age

Transport v2
    ↓
ph_person_age

Internal import
    ↓
ph_person_age
```

---

## 12.41. Snapshot и Master Data

Если транспортная модель содержит ссылку на Master Data, она используется для первоначального получения данных.

Например:

```text
masterPartyId
      ↓
Master Party
      ↓
Transport object
      ↓
Canonical model
      ↓
Quote / Policy
```

После формирования договора данные должны рассматриваться как snapshot договора.

Изменение Master Data не должно автоматически изменять ранее оформленный договор.

Поэтому:

```text
Master Data
```

и

```text
Policy Snapshot
```

являются разными понятиями.

`masterPartyId` является указателем на источник данных, а не механизмом runtime-наследования.

---

## 12.42. Quote и Policy

Если входные бизнес-данные для предварительного расчёта и последующего оформления договора совпадают, нет необходимости создавать две разные модели входного контракта только из-за различия операций.

В этом случае может использоваться общий входной объект:

```text
InsuranceContractRequest
```

Он может использоваться для:

```text
POST /quotes
POST /policies
```

При этом Quote и Policy остаются разными ресурсами и имеют разный lifecycle.

Различие находится на уровне процесса и результата операции, а не обязательно на уровне входной модели.

---

## 12.43. Пример канонического контракта

Концептуально канонический контракт может выглядеть следующим образом:

```json
{
  "policy": {
    "productCode": "FINAUTO_HELP",
    "startDate": "2026-08-19T00:00:00+03:00",
    "endDate": "2027-08-19T00:00:00+03:00",
    "issueDate": "2026-08-19T00:00:00+03:00",
    "currencyCode": "RUR",
    "installmentType": "13",
    "durationYears": 1,
    "durationMonths": 0,
    "durationDays": 0
  },
  "policyHolder": {
    "organization": {
      "countryOfRegistration": "RU",
      "inn": "7705757890",
      "fullName": "ОБЩЕСТВО С ОГРАНИЧЕННОЙ ОТВЕТСТВЕННОСТЬЮ \"ФЛИТ АВТОЛИЗИНГ\"",
      "legalForm": "ОБЩЕСТВО С ОГРАНИЧЕННОСТЬЮ ОТВЕТСТВЕННОСТЬЮ",
      "kpp": "770901001",
      "ogrn": "1067757802793"
    },
    "document": {
      "typeCode": "SGR",
      "serial": "77",
      "number": "009500051",
      "dateIssue": "2006-10-11"
    },
    "address": {
      "typeCode": "LEGAL",
      "countryCode": "RU",
      "city": "Москва",
      "street": "пер Малый Дровяной",
      "house": "3",
      "building": "1",
      "postalCode": "109004"
    },
    "phone": "79211112233",
    "email": "test@vsk.ru"
  },
  "insuredObject": {
    "vehicle": {
      "vin": "5J8TB18548A064633",
      "bodyNumber": "555555",
      "chassisNumber": "666666",
      "usedSince": "2024-12-05",
      "mileage": 10,
      "cost": 2627469,
      "yearIssue": "2024-01-01",
      "isNotRegistered": false,
      "vehicleCategoryCode": "B",
      "vehicleTypeCode": "Легковые автомобили"
    },
    "vehicleDocument": {
      "typeCode": "VEHICLE_PASSPORT_E",
      "number": "164301376249725",
      "dateIssue": "2024-10-31",
      "whom": "Производитель",
      "countryCode": "RU"
    },
    "vehicleOwner": {
      "organization": {
        "countryOfRegistration": "RU",
        "inn": "7705757890",
        "fullName": "ОБЩЕСТВО С ОГРАНИЧЕННОЙ ОТВЕТСТВЕННОСТЬЮ \"ФЛИТ АВТОЛИЗИНГ\"",
        "legalForm": "ОБЩЕСТВО С ОГРАНИЧЕННОЙ ОТВЕТСТВЕННОСТЬЮ",
        "kpp": "770901001",
        "ogrn": "1067757802793"
      },
      "phone": "79211112233",
      "email": "test@vsk.ru",
      "document": {
        "typeCode": "LEGAL_ENTITY_REGISTER_RECORD",
        "serial": "77",
        "number": "009500051",
        "dateIssue": "2006-10-11"
      },
      "address": {
        "typeCode": "LEGAL",
        "countryCode": "RU",
        "city": "Москва",
        "street": "пер Малый Дровяной",
        "house": "3",
        "building": "1",
        "postalCode": "109004"
      }
    },
    "cascoAttributes": {
      "coverageTerritory": "RU",
      "isAutostart": false,
      "purpose": "3",
      "usingType": "4"
    },
    "packageCode": "21",
    "sumInsured": 2627469,
    "deductibleCode": "STANDARD",
    "covers": []
  }
}
```

Этот пример показывает именно каноническую модель. В ней отсутствуют:

```text
partyId
masterPartyId
isPrimary
```

поскольку эти значения относятся к транспортному уровню.

---

## 12.44. Разделение ответственности моделей

Архитектурно модели разделяются следующим образом:

```text
                    ┌─────────────────────────┐
                    │   External Transport    │
                    │                         │
                    │ arrays                  │
                    │ partyId                 │
                    │ masterPartyId            │
                    │ isPrimary                │
                    │ externalId               │
                    └────────────┬────────────┘
                                 │
                              Mapping
                                 │
                                 ↓
                    ┌─────────────────────────┐
                    │    Canonical Model      │
                    │                         │
                    │ business semantics       │
                    │ unique codes             │
                    │ normalized values        │
                    └────────────┬────────────┘
                                 │
                 ┌───────────────┼───────────────┐
                 ↓               ↓               ↓
             Calculator        Rules           Policy
```

Таким образом:

* **transport model** отвечает за обмен;
* **mapping** отвечает за преобразование;
* **canonical model** отвечает за бизнес-семантику;
* **calculator** и **rules** работают с canonical codes;
* **policy** хранит результат применения бизнес-модели.

---

## 12.45. Принципы расширения модели

При добавлении нового страхового продукта сначала определяется, можно ли выразить его через существующие элементы канонической модели.

Если существующих элементов недостаточно, применяются следующие правила.

### Новая общая сущность

Если объект имеет самостоятельный бизнес-смысл и может использоваться несколькими продуктами, он добавляется в базовую модель.

Например:

```text
vehicle
cargo
transport
delivery
flightSegments
consumerElectronics
```

### Специфичный набор параметров продукта

Если параметры относятся только к конкретному виду страхования, используется отдельное расширение:

```text
cascoAttributes
accidentAttributes
medicalAttributes
cargoAttributes
```

### Новое страховое направление

Для нового вида страхования добавляется новый именованный объект:

```text
propertyAttributes
petAttributes
travelAttributes
...
```

Универсальный контейнер `programAttributes` не используется.

---

## 12.46. Каноническая модель как source of truth

Для бизнес-семантики страхового контракта source of truth является каноническая модель.

Транспортный API может изменяться независимо от неё.

Например:

```text
Transport v1 ──┐
               ├──→ Canonical Model
Transport v2 ──┤
               │
Internal API ──┘
```

Это позволяет нескольким внешним протоколам использовать одну бизнес-модель.

При этом транспортные версии могут развиваться независимо:

```text
Canonical Model
      ↑
      │
 ┌────┴─────┐
 │          │
v1         v2
Transport  Transport
```

В текущем разделе описывается **дефолтная транспортная модель и её mapping**.

Если в дальнейшем появится новый транспортный контракт с существенно отличающейся структурой или правилами обмена, он должен быть описан отдельным разделом/главой **«Транспортная модель v2»**, не изменяя семантику канонической модели.

---

## 12.47. Итоговая модель

Итоговое разделение ответственности:

```text
                    INSURANCE CONTRACT
                           │
             ┌─────────────┴─────────────┐
             │                           │
             ↓                           ↓
      Canonical Model             Transport Model
             │                           │
             │                      API / Integration
             │                           │
             │                       Mapping
             │                           │
             └─────────────┬─────────────┘
                           ↓
                    Business Processing
                           │
                 ┌─────────┼─────────┐
                 ↓         ↓         ↓
             Calculator  Rules     Policy
```

Ключевой принцип модели:

> **Каноническая модель описывает бизнес-смысл страхового контракта. Транспортная модель описывает способ передачи этого контракта. Mapping связывает транспортные данные с каноническими кодами.**

Поэтому изменение JSON-структуры внешнего API не должно само по себе приводить к изменению формул, правил и бизнес-семантики страхового договора.

---

# 13. Схема договора → продуктовая группа → продукт

Глава описывает, как словарь полей договора живёт на трёх уровнях и как новые атрибуты попадают из схемы тенанта в LOB и версии продуктов.

## 13.1. Три уровня словаря

```text
Tenant schema (mt_attribute_def)
        │  addAttribute
        │  → append в LOB (isDeleted=true)
        │  → addVar в DEV-продукты LOB
        ▼
LOB.mpVars          (снимок + overrides)
        │  create product / new DEV from LOB
        ▼
ProductVersion.vars (снимок; правки только DEV)
```

| Уровень | Хранение | Роль |
|---------|----------|------|
| **Схема** | `mt_attribute_def`, UI contract-schema | Канон атрибутов тенанта (`document_id`, напр. `INSURANCE_CONTRACT`) |
| **LOB** | JSON `pt_lobs.lob` → `mpVars` | Состав полей группы; value/list; скрытие (`isDeleted`) |
| **Продукт** | JSON версии → `vars` | Словарь для VariableContext, калькулятора, CEL, UI |

Между уровнями **нет live-ссылки**: продукт не подтягивает изменения схемы автоматически при каждом save LOB. Новые поля схемы попадают в LOB/продукты каскадом при `addAttribute`; новая DEV-версия собирает словарь из текущего LOB.

Колонки `mt_attribute_def` (после V9–V12): `var_code`, `var_name`, `var_path`, `var_ord`, `var_type`, `var_data_type`, `var_value`, `var_list`, `is_system` (+ дерево `parent_id`). Поля `code` / `name` / `var_cdm` / `var_cardinality` удалены.

## 13.2. Каскад добавления атрибута (as-is)

1. Админ создаёт атрибут в схеме: `SchemaService.addAttribute`.
2. После сохранения: `LobService.appendSchemaAttributeAsDeleted` — во все активные LOB тенанта узел с `isDeleted = true` (по умолчанию скрыт в группе).
3. Для DEV-версий продуктов этих LOB: `ProductService.addVar` (сервисный метод; **HTTP POST addVar у продукта снят**).

Добавление «с нуля» только через схему. LOB и продукт не экспонируют API создания произвольных schema-vars.

## 13.3. Что можно менять на каждом уровне

| Уровень | Добавление узлов схемы | Правка полей |
|---------|------------------------|--------------|
| **Схема (tenant)** | Да — полный CRUD атрибута | Все метаданные: code, name, path, type, list, … |
| **LOB** | Нет (только каскад из схемы) | Для schema-vars: **value, list, isDeleted** (и UI-ограничения). TEXT/MAGIC и др. — отдельные сущности в том же `mpVars` (as-is) |
| **Продукт DEV** | Нет с API; каскад/`addVar` из сервиса | **varValue, varList, isDeleted, isTarifFactor, isOptional** |
| **Продукт PROD** | Нет | Конфигурация не обновляется через manage-API версии |

Целевая модель TEXT-шаблонов (отдельный каталог tenant → LOB → snapshot в продукте) — см. §14; as-is TEXT часто лежат в `mpVars` с `varType = TEXT`.

## 13.4. Создание и обновление DEV-версии

При создании продукта / новой DEV:

- словарь строится из **LOB.mpVars**;
- если есть предыдущая PROD — для совпадающих `varCode` переносятся продуктовые флаги (`isDeleted`, `isTarifFactor`, `isOptional`, `varValue`);
- коды, которых не было в PROD, могут прийти с `isDeleted = true` (новое из LOB — выключено, пока не включат в DEV).

Так версия **фиксирует** набор на момент сборки и не портится случайными правками тенант-схемы.

## 13.5. UI

| Экран | Действия |
|-------|----------|
| Contract schema | Дерево схемы; add/edit/delete атрибутов; LLM-ассистент (ниже) |
| LOB edit | Дерево схемы-проекции: edit value/list; restore/hide; без «+» дочерних schema-узлов |
| Product (DEV) | Дерево vars: value/list/флаги; без add schema-var с UI API |

Пример расширения схемы: миграция `V13__attribute_def_vehicle.sql` (Vehicle / Model / Document под `insuredObject`).

### 13.5.1. LLM-ассистент схемы (as-is)

На экране **contract-schema**: текст на естественном языке → preview списка атрибутов → Apply.

- API: `POST /api/v1/{tenant}/admin/schema/{contractCode}/llm/assist` (`taskType = SCHEMA`).
- Контекст модели — текущее дерево `mt_attribute_def` (без записи в БД).
- Apply на UI: последовательные `POST …/attributes` (`SchemaService.addAttribute`) → каскад в LOB (`isDeleted=true`) и DEV-продукты.
- Без auto-commit: человек подтверждает черновик. LOB enable / product flags — вне MVP.

Пример запроса: «добавь марку, модель и VIN для объекта страхования авто».

---

# 14. Настройка продукта: каталог рычагов

Кастомизация продукта **не меняет** Java-каркас `StdPolicy` / оркестратор. Она наполняет открытый слой и правила вокруг него.

## 14.1. Каркас vs открытый слой

```text
Каркас (платформа)                 Открытый слой (продукт / LOB)
─────────────────────────────     ─────────────────────────────
даты, премия, номер, статус       policyHolder.* / IO bags
insurer, commission shape         набор PvVar / JsonPath
insuredObjects[0] + covers[]      CEL, validators, calculator
installments, options             TEXT, пакеты, периоды дат
```

**Жёсткие ограничения (as-is):** ровно один `insuredObject`; JsonPath покрытий вида `insuredObjects[0].…`; system-bound vars нельзя писать через произвольный `putVar` (только typed setters).

System-bound (фрагмент): `pl_premium`, `pl_policyNumber`, `pl_startDate`, `pl_endDate`, `pl_issueDate`, `pl_statusCode`, `io_packageCode`, …

## 14.2. Версия продукта (`ProductVersionModel`)

```text
ProductVersion
├── code, name, lob, insCompanyId, versionNo, versionStatus
├── phType / ioType
├── waitingPeriod / policyTerm          PeriodRule
├── vars[]                              PvVar
├── packages[]
│     ├── code, name
│     ├── covers[] (deductibles, limits, mandatory, terms)
│     ├── calculatorId
│     └── files[]                       печатные формы
├── quoteValidator[] / saveValidator[]
├── numberGenerator
└── (CEL rules в pt_rules, scope PRODUCT/…)
```

## 14.3. Словарь `product.vars`

Единый каталог для материализации JSON → VariableContext, калькулятора, CEL, digests/ПФ, UI.

| Поле | Смысл |
|------|--------|
| `varCode` | Уникальный код |
| `varName` | Подпись |
| `varPath` | JsonPath к wire JSON |
| `varType` | `IN`, `MAGIC`, `CONST`, `VAR`, `OBJECT`, `TEXT`, `COEFFICIENT`, `CALC`, … |
| `varDataType` | `STRING`, `NUMBER`, `OBJECT` |
| `varValue` / `varList` | Значение / справочник |
| `isSystem` / `isDeleted` / `isTarifFactor` / `isOptional` | Флаги |
| `parent_id` | Дерево |

`IN` — из входного JSON; `MAGIC` — вычисляемые (возраст, срок); `TEXT` — шаблоны `{{varCode}}`; `OBJECT` — группировка.

## 14.4. Периоды дат

Формат периодов — ISO-8601. В продукте:

- **waitingPeriod** — правило для `startDate` относительно продажи/оплаты: `RANGE` (напр. `P0D-P30D`), `LIST` (напр. `P1D,P14D`), иные правила по мере развития.
- **policyTerm** — правило для `endDate` / срока (RANGE или LIST).

`issueDate` несёт таймзону продажи; даты периода договора интерпретируются в этой зоне.

## 14.5. Пакеты и покрытия

Пакет (`packages[]`): код, имя, список covers, `calculatorId`, файлы ПФ.

Покрытие: `code`, обязательность, waiting/coverage term, франшизы (`deductibles[]`), лимиты, связь с vars `co_*_sumInsured` / `co_*_premium`.

На договоре: `insuredObjects[0].packageCode` + `covers[]` с `sumInsured` / `premium` / `deductibleCode` (см. §12.14).

## 14.6. Валидаторы продукта (не CEL)

Списки `quoteValidator` / `saveValidator`. Типы (as-is): `NOT_NULL`, сравнения, `MATCHES_REGEX`, `IN_LIST`, `RANGE`, форматы (`EMAIL`, `PHONE*`, `INN`, …).

Декларативные попарные проверки; без произвольных выражений.

## 14.7. CEL (`pt_rules`)

Выражения над vars. Семантика: **`true` = pass**.

| RuleType | В quote/save (as-is) |
|----------|----------------------|
| `PRE_QUOTE_VALIDATION` | до расчёта (quote и save) |
| `POST_QUOTE_VALIDATION` | после расчёта, hard-fail |
| `PRE_SAVE_VALIDATION` | до расчёта на save |
| `POST_SAVE_VALIDATION` | в оркестраторе не вызывается |
| `UNDERWRITING` | вызывается на save, но non-validation типы пропускаются → фактически не исполняется |
| прочие | зарезервированы |

Scope (порядок слоёв): `PRODUCT → LOB → TENANT → CLIENT`.

## 14.8. Прочие рычаги

| Рычаг | Назначение |
|-------|------------|
| Number generator | маска `{YY}…{XXXX}`, reset YEARLY/MONTHLY/NEVER, xor |
| Commission rates | min/max на SALE/PROLONGATION (account×product) |
| TEXT / digests / ПФ | `TextDocumentView`, `ph_digest` / `io_digest`, файлы пакета |
| Ins company | страховщик на договоре |
| Add-on pricelists | кросс-продажи на quote |
| AuthZ | QUOTE / SELL / TEST / GO2PROD |
| Wire adapter | смена JSON-каркаса (план; см. POLICY_WIRE_ADAPTERS) |

## 14.9. Frontend ввода договора

- **policy-entry** — блочный shell (`lk/ns-policy` и аналоги): целевой путь конфигурации страниц.
- **Formly** — legacy UI по `product.vars` (маршрут form ещё существует).

Оркестратор quote/save от UI не зависит: один JSON-каркас.

## 14.10. Чеклист настройки продукта

1. Схема / LOB — поля и covers.  
2. Версия DEV — код, имя, страховщик, периоды.  
3. Пакеты, покрытия, франшизы, калькулятор, файлы.  
4. Vars — JsonPath, MAGIC/TEXT, тарифные факторы.  
5. Validators QUOTE/SAVE.  
6. CEL PRE/POST.  
7. Номер, комиссия, тексты.  
8. Права Account/Client.  
9. Тест на DEV (§15) → GO2PROD.

---

# 15. Калькулятор, quote/save и тестирование

## 15.1. Калькулятор

Калькулятор привязан к **пакету** (`calculatorId`). Модель: formulas + coefficient tables + собственные vars.

- Вход: VariableContext продукта (в т.ч. `isTarifFactor`).
- Выход: запись премий/СС/промежуточных величин в vars → каркас covers / `pl_premium`.
- В JSON калькулятора vars помечаются `varCdm = "CALCULATOR"` (единственный живой смысл `varCdm` на бэкенде; в LOB/`LobVar` поля нет).

Запуск: в quote и save **после** pre-validators и CEL PRE_*, **до** CEL POST_QUOTE.

## 15.2. Контур quote / save (сжато)

```text
normalize → product/auth → commission check → init vars
  → ValidatorService (QUOTE[/SAVE])
  → CEL PRE_QUOTE [/ PRE_SAVE]
  → Calculator
  → CEL POST_QUOTE          ← hard fail
  → digests / commission / (quote: add-ons)
  → [save] number + installments
  → [save] UNDERWRITING     ← целевой soft-gate (см. gaps §14.7)
  → [save] storage + payments
```

API (as-is):

| Метод | URL |
|-------|-----|
| POST | `/api/v1/{tenant}/sales/quotes` |
| POST | `/api/v1/{tenant}/sales/policies` |
| GET | `/api/v1/{tenant}/sales/policies/{policyNumber}` |

Тело — wire JSON (`PolicyDTO`); процесс работает через `StdPolicy`. В БД лежит тот же wire JSON, обогащённый процессом.

Полный разбор слоёв, storage и gaps: **`PoliTechAPI/docs/POLICY_QUOTE_SAVE.md`**.

## 15.3. Тестирование продукта (DEV)

На экране продукта вкладка **Test** (as-is):

- типы запроса Quote / Policy;
- ввод JSON request → Execute → response;
- сохранение примеров запроса (продуктовые тесты).

Права: действие **TEST** / dataScope DEV для работы с DEV-версией.

Перед **GO2PROD** проверяют: расчёт премии, validators/CEL, пакеты и covers, печатные формы/digests, номер и комиссию на типичных сценариях.

PROD-версия используется продажами; конфигурация на ней через manage-API не правится.

## 15.4. Среды

| Среда | Версия продукта | Назначение |
|-------|-----------------|------------|
| DEV | `versionStatus = DEV` | Настройка, Test tab, расчёт с dataScope DEV |
| PROD | `versionStatus = PROD` | Продажа; воспроизводимый snapshot конфигурации |

---

## 16. Unified Contract Data Model

Это новая ключевая техническая глава.

17.1. Зачем нужен единый словарь данных

Почему структурированный страховой договор сам по себе неудобен для универсальных механизмов платформы.

17.2. Contract → Canonical Model
JSON Contract
      ↓
Canonical Contract Model
17.3. Data Dictionary

Каждый элемент канонической модели получает стабильный код:

Code | Path | Type | Description

Например:

pl_startDate
pl_endDate
ph_firstName
io_vin
io_sumInsured
cv_theft_sumInsured
17.4. Contract Data Map

После получения запроса формируется runtime-контекст:

pl_startDate          → 2026-08-19
pl_endDate            → 2027-08-19
io_vin                → 5J8TB18548A064633
io_sumInsured         → 2627469
cv_theft_sumInsured   → 10000
17.5. Откуда берутся ключи

Ключи являются частью словаря данных и конфигурации продукта.

Они не должны зависеть от:

Java field name;
имени DTO;
имени database column;
конкретного JSON implementation detail.
17.6. Формирование Map
InsuranceContractRequest
          ↓
Contract Mapping
          ↓
Canonical Data
          ↓
Data Dictionary
          ↓
Map<String, Object>
17.7. Типы значений
String;
Number;
Boolean;
Date;
DateTime;
Enum;
Object;
Collection.
17.8. Derived Values

Некоторые значения могут рассчитываться или нормализоваться до передачи в downstream engines.

17.9. Использование Map в Calculator
Data Map
   ↓
Rate Tables
   ↓
Formulas
   ↓
Rules
   ↓
Premium
17.10. Использование Map в Rules Engine

Rules работают с тем же контекстом данных, что и Calculator.

17.11. Использование Map в Number Generator

Номер договора может использовать значения словаря:

{productCode}-{year}-{branchCode}-{sequence}

где значения берутся из единого data context.

17.12. Использование Map в Print Form Generator

Печатная форма использует те же данные:

Data Map
   ↓
Template
   ↓
PDF / Document
17.13. Один Data Context для нескольких механизмов
                    Contract
                       ↓
                 Data Map
                /    |    \
               /     |     \
        Calculator Rules  Number
               \     |     /
                \    |    /
                 Print Form
17.14. Map не заменяет хранение договора

Это принципиально.

Stored Policy
    │
    └── canonical structured contract

Runtime
    │
    └── data map

Map является runtime-представлением, а не persistence model.

17.15. Версионирование Dictionary

Ключи должны быть стабильными в рамках соответствующей Product Version.

17.16. Пример полного Data Context

Практический пример для CASCO / страхового договора.

# 17. Документы и файловое хранилище

pt-files отвечает за файловый контур. В текущей технологии используются MinIO и PDFBox.

```text
Business document
       |
       v
Document metadata
       |
       +------> Object Storage (MinIO)
       |
       +------> PDF generation / processing (PDFBox)

```

Важно разделять документ как бизнес-сущность и файл как бинарный объект. Policy может иметь несколько документов, а один document record должен иметь понятный lifecycle и связь с бизнес-объектом.
Email-зависимости присутствуют в backend-контексте, однако точная схема notification service в текущем источнике не зафиксирована.

---


# 18. Номера и идентификаторы

pt-numbers отвечает за генерацию бизнес-номеров. В контексте зафиксирована поддержка placeholder-формата и reset policies, а для последовательностей упоминается pessimistic locking.

## Разные виды идентификаторов


Идентификатор | Назначение

|---|---|

|Technical ID|Внутренний уникальный идентификатор сущности|

|Business number|Номер полиса/документа, видимый бизнесу|

|partyId|Идентификатор Party snapshot|

|masterPartyId|Источник Party в Master Data|

|productCode|Код продукта|

Business number и technical ID не должны смешиваться. Номер полиса может иметь бизнес-правила генерации и форматирование, тогда как technical ID должен оставаться стабильным техническим ключом.

---


# 19. Платежи и комиссии

Модуль pt-payments существует в текущем backend. Однако конкретный payment provider и полный lifecycle в предоставленном контексте не зафиксированы.

```text
Policy / Invoice
      |
      v
Payment Created
      |
      v
Provider / payment channel
      |
      v
Result
      |
      +--> success
      +--> failure
      +--> refund

```

Для финансовых операций рекомендуется обеспечивать идемпотентность, correlation ID и явное хранение provider reference. Эти пункты относятся к архитектурным требованиям, если соответствующий финансовый workflow будет реализован.
Комиссии также присутствуют как доменная область, но точная схема settlement не подтверждена текущим контекстом.

---


# 20. Claims и незавершённые области

В контексте присутствует privilege для claims, однако отдельного pt-claims модуля нет. Следовательно, claims следует считать частично определённой/незавершённой областью, а не готовым самостоятельным bounded context.
Шаблон CONTEXT.md содержит типовой FNOL/Claims lifecycle, но он не является доказательством реализации в текущем репозитории.

## Event-driven architecture

В pt-process обнаружена зависимость jakarta.jms-api, а ActiveMQ starter присутствует в закомментированном виде. Это указывает на возможный процессный/event-driven контур, но не подтверждает работающий message broker в production.

---


# 21. API и интеграционные границы

REST API является основным внешним контрактом backend; Springdoc OpenAPI используется для описания API.

## Ключевой принцип

API DTO не должны быть зеркалом database entities. Они описывают внешний бизнес-контракт.

## Quote / Policy

Если входные поля одинаковы, допустимо использовать общий InsuranceContractRequest. Разные response/resource модели при этом остаются нормальными.

## Идемпотентность

Для критических операций, особенно выпуска полиса и финансовых действий, необходимо иметь явную стратегию идемпотентности. Конкретный реализованный механизм следует подтверждать endpoint-кодом.

---


# 22. Данные, миграции и Source of Truth

PostgreSQL является центральным persistent storage. JPA используется для persistence, а миграции в текущем контексте выполняются Flyway.

## Source of truth hierarchy


Уровень | Вес

|---|---|

|Текущий исходный код|Максимальный|

|DB migrations|Очень высокий|

|Runtime/config|Высокий|

|Tests|Высокий|

|API contracts|Высокий|

|Текущая документация|Средний|

|Исторический README / vision|Низкий|

Если документация расходится с кодом, документ должен быть исправлен или явно помечен как proposed. Нельзя незаметно подменять реализованную архитектуру желаемой.

## Data model vs business model

Business JSON contract документируется отдельно от JPA/DB схемы. Это позволяет менять storage без изменения внешнего API.

---


# 23. Docker и deployment

Текущий deployment-контур включает PostgreSQL, backend и frontend через Docker Compose.

```text
docker compose
├── postgres:15
├── backend: Java 21 / Spring Boot
│      └── 8080 (HTTP)
│      └── 5005 (debug, development)
└── frontend: Angular
       └── 80

```

Backend собирается multi-stage Gradle build с JDK 21 и запускается на Corretto 21 Alpine. Health endpoint доступен через Spring Boot Actuator.

## Environment

- local

- development

- staging

- production

Конкретный production orchestration beyond Docker Compose должен быть документирован отдельно, если он существует.

---


# 24. Observability и эксплуатация

Spring Boot Actuator присутствует в backend и предоставляет health endpoint. Полный production stack логирования, tracing, metrics backend и alerting в текущем контексте не определён.

## Минимальный эксплуатационный контур

- Health/readiness проверки.

- Structured application logs.

- Correlation ID для межмодульных операций.

- Метрики API и расчёта.

- Ошибки выпуска полиса и платежей.

- Контроль времени ответа Calculator/Rules.

Если будет добавлен event-driven контур, к observability следует добавить message lag, retry и dead-letter monitoring.

---


# 25. Архитектурные принципы

- <b>Business model first.</b> Сначала фиксируется смысл сущности, затем DTO и persistence.

- <b>Immutable product versions.</b> Published Product Version не меняется задним числом.

- <b>Policy snapshot.</b> Полис сохраняет данные, использованные при оформлении.

- <b>Master Data is provenance.</b> masterPartyId — источник, а не runtime inheritance.

- <b>Tenant isolation server-side.</b> Нельзя полагаться только на tenantId из URL.

- <b>Privilege + scope.</b> Permission и область данных — разные измерения доступа.

- <b>Extensible InsuredObject.</b> Новые страховые типы добавляют специализированный *Attributes блок.

- <b>No generic programAttributes.</b> Специализация должна быть явно именована.

- <b>Transport is a list.</b> Мультимодальная перевозка требует массива transport[].

- <b>Documents are not identifiers.</b> INN/KPP/OGRN/SNILS — реквизиты, а не документы.

- <b>Modular monolith first.</b> Модули разделяют ответственность без преждевременного перехода к микросервисам.


---


# 26. ADR и принятые решения


ID | Решение

|---|---|

|ADR-001|Backend — modular monolith|

|ADR-002|Product Version immutable after publication|

|ADR-003|Party data in policy is a snapshot|

|ADR-004|masterPartyId is provenance, not live inheritance|

|ADR-005|partyId/masterPartyId grouped into party object|

|ADR-006|Quote and Policy may share InsuranceContractRequest|

|ADR-007|InsuredObject may itself represent insured person|

|ADR-008|delivery is top-level member of insuredObject|

|ADR-009|transport is an array|

|ADR-010|carrier is a Party|

|ADR-011|insuredObject.addresses can describe object/route addresses|

|ADR-012|specialized data uses named *Attributes blocks|

|ADR-013|packageCode and sumInsured are direct insuredObject fields|

|ADR-014|flightSegments is a top-level array under insuredObject|

Эти ADR следует перенести в отдельные файлы docs/architecture/adr/ при формировании постоянной документации репозитория.

---


# 27. Открытые вопросы


Область | Вопрос

|---|---|

|Authentication|Точная граница Keycloak vs application JWT validation|

|Claims|Где реализуется claim lifecycle при отсутствии pt-claims|

|Payments|Какой provider и точный lifecycle|

|Events|Есть ли production broker и какой именно|

|Notifications|Как реализована доставка email/SMS/etc.|

|Audit|Есть ли полноценный immutable audit trail|

|Production|Какой deployment/orchestration используется вне Docker Compose|

|DB|Точная физическая схема tenant/account hierarchy|

|API|Точный набор текущих endpoints и idempotency semantics|

Открытые вопросы должны оставаться видимыми. Их нельзя закрывать предположениями только ради красивой документации.

---


# Приложение A. Пример страхового контракта

Ниже приведён сокращённый пример, отражающий согласованную модель. Он предназначен для объяснения структуры, а не как полный JSON Schema.

```text
{
  "productCode": "FINAUTO_HELP",
  "startDate": "2026-08-19T00:00:00+03:00",
  "endDate": "2027-08-19T00:00:00+03:00",
  "issueDate": "2026-08-19T00:00:00+03:00",
  "currencyCode": "RUB",
  "installmentType": "13",

  "policyHolder": {
    "party": {
      "partyId": "CP-001",
      "masterPartyId": "PARTY-001"
    },
    "organization": {
      "country": "RU",
      "inn": "7705757890",
      "fullName": "ООО "ФЛИТ АВТОЛИЗИНГ"",
      "kpp": "770901001",
      "ogrn": "1067757802793",
      "isResident": true
    },
    "documents": [],
    "addresses": [],
    "phones": [],
    "emails": []
  },

  "insuredObject": {
    "vehicle": {
      "vin": "5J8TB18548A064633",
      "mileage": 10,
      "cost": 2627469
    },
    "vehicleOwner": {
      "party": {
        "partyId": "CP-002",
        "masterPartyId": "PARTY-001"
      },
      "organization": {},
      "documents": [],
      "addresses": [],
      "phones": [],
      "emails": []
    },
    "drivers": [],
    "packageCode": "21",
    "sumInsured": 2627469,
    "cascoAttributes": {
      "coverageTerritory": "RU"
    }
  }
}
```

Для production-документации рядом с этим примером рекомендуется хранить JSON Schema и несколько полноценных scenario examples: CASCO, accident, medical, cargo и flight.

---


# Приложение B. Глоссарий


Термин | Значение

|---|---|

|Party|Участник страхового договора|

|Master Data|Источник актуальных данных Party|

|Snapshot|Зафиксированное состояние данных на момент операции|

|Insured Object|Объект страхования|

|Product|Конфигурация страхового предложения|

|Product Version|Версия продукта с фиксированным набором условий|

|Quote|Результат предварительного расчёта/предложения|

|Policy|Оформленный страховой договор|

|Coverage|Страховое покрытие|

|Risk|Риск, учитываемый продуктом/тарифом|

|Privilege|Разрешение формата RESOURCE:ACTION|

|Data Scope|Область данных, доступная субъекту|

|Tenant|Изолированный организационный контекст|

|Acting Account|Account, от имени которого выполняется действие|

|FNOL|First Notice of Loss|

|CEL|Common Expression Language|

Конец рабочей редакции. Следующая версия должна быть синхронизирована с исходным кодом, migrations, security configuration и фактическим API.

---
Конец рабочей редакции.
