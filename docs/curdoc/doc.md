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

17–18. Документы, номера
19. Платежи и комиссия агента
20–27. Claims, API, deployment, ADR, …

Канон **продуктовой** документации — главы **§9 и §13–15**. Runtime lifecycle quote/save/payment as-is — **§11**; тариф/валюты — **§15**.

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
| LOB / business-line edit | Продуктовая группа: value/list, mpCovers, TEXT, коэффициенты | §13–14 |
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

As-is: при отсутствии `X-Client-Id` / `X-User-Id` выбрасывается ошибка, но **значения headers не записываются в** `RequestContext` — стратегия фактически незавершена. Использовать в production нельзя без доработки и без гарантии, что backend недоступен напрямую извне.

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
* `POST /api/v1/{tenantCode}/auth/token` — **выдаёт JWT по** `clientId` **+** `userLogin` **без проверки пароля** (служебный / упрощённый контур; в production должен быть ограничен или убран).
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
4. **Включить** `TenantGuard` на фронте (сейчас early `return true`).
5. **Убрать test-permissions** из `AuthZMatrix` (`ToDo - delete it just to test`).

### Согласованность модели

6. **Единый enum AuthType** на слоях: `AuthType` (pt-auth), `TenantAuthType`, Client DTO — сейчас расходятся.
7. **Единый Role enum**: связать `AccountNodeType` admin-роли и `AuthZ.Role` явным маппингом, без `valueOf` по строке.
8. **Включить** `isApplicable()` и `checkProductAction()` в основной `check()`, либо удалить мёртвый код.
9. **Реализовать или удалить** `CustomPermissionEvaluator` — не оставлять placeholder в Spring Security path.

### Упрощение filter chain

10. **AccountResolutionFilter vs IdentityResolutionFilter**: сейчас resolve identity фактически внутри Account filter; имена и ответственность размыть — либо переименовать, либо реально разнести шаги (resolve auth type → identity → account → impersonation).
11. **Дублирование** `X-Account-Id`: парсится и в filter, и в `LocalJwtAuthenticationStrategy` — оставить одно место.
12. **RequestContext cleanup**: убедиться, что `ContextCleanupFilter` покрывает все ThreadLocal/request attributes при ошибках mid-chain.

### Данные и изоляция Tenant

13. **Гарантировать** `tid` **в запросах репозиториев** (filter/specification), а не только «в целевой архитектуре».
14. **Импersonation (**`X-Imp-Tenant`**)**: явно логировать audit; ограничить список impersonable tenants.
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
  └── LOB / продуктовая группа              ← линия бизнеса, mpVars, mpCovers, …
        └── Product
              └── Product Version (DEV | PROD)
                    ├── vars, packages, validators, CEL, …
                    └── Calculator (на пакет)
```

- **Схема договора** — источник новых атрибутов на уровне тенанта (§13).
- **LOB** — шаблон группы продуктов: состав полей, покрытия, тексты (§13–14).
- **Версия продукта** — зафиксированный снимок для расчёта и продажи (§14–15).

## Версионирование (as-is)

В коде `versionStatus`: `DEV` и `PROD`.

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

As-is runtime: `ProcessOrchestratorService` + `PolicyProcessSupport` / `PreProcessService` / `PostProcessService`.  
Wire JSON формата `INSURANCE_CONTRACT` → `StdPolicy` (`InsuranceContractPolicy`).  
HTTP: `SalesController` (`/api/v1/{tenantCode}/sales/…`).

```text
POST …/sales/quotes     → ProcessOrchestrator.quote  → JSON ответа (не пишется в storage)
POST …/sales/policies   → ProcessOrchestrator.save   → номер, статус, storage + installments
payment / callback      → статус PAID (+ email/sms по конфигу клиента)
```

## 11.1. Статусы договора

| Статус | Enum | Когда выставляется |
|--------|------|--------------------|
| `QUOTE` | `PolicyStatus.QUOTE` | `normalizePolicy` в начале quote/save (если статус ещё не `ISSUED`) |
| `UNDERWRITING` | `PolicyStatus.UNDERWRITING` | Save: CEL `UNDERWRITING` вернул ошибки → soft-gate, договор всё равно сохраняется |
| `ISSUED` | `PolicyStatus.ISSUED` | Save: underwriting CEL без ошибок |
| `PAID` | `PolicyStatus.PAID` | `paymentCallback` после успешной оплаты |

```mermaid
stateDiagram-v2
  [*] --> QUOTE: normalize (quote/save)
  QUOTE --> UNDERWRITING: save + CEL UNDERWRITING fail
  QUOTE --> ISSUED: save + CEL UNDERWRITING ok
  UNDERWRITING --> ISSUED: ручной выпуск (вне текущего оркестратора)
  ISSUED --> PAID: paymentCallback
```

Quote **не сохраняет** договор в БД. Save сохраняет snapshot JSON со статусом `ISSUED` или `UNDERWRITING`.

## 11.2. Общий каркас Quote и Save

Оба процесса делят одни и те же ранние шаги и общий цикл `calculatePerInsuredObjects`. Различия — auth, набор validators/CEL, пост-шаги после расчёта.

```mermaid
flowchart TD
  API[SalesController JSON body] --> Build[StdPolicyFactory INSURANCE_CONTRACT]
  Build --> AuthUser[AuthenticatedUser + dataScope DEV/PROD]
  AuthUser --> Norm[normalizeForProcess]
  Norm --> Load[loadProduct by productCode + dataScope]
  Load --> AuthZ[AuthZ: QUOTE или SELL]
  AuthZ --> Meta[applyProductMetadata]
  Meta --> CommIn[resolveCommission + validateRequestedCommission]
  CommIn --> PerIO[calculatePerInsuredObjects]
  PerIO --> Branch{quote или save?}
  Branch -->|quote| QPost[digests → commission → assertPositivePremium → stripProcessList → addOns]
  Branch -->|save| SPost[commission → number → digests → installments → underwriting status → storage → paymentSave]
  QPost --> RespQ[JSON response]
  SPost --> RespS[JSON response]
```

Код: `ProcessOrchestratorService.quote` / `.save`.

## 11.3. Normalize и Product Version

`normalizeForProcess` → `PreProcessService.normalizePolicy`:

- выставляет `processList` (`QUOTE` или `SAVE`) и `dataScope` (`DEV`/`PROD`);
- обнуляет `premium`, `policyNumber`, `productVersion`, `id`;
- статус → `QUOTE`, если не был `ISSUED`.

`loadProduct(tenantId, productCode, dataScope)`:

- **DEV** — DEV-версия продукта (если есть);
- **PROD** — опубликованная PROD-версия.

Auth:

- Quote: `PRODUCT` + `Action.QUOTE`;
- Save в PROD: `POLICY` + `Action.SELL` и product-level `SELL`.

## 11.4. applyProductMetadata (PreProcess)

`applyProductMetadata` (до per-IO расчёта):

1. Проставляет `productVersion`, `productName`.
2. Нормализует даты (`issueDate` / waiting period / `policyTerm` → `endDate`).
3. Для каждого `insuredObject`: `objectId` = индекс+1; резолв `packageCode`; дописывает **обязательные** покрытия из пакета; даты покрытий; подбор **`PvLimit`** по `coverages[].sumInsured` (если в продукте заданы `covers[].limits`); подбор франшизы `PvDeductible`.
4. Синхронизирует список IO обратно в `StdPolicy`.

`PvLimit` — таблица «сумма → премия» на покрытии **продукта**, не вход калькулятора. Если лимит найден, на Cover могут быть перезаписаны `sumInsured` и `premium` ещё до var-контекста.

## 11.5. Per-insured-object расчёт

`calculatePerInsuredObjects` — ядро quote и save.

Принцип: каждый IO считается **как единственный** `insuredObjects[0]` (jsonPath продукта завязан на `[0]`), затем список IO и премии собираются обратно.

```mermaid
flowchart TD
  Start[originals = insuredObjects] --> Loop{для каждого IO}
  Loop --> Isolate[setInsuredObjects list of this IO]
  Isolate --> EnrichIO[enrichInsuredObjectData parties ages travel]
  EnrichIO --> InitCtx[initVarContext]
  InitCtx --> EnrichCtx[applyEnrichedVarsToContext + pl_insuredObjectCount]
  EnrichCtx --> ValQ[Validators QUOTE]
  ValQ --> ValS{save?}
  ValS -->|да| ValSave[Validators SAVE]
  ValS -->|нет| CelPre
  ValSave --> CelPre[CEL PRE_QUOTE + optional PRE_SAVE]
  CelPre --> Err{errors?}
  Err -->|да| Throw[throw QUOTE/SAVE]
  Err -->|нет| Calc[calculatePremium]
  Calc --> CelPost[CEL POST_QUOTE_VALIDATION]
  CelPost --> Acc[accumulate object premium]
  Acc --> Loop
  Loop --> Restore[setInsuredObjects calculated]
  Restore --> SumPrem[policy.premium = SUM object premiums]
  SumPrem --> FinalCtx[initVarContext на полном договоре → return finalVarCtx]
```

### 11.5.1. Enrich на уровне договора и IO

| Шаг | Где | Что делает |
|-----|-----|------------|
| `enrichContractData` | внутри `initVarContext` | parties PH/subjects; `termDays/Months/Years`; `grossUpFactor`; ages PH |
| `enrichInsuredObjectData` | перед `initVarContext` на IO | IO parties (`partyId=IO`, `masterPartyId=PH` → копия PH); ages IO; travel print attrs |
| `applyEnrichedVarsToContext` | после materialize | кладёт derived-поля в `varCtx` (`pl_Term*`, ages, travelRoutes, …) |
| `pl_insuredObjectCount` | оркестратор | число IO **всего** договора (не 1), даже когда в контексте один IO |

### 11.5.2. Variable Context

`initVarContext`:

1. `enrichContractData` (пишет в object-модель / JSON).
2. `policy.setVars(product)` → `VariableContextImpl.builder().json(…).productVersion(…).build()`.
3. Для каждой неудалённой product var с `jsonPath` — **materialize** значения из JSON (`IN` и др.).
4. `applyEnrichedVarsToContext` поверх.

Публичного rematerialize после `putDefinition` нет: description ≠ value.

### 11.5.3. Валидация до калькулятора

На каждый IO:

- declarative validators `QUOTE` (+ `SAVE` на save);
- CEL `PRE_QUOTE_VALIDATION` (+ `PRE_SAVE_VALIDATION` на save);
- первая ошибка → abort всего запроса.

После калькулятора — CEL `POST_QUOTE_VALIDATION` (и на quote, и на save в этом цикле).

## 11.6. calculatePremium (один IO)

Вызывается, когда в `StdPolicy` ровно один insured object (гарантируется изоляцией цикла).

```mermaid
flowchart TD
  Covers[для каждого Cover] --> Defs[putDefinition co_*_sumInsured / premium / deductibleNr]
  Defs --> PutVals[put значения с Cover: sumInsured, premium, deductibleId]
  PutVals --> GetCalc[getCalculator packageCode]
  GetCalc --> Run[runCalculator varCtx]
  Run --> SetCovers[PostProcessService.setCovers: ctx → Cover]
  SetCovers --> DedText[resolve deductibleText по product limits]
  DedText --> Prem{pl_premium > 0?}
  Prem -->|да| UsePl[policy.premium = pl_premium]
  Prem -->|нет| SumCo[сумма cover premiums / из контекста]
  SumCo --> IoSum[io_sumInsured из ctx → IO.sumInsured]
```

Важные детали as-is:

- Перед калькулятором в контекст кладутся **текущие поля Cover** (`cover.getSumInsured()` / `getPremium()` / `getDeductibleId()`), а не «слепой» rematerialize.
- Калькулятор пакета (`CalculatorServiceImpl.runCalculator`) добавляет CONST/COVER/COEFFICIENT/VAR; POLICY/tarifFactor — если definition ещё нет.
- После расчёта `PostProcessService.setCovers` переносит `co_*_sumInsured` / `co_*_premium` / deductible обратно на `coverages[]`.
- Премия «объекта» в этом шаге = `pl_premium` (если > 0) иначе сумма премий покрытий; затем в per-IO цикле суммируется в договорную премию.

## 11.7. Quote — пост-шаги

После `calculatePerInsuredObjects`:

1. `applyDigests` — TEXT `ph_digest` / `io_digest` в `processList` (для ответа/UI).
2. `calculateCommission` — финальная комиссия от премии договора.
3. `assertPositivePremium` — премия должна быть > 0.
4. `stripProcessListForProdResponse`:
   - **PROD** — `processList` убирается из ответа;
   - **DEV** — в `processList.vars` кладётся snapshot `varCtx.getValues()`.
5. `checkRequestedAddOns` — кросс-продукты / options.

Ответ: JSON договора со статусом `QUOTE`, рассчитанными покрытиями/премией; **без** записи в storage.

## 11.8. Save (оформление Policy) — пост-шаги

После того же per-IO расчёта (с SAVE validators / PRE_SAVE CEL):

```mermaid
flowchart TD
  CalcDone[per-IO calc done] --> Comm[calculateCommission]
  Comm --> Num[numberGenerator.getNextNumber]
  Num --> Dig[applyDigests]
  Dig --> Inst[paymentService.createInstallments]
  Inst --> UW[CEL UNDERWRITING]
  UW --> St{errors?}
  St -->|да| UWStatus[status = UNDERWRITING]
  St -->|нет| IssStatus[status = ISSUED]
  UWStatus --> Store
  IssStatus --> Store[storageService.save]
  Store --> PaySave[paymentService.save installments]
  PaySave --> ClearPL[processList = null]
```

Отличия от Quote:

| | Quote | Save |
|---|---|---|
| Auth | `QUOTE` | `SELL` (в PROD) |
| Validators / CEL | QUOTE + PRE/POST_QUOTE | + SAVE + PRE_SAVE + UNDERWRITING |
| Номер | нет | да |
| Installments | нет | да |
| Storage | нет | да |
| Статус ответа | `QUOTE` | `ISSUED` / `UNDERWRITING` |
| processList | DEV: vars; PROD: strip | всегда `null` после save |

Snapshot Party/IO фиксируется в сохранённом JSON. Изменение Master Data после выпуска не меняет уже сохранённый полис.

## 11.9. Оплата

```mermaid
sequenceDiagram
  participant Client
  participant API as Sales / payment API
  participant Orch as ProcessOrchestrator
  participant Pay as PaymentClient
  participant Store as StorageService

  Client->>Orch: payment(PaymentData)
  Orch->>Pay: createPayment
  alt CASH
    Orch-->>Orch: async paymentCallback(policyId)
  else non-CASH
    Pay-->>API: later callback
  end
  Note over Orch,Store: paymentCallback
  Orch->>Store: getPolicyById
  Orch->>Store: status=PAID, JSON status=PAID
  opt clientConfig.sendEmailAfterBuy
    Orch->>Client: email
  end
```

`POST …/policies/{policyNumber}/paid` в `SalesController` currently stub (не вызывает оркестратор).

## 11.10. API (as-is Sales)

| Метод | Endpoint | Оркестратор |
|-------|----------|-------------|
| POST | `/api/v1/{tenantCode}/sales/quotes` | `quote` |
| GET | `/api/v1/{tenantCode}/sales/quotes` | список quote из DB storage (не пересчёт) |
| POST | `/api/v1/{tenantCode}/sales/policies` | `save` |
| GET | `/api/v1/{tenantCode}/sales/policies/{policyNumber}` | чтение |
| GET | `/api/v1/{tenantCode}/sales/policies/{policy-nr}/printpf/{pf-type}` | печать |
| payment / callback | payment API | `payment` / `paymentCallback` |

Тело quote/save: wire JSON → `StdPolicyFormat.INSURANCE_CONTRACT`.

## 11.11. Связь с §15

- Тарифные формулы, типы calc-vars, валюты и целевой multi-currency поток — **§15**.
- Lifecycle и фактический порядок шагов оркестратора (as-is) — **эта глава**.
- Код: `PoliTechAPI/pt-process/.../ProcessOrchestratorService.java`, `PolicyProcessSupport.java`, `PreProcessService.java`, `PostProcessService.java`.

---

# 12. Страховой контракт

## 12.1. Общая концепция

Страховой контракт описывает страхуемую ситуацию, стороны договора, объекты страхования, выбранные покрытия и финансовые результаты. В платформе отделяются каноническая бизнес-модель и транспортная модель API.

```text
Transport JSON → Mapping / Enrichment → Canonical Model
                                      ├─ Validation
                                      ├─ Rules
                                      ├─ Calculator
                                      └─ Quote / Policy
```

Каноническая модель определяет бизнес-семантику; транспортная — формат обмена. Формулы не должны зависеть от JSONPath API.

Модель состоит из фиксированного ядра и контролируемого расширения. Для дополнительных параметров используются только `policy.attributes` и `insuredObjects[].attributes`. Другие произвольные блоки (`customAttributes`, `riskFactors`, `extensions`, `data` и т. п.) не вводятся. Если параметр становится универсальным бизнес-полем, он включается в фиксированную модель.

Атрибутивный состав формируется исключительно на Product Group. Product использует этот состав, отключает ненужные атрибуты и добавляет проверки, но не создаёт атрибуты и не меняет их тип или JSONPath.

## 12.2. Структура контракта

```text
Policy
├── insurer
├── policyHolder
├── insuredObjects[]
│   ├── party / person / organization
│   ├── typed object blocks
│   ├── coverages[]
│   └── attributes
├── options[]
├── rates[]
├── attachments[]
└── attributes
```

Целевая модель допускает несколько объектов страхования в одном договоре. **As-is runtime:** quote/save и калькулятор работают с **ровно одним** `InsuredObject` (`insuredObjects.size() == 1`). Каждый объект — отдельная страхуемая единица с покрытиями (`coverages[]`), суммой и параметрами.

## 12.3. Policy

| Атрибут | Тип | Описание |
|---|---|---|
| `draftId` | string | Идентификатор черновика |
| `publicId` | string | UUID договора для публичного доступа |
| `policyNumber` | string | Номер договора |
| `productCode` / `productVersion` | string | Продукт и версия |
| `statusCode` | string | Статус |
| `waitingPeriod` | string | Период ожидания |
| `policyTerm` | string | Длительность, ISO 8601 Duration |
| `startDate` / `endDate` | datetime | Срок страхования |
| `issueDate` | datetime | Дата оформления |
| `createDate` | datetime | Дата создания записи |
| `paymentDate` | datetime | Дата оплаты |
| `cancellationDate` | datetime | Дата расторжения |
| `premium` | number | Общая премия договора |
| `currencyCode` | string | Валюта договора (схема: `pl_currencyCode` → JsonPath `currencyCode`) |
| `paymentAmount` | number | Сумма платежа (если сформирован платёж) |
| `installmentType` | string | Схема оплаты |
| `insurer` | object | Страховщик и подписант |
| `policyHolder` | object | Страхователь |
| `insuredObjects` | array | Объекты страхования (as-is: фактически 1) |
| `options` | array | Дополнительные опции (add-ons) |
| `commission` | object | КВ агента на договоре (см. §19.2): rate / amount / agdNumber |
| `installments` | array | График платежей |
| `processList` | object | Runtime: digests, vars, dataScope (в БД не хранится) |

Дополнительные параметры уровня договора (например `previousPolicyNumber`, `salesChannel`) попадают в открытый bag атрибутов / JsonAnySetter, а не в отдельное typed-поле `attributes` на всех DTO. Разрешённый состав задаёт схема + Product Group (`pl_attr` → контейнер attributes в схеме).

## 12.4. Insurer, PolicyHolder, Person и Organization

`insurer` содержит `code`, `name`, `contractName`, `contractResponsible`.

PolicyHolder может быть физическим или юридическим лицом. Ссылки `partyId` и `masterPartyId`, если поступают из интеграции, разрешаются до расчёта. В договор сохраняется snapshot данных, а не динамическая ссылка, меняющая договор при обновлении Master Data.

**Person:** `lastName`, `firstName`, `middleName`, `birthDate`, `age`, `fullName`, `birthPlace`, `citizenship`, `gender`, `maritalStatus`, `inn`, `snils`, `externalId`.

Возраст вычисляется относительно даты расчёта и является бизнес-атрибутом Person.

**Organization:** `legalForm`, `shortName`, `fullName`, `countryOfRegistration`, `inn`, `kpp`, `ogrn`, `okpo`, `bik`, `externalId`.

## 12.5. Document, Address и контакты

Document: `typeCode`, `serial`, `number`, `dateIssue`, `validTo`, `whom`, `departmentCode`, `countryCode`.

Address: `typeCode`, `countryCode`, `region`, `city`, `street`, `house`, `building`, `apartment`, `room`, `postalCode`, `kladrCode`, `fiasCode`, `garCode`, `addressLine`, `addressLineEn`.

Phone и Email — значения контактных данных. В transport API допустимы массивы документов, адресов, телефонов и email. Mapping может выбирать подходящий или основной элемент. `isPrimary` и `externalId` являются транспортными/интеграционными признаками и не обязаны попадать в каноническую бизнес-модель.

Типы адресов могут включать `LEGAL`, `REGISTRATION`, `RESIDENTIAL`, `POSTAL`, `ACTUAL`, `TEMPORARY`, `ORIGIN`, `TRANSSHIPMENT`, `DESTINATION`, `OTHER`. Типы контактов — `MOBILE`, `HOME`, `WORK`, `FAX`, `OTHER`, `PERSONAL`.

## 12.6. InsuredObject

InsuredObject — самостоятельная страхуемая единица. Тип задаётся `ioType` (человек, устройство, груз, …) и типизированными блоками / открытыми атрибутами.

| Атрибут | Тип | Описание |
|---|---|---|
| `objectId` | string | Идентификатор объекта в договоре |
| `ioType` | string | Тип объекта (например `PERSON`, `DEVICE`) |
| `packageCode` | string | Код пакета продукта |
| `sumInsured` | number | Страховая сумма объекта |
| `coverages` | array | Покрытия (wire: flat Coverage, см. §12.7) |

Открытые атрибуты объекта (расширения LOB / схемы) сериализуются через JsonAnySetter на объекте (в схеме — контейнер `io_attr` / `attributes`). Типизированные блоки (`person`, `device`, `travelSegment`, …) — фиксированный каркас платформы; состав доп. полей задаёт продукт.

**Не путать** с каталогом продукта `packages[].covers` — это справочник покрытий пакета; в договоре результат лежит в `insuredObjects[].coverages`.

Каждый отдельно застрахованный человек — отдельный InsuredObject. **As-is:** runtime обрабатывает один объект. Мультиобъектность и агрегация премий — целевая модель (§15).

## 12.7. Coverage

Покрытия находятся внутри InsuredObject. Wire JSON (OpenAPI `Coverage`, runtime DTO) — **плоский** объект (без вложенных `cover{}` / `deductible{}`):

| Атрибут | Тип | Описание |
|---|---|---|
| `coverageCode` | string | Код покрытия |
| `coverageName` | string | Название (описание); в runtime часто заполняется из LOB `mpCovers.coverName`, не из `PvCover` |
| `risks` | string[] | Коды рисков |
| `startDate` / `endDate` | string/datetime | Период покрытия |
| `sumInsured` | number | Страховая сумма по покрытию |
| `premium` | number | Премия по покрытию |
| `deductibleId` | number | Id франшизы в справочнике пакета (`packages[].covers[].deductibles`) |
| `deductibleText` | string | Текст франшизы для ПФ (резолв по id из продукта после calc) |

Франшиза задаётся на уровне покрытия (`deductibleId` / `deductibleText`). Поля `insuredObject.deductibleCode` в runtime нет. Справочник допустимых франшиз и обязательность — в продукте (`PvCover.deductibles`, `isDeductibleMandatory`).

В калькуляторе: varCode `co_<CODE>_deductibleNr` (и опции `co_<CODE>_deductibleNr_<id>` как COVER-константы = id); JsonPath читает/пишет `.deductibleId` на wire.

## 12.8. Options и Attachments

`options[]` описывает дополнительные выбранные опции договора: `code`, `name`, `category`, `premium`, `contractNr`, `isSelected`. Премии опций выражаются в валюте продукта.

Attachments содержит метаданные приложений к договору, включая документы и roster группового страхования. Предпочтительно хранить структурированные записи участников, а файл Excel/PDF использовать как представление. Изменение roster создаёт новую версию; список, зафиксированный в выданном договоре, не перезаписывается.

## 12.9. Валюты

**As-is (конфиг продукта):** на Product Version задаются **списки** допустимых кодов (multi-select), см. §14.2:

- `contractCurrencyCode` — `List<string>` допустимых валют договора;
- `paymentCurrencyCode` — `List<string>` допустимых валют платежа;
- `insuredObjectCurrencyCodes` — `List<string>` допустимых валют объектов.

**As-is (wire полиса):** типизированное поле валюты договора — `currencyCode` (схема `pl_currencyCode`). Отдельных typed-полей `productCurrencyCode` / `paymentCurrencyCode` / `insuredObject.currencyCode` / `premiumInProductCurrency` на runtime DTO нет (расширения — через bag атрибутов / схему).

| Денежное поле | Контекст (as-is) |
|---|---|
| `coverages[].sumInsured`, `coverages[].premium` | Покрытие / расчёт калькулятора |
| `insuredObjects[].sumInsured` | Объект |
| `policy.premium` | Договор |
| `policy.paymentAmount` | Платёж (если сформирован) |

**Target:** мультиобъектный FX (`rates[]`, конвертация объектных премий в валюту договора) — см. §15; в текущем runtime один IO и нет обязательного FX-пайплайна.

## 12.10. Snapshot и расширение

При оформлении сохраняются версия продукта, выбранные пакет и покрытия, сведения страхователя и объектов, параметры, результаты расчёта и использованные курсы. Master Data и Policy Snapshot — разные понятия.

Если параметр универсален, он становится фиксированным полем платформы. Если специфичен — используется один из двух `attributes` контейнеров, в зависимости от уровня. Техническое определение и состав атрибутов управляются схемой и Product Group; JSONPath не является бизнес-кодом параметра.

---

# 12.12.1. Настройка страхового объекта и участников

## 12.12.1.1. Общий принцип

`InsuredObject` описывает непосредственно страхуемый объект. В зависимости от продукта им может быть физическое лицо, транспортное средство, груз, имущество, электронное устройство, поездка или иной объект.

Состав данных страхового объекта определяется схемой Product Version. Общие поля модели остаются стабильными, а специфические характеристики объекта подключаются через предусмотренные моделью специализированные блоки и атрибуты.

Для описания лиц и организаций, связанных со страховым объектом или договором, используется единый механизм `subjects`. Он позволяет не создавать отдельные массивы для водителей, отправителей, получателей, владельцев, складов и иных участников.

Таким образом, модель разделяет:

- сам объект страхования (`insuredObject`);
- данные лица или организации (`party`);
- роль, которую участник выполняет в контексте договора или конкретного объекта (`roles`);
- параметры конкретной роли (`attributes`).

## 12.12.1.2. InsuredObject как застрахованное лицо

Если страхуется одно физическое лицо, оно представляется непосредственно в `insuredObject`. Отдельная запись `insured` или участник с ролью `INSURED` не требуется: поля `person`, `addresses`, `phones`, `emails`, `documents` и другие данные уже принадлежат объекту страхования.

Пример индивидуального страхования:

```json
{
  "insuredObjects": [
    {
      "objectType": "PERSON",
      "person": {},
      "addresses": [],
      "phones": [],
      "emails": [],
      "documents": [],
      "coverages": []
    }
  ]
}
```

При коллективном страховании каждый застрахованный может быть представлен отдельным `insuredObject` типа `PERSON`. Это позволяет каждому участнику иметь собственные страховые суммы, покрытия, тарифные параметры и результат расчёта.

```json
{
  "insuredObjects": [
    {
      "objectType": "PERSON",
      "person": {},
      "sumInsured": 1000000,
      "coverages": []
    },
    {
      "objectType": "PERSON",
      "person": {},
      "sumInsured": 500000,
      "coverages": []
    }
  ]
}
```

## 12.12.1.3. Участники договора и страхового объекта

Участники, которые не являются самим страхуемым объектом, описываются массивом `subjects`.

Участники могут быть размещены на двух уровнях:

| Уровень | Назначение | Примеры |
|---|---|---|
| `policy.subjects[]` | Участники всего договора | агент, брокер, партнёр программы, плательщик премии |
| `insuredObjects[].subjects[]` | Участники конкретного объекта страхования | водитель, владелец автомобиля, отправитель, получатель, перевозчик, склад |

Размещение участника в массиве определяет область его отношения. Не требуется вводить дополнительное поле `scope`, если договорный и объектный контексты уже различаются расположением массива.

## 12.12.1.4. Структура Subject

Элемент `subjects` содержит данные участника и массив его ролей.

```json
{
  "party": {
    "partyId": "P123",
    "masterPartyId": "MP123",
    "person": {},
    "organization": {},
    "documents": [],
    "addresses": [],
    "phones": [],
    "emails": []
  },
  "roles": [
    {
      "code": "DRIVER",
      "attributes": {
        "licenseDate": "2015-05-10",
        "licenseCategory": ["B"],
        "drivingExperience": 10
      }
    }
  ]
}
```

| Поле | Тип | Назначение |
|---|---|---|
| `party` | `PolicyParty` | Snapshot данных физического или юридического лица |
| `roles` | array | Роли участника в текущем контексте |
| `roles[].code` | string | Код роли из справочника платформы |
| `roles[].attributes` | object | Дополнительные параметры роли, определяемые схемой продукта |

Один участник может иметь несколько ролей. Например, собственник автомобиля одновременно может быть водителем. В этом случае он передаётся одной записью `party` с несколькими элементами `roles`, а не дублируется в массиве.

`roles[].attributes` является необязательным расширяемым объектом. Базовый API не должен содержать отдельные фиксированные поля для параметров всех возможных ролей. Состав и типы атрибутов задаются схемой продукта и проверяются при валидации.

## 12.12.1.5. Роли участников: автострахование

| Код роли | Назначение | Возможные атрибуты |
|---|---|---|
| `VEHICLE_OWNER` | Собственник транспортного средства | `ownershipType`, `ownershipDate` |
| `DRIVER` | Водитель | `licenseNumber`, `licenseDate`, `licenseCategory`, `drivingExperience`, `isMainDriver` |
| `LESSEE` | Арендатор | `leaseStartDate`, `leaseEndDate` |
| `LESSOR` | Арендодатель | `leaseContractNumber` |
| `USER` | Пользователь транспортного средства | `usageType`, `usageStartDate` |
| `BENEFICIARY` | Выгодоприобретатель | `percent`, `priority` |
| `LIENHOLDER` | Залогодержатель | `loanNumber`, `lienAmount` |
| `LOSS_PAYEE` | Получатель страховой выплаты | `paymentPercent`, `paymentPriority` |

Для ОСАГО продукт может использовать прежде всего роль `DRIVER`. Для КАСКО могут потребоваться `VEHICLE_OWNER`, `BENEFICIARY`, `LIENHOLDER` или другие роли — в зависимости от условий конкретного продукта.

Пример автомобиля с владельцем, который также допущен к управлению:

```json
{
  "insuredObjects": [
    {
      "objectType": "VEHICLE",
      "vehicle": {},
      "subjects": [
        {
          "party": {
            "person": {}
          },
          "roles": [
            {
              "code": "VEHICLE_OWNER"
            },
            {
              "code": "DRIVER",
              "attributes": {
                "licenseDate": "2015-05-10",
                "licenseCategory": ["B"],
                "drivingExperience": 10,
                "isMainDriver": true
              }
            }
          ]
        },
        {
          "party": {
            "person": {}
          },
          "roles": [
            {
              "code": "DRIVER",
              "attributes": {
                "licenseDate": "2018-09-15",
                "licenseCategory": ["B"],
                "drivingExperience": 7,
                "isMainDriver": false
              }
            }
          ]
        }
      ]
    }
  ]
}
```

## 12.12.1.6. Роли участников: страхование грузов и перевозок

| Код роли | Назначение | Возможные атрибуты |
|---|---|---|
| `CARGO_OWNER` | Владелец груза | `ownershipType`, `ownershipDate` |
| `SHIPPER` | Отправитель | `shipmentReference` |
| `CONSIGNOR` | Грузоотправитель | `shipmentReference` |
| `CONSIGNEE` | Грузополучатель | `deliveryReference` |
| `CARRIER` | Перевозчик | `carrierType`, `transportContractNumber` |
| `DRIVER` | Водитель | `licenseDate`, `licenseCategory`, `drivingExperience` |
| `FREIGHT_FORWARDER` | Экспедитор | `contractNumber` |
| `WAREHOUSE_OPERATOR` | Оператор склада | `warehouseType`, `storageContractNumber` |
| `BAILEE` | Лицо, которому передан груз на хранение | `custodyStartDate`, `custodyEndDate` |
| `BENEFICIARY` | Выгодоприобретатель | `percent`, `priority` |
| `LOSS_PAYEE` | Получатель страховой выплаты | `paymentPercent` |

Пример участников грузового объекта:

```json
{
  "insuredObjects": [
    {
      "objectType": "CARGO",
      "cargo": {},
      "transport": [],
      "delivery": {},
      "subjects": [
        {
          "party": {
            "organization": {}
          },
          "roles": [
            {
              "code": "SHIPPER"
            }
          ]
        },
        {
          "party": {
            "organization": {}
          },
          "roles": [
            {
              "code": "CONSIGNEE"
            }
          ]
        },
        {
          "party": {
            "organization": {}
          },
          "roles": [
            {
              "code": "WAREHOUSE_OPERATOR",
              "attributes": {
                "warehouseType": "TEMPORARY",
                "storageContractNumber": "WH-123"
              }
            }
          ]
        },
        {
          "party": {
            "person": {}
          },
          "roles": [
            {
              "code": "DRIVER",
              "attributes": {
                "licenseCategory": ["C"],
                "drivingExperience": 12
              }
            }
          ]
        }
      ]
    }
  ]
}
```

При необходимости один и тот же субъект может выполнять несколько ролей, например `CARGO_OWNER` и `SHIPPER`. Состав участников не фиксируется типом страхового объекта: продукт определяет, какие роли используются и какие из них обязательны.

## 12.12.1.7. Роли участников: имущество и недвижимость

| Код роли | Назначение | Возможные атрибуты |
|---|---|---|
| `PROPERTY_OWNER` | Собственник имущества | `ownershipType`, `ownershipDate` |
| `CO_OWNER` | Совладелец | `ownershipPercent` |
| `TENANT` | Арендатор | `leaseStartDate`, `leaseEndDate` |
| `LANDLORD` | Арендодатель | `leaseContractNumber` |
| `MORTGAGEE` | Ипотечный кредитор | `mortgageNumber`, `mortgageAmount` |
| `LIENHOLDER` | Залогодержатель | `lienAmount`, `loanNumber` |
| `PROPERTY_MANAGER` | Управляющий имуществом | `managementContractNumber` |
| `OCCUPANT` | Проживающий | `occupancyType` |
| `BENEFICIARY` | Выгодоприобретатель | `percent`, `priority` |

## 12.12.1.8. Роли участников: личное, медицинское и туристическое страхование

| Код роли | Назначение | Возможные атрибуты |
|---|---|---|
| `INSURED` | Застрахованное лицо, когда оно не представлено непосредственно как `InsuredObject` | `sumInsured`, `riskClass`, `groupNumber` |
| `BENEFICIARY` | Выгодоприобретатель | `percent`, `priority`, `beneficiaryType` |
| `POLICY_OWNER` | Владелец договора | `ownershipType` |
| `PREMIUM_PAYER` | Плательщик премии | `paymentType` |
| `EMPLOYEE` | Сотрудник корпоративной программы | `employeeNumber`, `department`, `employmentDate`, `jobTitle` |
| `EMPLOYER` | Работодатель | `employeeGroup`, `groupNumber` |
| `DEPENDENT` | Зависимый член семьи | `dependentType` |
| `GUARDIAN` | Законный представитель | `guardianType` |
| `SPOUSE` | Супруг | `relationshipType` |
| `CHILD` | Ребёнок | `relationshipType` |
| `PATIENT` | Пациент | `patientNumber`, `patientType` |
| `TRAVELER` | Путешественник | `tripParticipantNumber`, `travelPurpose` |
| `TICKET_HOLDER` | Владелец билета | `ticketNumber` |
| `BOOKING_OWNER` | Владелец бронирования | `bookingNumber` |
| `TRIP_ORGANIZER` | Организатор поездки | `organizerType` |
| `EMERGENCY_CONTACT` | Экстренный контакт | `relationshipType` |

Если застрахованное лицо является индивидуальным страховым объектом, роль `INSURED` в `subjects` не требуется. Для коллективных продуктов каждый участник может быть представлен самостоятельным `InsuredObject` типа `PERSON`; решение о представлении участников как объектов или ролей определяется структурой конкретного продукта.

## 12.12.1.9. Роли участников: ответственность и бизнес-страхование

| Код роли | Назначение | Возможные атрибуты |
|---|---|---|
| `LIABLE_PARTY` | Лицо, ответственность которого страхуется | `liabilityType` |
| `THIRD_PARTY` | Третье лицо | `thirdPartyType` |
| `CLAIMANT` | Заявитель требования | `claimReference` |
| `INJURED_PARTY` | Пострадавший | `injuryType` |
| `BUSINESS_OWNER` | Владелец бизнеса | `ownershipPercent` |
| `COMPANY` | Компания в страховом контексте | `businessType`, `industryCode` |
| `IT_OPERATOR` | Оператор IT-систем | `systemScope` |
| `DATA_CONTROLLER` | Контролёр данных | `dataScope` |
| `DATA_PROCESSOR` | Обработчик данных | `dataScope` |

## 12.12.1.10. Роли участников: животные, электроника и сервисы

| Код роли | Назначение | Возможные атрибуты |
|---|---|---|
| `PET_OWNER` | Владелец животного | `ownershipType` |
| `PET_KEEPER` | Лицо, ухаживающее за животным | `keeperType` |
| `PET_CUSTODIAN` | Лицо, которому передано животное | `custodyStartDate`, `custodyEndDate` |
| `VETERINARIAN` | Ветеринар | `clinicId`, `licenseNumber` |
| `DEVICE_OWNER` | Собственник устройства | `ownershipType` |
| `PURCHASER` | Покупатель | `purchaseDate`, `purchaseChannel` |
| `SELLER` | Продавец | `sellerCode`, `storeNumber` |
| `DEALER` | Дилер | `dealerCode` |
| `SERVICE_PROVIDER` | Поставщик услуги | `providerCode`, `serviceType` |
| `REPAIRER` | Исполнитель ремонта | `repairCenterCode` |
| `MANUFACTURER` | Производитель | `manufacturerCode` |

Само животное или устройство остаётся `insuredObject`. Роли описывают связанных с ним лиц и организаций.

## 12.13.1. Участники договора (Policy Subjects)

На уровне `policy.subjects[]` могут размещаться участники, относящиеся к договору в целом, а не к конкретному застрахованному объекту.

| Код роли | Назначение | Возможные атрибуты |
|---|---|---|
| `AGENT` | Страховой агент | `agentCode`, `commissionRate` |
| `BROKER` | Страховой брокер | `brokerCode`, `commissionRate` |
| `AFFINITY_PARTNER` | Партнёр программы | `partnerCode`, `agreementNumber` |
| `DISTRIBUTOR` | Дистрибьютор | `distributorCode` |
| `SPONSOR` | Организатор программы | `sponsorCode` |
| `PREMIUM_PAYER` | Плательщик премии | `paymentType` |
| `SERVICE_PROVIDER` | Поставщик услуг договора | `providerCode`, `serviceType` |
| `REPRESENTATIVE` | Представитель | `representativeType` |
| `LEGAL_REPRESENTATIVE` | Юридический представитель | `representationBasis` |
| `CONTACT_PERSON` | Контактное лицо | `relationshipType` |
| `EMERGENCY_CONTACT` | Экстренный контакт | `relationshipType` |

Страхователь остаётся отдельным полем `policyHolder` и не обязан дублироваться в `subjects`. Если участник договора выполняет несколько дополнительных ролей, они объединяются в одной записи `party` с массивом `roles`.

## 12.12.1.11. Настройка Subject и Role в схеме продукта

Механизм участников должен настраиваться аналогично остальным атрибутам Product Schema.

Product Version определяет:

- доступные роли на уровне Policy и InsuredObject;
- обязательность роли;
- допустимые типы Party (person, organization или оба);
- состав атрибутов конкретной роли;
- типы атрибутов, обязательность, справочники и ограничения;
- правила валидации и взаимозависимости участников.

Базовая модель API при этом остаётся расширяемой:

```json
{
  "party": {},
  "roles": [
    {
      "code": "DRIVER",
      "attributes": {}
    }
  ]
}
```

В OpenAPI `code` описывается как string, `roles` как array, `attributes` как object с допускаемыми дополнительными свойствами. Ограничения конкретного продукта применяются его schema/validation-конфигурацией, а не жёстко фиксированным набором полей в общем API.

## 12.12.1.12. Настройка состава страхового объекта

Для каждого типа страхового объекта Product Version задаёт используемые блоки и поля. Например:

| Тип объекта | Основные данные | Возможные участники |
|---|---|---|
| `PERSON` | `person`, документы, контакты, адреса | выгодоприобретатель, представитель, контакт |
| `VEHICLE` | `vehicle`, `vehicleDocument`, страховые параметры | владелец, водитель, арендатор, залогодержатель |
| `CARGO` | `cargo`, `transport[]`, `delivery` | владелец, отправитель, получатель, перевозчик, водитель, склад |
| `PROPERTY` | параметры имущества, адрес, характеристики | собственник, совладелец, арендатор, кредитор, проживающий |
| `PET` | характеристики животного, ветеринарные данные | владелец, keeper, custodian, ветеринар |
| `ELECTRONICS` | модель, серийный номер, стоимость, покупка | владелец, покупатель, продавец, сервис |
| `TRAVEL` | путешествие, сегменты, даты и маршрут | путешественник, организатор, контакт |

Таблица является ориентиром для конфигурации, а не исчерпывающим перечнем типов объектов. Новые типы и роли могут добавляться справочниками и схемами продукта без изменения общей структуры API.

## 12.12.1.13. Валидация участников

Валидация `subjects` выполняется с учётом Product Version.

Проверки могут включать:

- наличие обязательных ролей;
- допустимость роли в выбранном контексте (Policy или InsuredObject);
- соответствие Party типу роли;
- обязательные role attributes;
- формат, диапазон и справочник значений атрибутов;
- правила совместимости и ограничения числа участников;
- взаимосвязь ролей (например, процентные доли выгодоприобретателей в сумме должны соответствовать продуктовым правилам).

Универсальная модель не должна сама предполагать обязательность всех ролей. Это определяется конкретной конфигурацией продукта.

## 12.12.1.14. Архитектурный итог

Модель участников и объектов строится на универсальных сущностях:

```text
Policy
├── policyHolder
├── subjects[]
│   └── party + roles[]
└── insuredObjects[]
    ├── insuredObject data
    ├── coverages[]
    └── subjects[]
        └── party + roles[]
```

`InsuredObject` одновременно может представлять застрахованное лицо, если страхуется один человек. При коллективном страховании каждый человек может быть отдельным `InsuredObject`. В остальных случаях участники, связанные с объектом, описываются через `subjects`.

Такой подход позволяет добавлять новые страховые продукты и сценарии, используя стабильную структуру контракта. Специфика продукта определяется схемой, справочниками ролей и валидацией, а не созданием новых специализированных массивов в базовой модели для каждого вида страхования.

# 13. Схема договора → Product Group → Product → Product Version

## 13.1. Иерархия

Master Schema определяет полный разрешённый набор атрибутов. Product Group формирует атрибутивный состав группы. Product использует состав и уточняет применение. Product Version фиксирует конфигурацию на конкретную версию.

```text
Master Schema (definitions)
       │
       ▼
Product Group (attribute composition)
       │
       ▼
Product (selection, disable, validations)
       │
       ▼
Product Version (snapshot)
```

## 13.2. Master Schema

Master Schema содержит определения атрибутов: код, имя, тип, JSONPath, порядок, значение по умолчанию, список, системные признаки и иные технические метаданные.

| Поле | Назначение |
|---|---|
| `varCode` | Стабильный код |
| `varName` | Наименование |
| `varPath` | JSONPath |
| `varType` | Тип поведения переменной |
| `varDataType` | Тип данных |
| `varValue` | Значение |
| `varList` | Список значений |
| `varNr` | Порядок / номер в словаре |
| `isSystem` | Системный признак |
| `parent_id` / parent | Родитель в дереве mpVars |

JSONPath и технические свойства управляются схемой; Product Designer не редактирует их напрямую.

## 13.3. Product Group — владелец состава

Product Group (LOB) формирует атрибутивный состав: `mpVars` (дерево переменных) и `mpCovers` (справочник покрытий группы: `coverCode`, `coverName`, `risks`).

Новый атрибут Master Schema попадает в LOB через sync / `reloadSchema` / `push2Lobs` (см. ниже). Он не включается автоматически во все продукты: администратор группы управляет составом и флагами.

**Определения Master Schema** (`mt_attribute_def`) добавляются только в схеме. **Расширения LOB:** группа может создавать собственные атрибуты `pl_attr_`* / `io_attr_*` (точки расширения — контейнеры attributes на договоре и на объекте страхования) **без** записи в `mt_attribute_def`.

`reloadSchema` / `push2Lobs` пересобирают **только LOB** `mpVars` из схемы (+ TEXT / extension-узлы). JsonPath в product versions и calculator templates **не** переписываются этой операцией.

## 13.4. Product

Product использует атрибутивный состав своей группы. В продукте можно отключать ненужные атрибуты и добавлять продуктовые проверки/ограничения. Product не может создавать атрибуты, менять их тип или JSONPath либо изменять семантику системных атрибутов.

## 13.5. Product Version и snapshot

Product Version фиксирует конфигурацию: атрибуты, пакеты, покрытия, калькуляторы, validators, rules, даты, номер договора, комиссии, страховщика и документы.

Изменения Master Schema или Product Group не должны незаметно изменять опубликованную версию. Работа выполняется в DEV, тестируется и публикуется как версия.

## 13.6. Синхронизация

1. Администратор создаёт атрибут в Master Schema (`mt_attribute_def`).
2. `reloadSchema` / `push2Lobs` (или инкрементальный sync) обновляют LOB `mpVars`.
3. Product Group при необходимости включает / настраивает атрибут в составе.
4. Новые DEV-версии продукта подтягивают словарь из LOB (merge с продуктовыми флагами).
5. Product Designer отключает ненужное, добавляет validations / CEL.
6. DEV тестируется; GO2PROD фиксирует snapshot.

Повтор: обновление схемы **не** мигрирует автоматически `varPath` внутри уже сохранённых product/calculator JSON.

## 13.7. Ответственность уровней

| Уровень | Ответственность |
|---|---|
| Master Schema | Определения, типы, коды, JSONPath |
| Product Group | Атрибутивный состав группы |
| Product | Применение состава, отключение ненужных атрибутов, проверки |
| Product Version | DEV, тестирование и фиксированный опубликованный snapshot |

## 13.8. UI и AI-ассистент

Экран Master Schema управляет определениями. Экран Product Group управляет составом. Product Designer работает с разрешённым составом и продуктовыми проверками. Product Version предназначен для DEV, тестирования и публикации.

LLM может предложить конфигурационные изменения в preview. Применение подтверждается пользователем; агент не должен обходить владение схемой или самостоятельно публиковать Product Version.

---

# 14. Настройка продукта: конфигурация и валютная модель

## 14.1. Product Version как конфигурация страхового продукта

Продукт в платформе не является программной реализацией отдельного калькулятора или формы. Он представляет собой конфигурацию, которую runtime использует для построения расчётного контекста, проверки данных, вычисления страховой премии и формирования договора.

Product Version объединяет параметры, которые определяют конкретную версию страхового предложения: атрибуты, сроки, пакеты, покрытия, риски, тарифы, формулы, проверки, документы, правила нумерации и финансовые настройки. Версия проходит настройку и испытания в DEV, после чего опубликованный snapshot используется в PROD. Изменения опубликованной версии не должны незаметно влиять на уже оформленные договоры.

```mermaid
flowchart TD
  PG[Product Group] --> P[Product]
  P --> PV[Product Version]
  PV --> A[Attributes]
  PV --> C[Packages / Coverages]
  PV --> T[Tariffs / Calculator]
  PV --> V[Validators / Rules]
  PV --> F[Forms / Documents]
  PV --> FX[Currency settings]
```

## 14.2. Валютные настройки продукта

На Product Version задаются **списки** допустимых валют (multi-select из справочника), а не одиночные строки «валюта расчётов»:

| Атрибут конфигурации | Тип | Назначение |
|---|---|---|
| `paymentCurrencyCode` | `string[]` | Допустимые валюты **платежа** |
| `contractCurrencyCode` | `string[]` | Допустимые валюты **договора** |
| `insuredObjectCurrencyCodes` | `string[]` | Допустимые валюты **объектов** страхования |

UI предлагает выбор только из этих списков. Отдельного поля «единственная валюта расчётного контекста» в модели версии нет: расчётный `currencyCode` на полисе / vars задаётся схемой и процессом (см. §12.9).

![Настройки валют Product Version](insurance_chapters_14_15/images/fig14_currency_settings.svg)

*Рисунок 14.1. В продукте фиксируются разрешённые наборы валют платежа, договора и объектов.*

Пример:

```json
{
  "paymentCurrencyCode": ["RUB", "USD"],
  "contractCurrencyCode": ["USD", "RUB"],
  "insuredObjectCurrencyCodes": ["CNY", "AUD", "EUR", "USD"]
}
```

## 14.3. Атрибуты и Variable Context

Атрибуты продукта приходят из LOB (`mpVars`) / схемы. Product Version использует разрешённый состав, отключает неиспользуемые поля и задаёт проверки. Коды и JSONPath системных полей — под управлением Master Schema.

Различают два словаря:

**Product / LOB** `varType` **(PvVar):** `IN`, `MAGIC`, `CONST`, `COEFFICIENT`, `VAR`, `TEXT`, `OBJECT` (и др. по схеме). Значения с `varPath` materialize’ятся из JSON полиса при `initVarContext`.

**Calculator** `varKind` **(CalcVarKind):** `POLICY`, `CONST`, `COEFFICIENT`, `VAR`, `COVER`.  
`COVER` — константа/слот покрытия из настроек продукта (например `co_COMPLEX_ACCIDENT_sumInsured`, `co_*_premium`, `co_*_deductibleNr`, опции франшиз `co_*_deductibleNr_<id>` с `varValue` = id). В runtime COVER ведёт себя как CONST (value копируется в контекст), но в UI калькулятора не редактируется как пользовательская константа.

Variable Context создаётся для quote/save: product vars + calculator vars. Калькулятор работает с **кодами** переменных; JsonPath используется при materialize входов, а не внутри формул.

## 14.4. Сроки и правила действия

Product Version задаёт waiting period, policy term, правила начала и окончания действия, точки отсчёта и допустимые сценарии даты. Правило может опираться на дату оформления, оплаты, дату события или другие параметры, предусмотренные платформой. Для каждой конфигурации должны быть определены формат, timezone и поведение при граничных значениях.

## 14.5. Packages, Coverages и тарифная конфигурация

**Package** (`packages[]` в Product Version) — набор покрытий продукта: код пакета, `covers[]` (каталог `PvCover`: code, deductibles, limits, mandatory, terms), `calculatorId`, файлы.

Риски на уровне **LOB** — `mpCovers[].risks` (строка/описание справочника). На **wire полиса** — `coverages[].risks` (`string[]`). У `PvCover` в пакете отдельного поля risks нет.

Для InsuredObject выбирается `packageCode`; runtime дополняет `coverages[]` обязательными покрытиями из пакета (PreProcess) и пишет результаты расчёта (premium, deductibleId, …).

```mermaid
flowchart TD
  Policy --> InsuredObject
  InsuredObject --> PackageCode[packageCode]
  PackageCode --> PkgCovers["packages[].covers catalog"]
  InsuredObject --> WireCov["coverages[] wire"]
  PkgCovers -.->|init mandatory| WireCov
  WireCov --> Tariff[Calculator co_* vars]
```

Тариф: формулы и коэффициенты калькулятора пакета; COVER/CONST/COEFFICIENT vars; результат в `co_*_premium` / `co_*_sumInsured` / `co_*_deductibleNr` → обратно на `coverages[]`.

## 14.6. Validators и CEL

Validators предназначены для декларативных проверок: обязательность, диапазоны, сравнения, формат, регулярные выражения и проверка по списку. Quote и Save могут иметь разные наборы validators.

CEL используется для более сложных бизнес-правил и может выполняться на этапах PRE, POST-calculation или Save, если эти этапы поддержаны runtime. У каждого правила должна быть определённая точка исполнения и диагностическое сообщение. Правило, которое runtime не поддерживает, не должно молча оставаться активным в конфигурации.

## 14.7. Другие рычаги Product Version

| Конфигурация | Назначение |
|---|---|
| Number Generator | Номер договора, маска, reset-период, последовательность |
| Commission | Комиссия и условия применения |
| Insurer | Страховщик и данные подписанта |
| Forms / Documents | Печатные формы, шаблоны и документы |
| Options | Дополнительные продуктовые опции |
| Authorization | QUOTE, SELL, TEST, GO2PROD и другие разрешённые операции |
| UI Schema | Формы ввода, порядок, видимость и подсказки в рамках доступной модели |
| Rules | Проверки и бизнес-условия |

UI договора строится на конфигурации Product Version и отображает поля, проверки и расчётные результаты. Frontend не содержит самостоятельной реализации тарифа. API и orchestration используют каноническую модель договора независимо от конкретного интерфейса.

## 14.8. Порядок настройки и публикации

1. Выбрать Product Group и разрешённый атрибутивный состав.
2. Настроить Product и отключить ненужные поля.
3. Определить тип страхователя и тип объекта.
4. Настроить сроки, валюты и допустимые валюты объектов.
5. Создать пакеты, покрытия, риски, лимиты и франшизы.
6. Настроить тарифы, коэффициенты, таблицы и калькуляторы.
7. Настроить validators, CEL и другие правила.
8. Определить номер, комиссию, страховщика, документы и UI.
9. Выполнить тесты в DEV, включая валютные сценарии.
10. Опубликовать версию как фиксированный snapshot.

# 15. Калькулятор, валюты и оформление договора

## 15.1. Расчётный процесс

Quote/Save — единый orchestration-процесс платформы. Входные данные проходят mapping и enrichment, после чего runtime разрешает Product Version, создаёт Variable Context, выполняет проверки, расчёт и формирует ответ. Save включает дополнительные операции оформления и сохранения snapshot.

## 15.2. Расчёт премии (as-is)

**As-is:** ровно один `InsuredObject`. `ProcessOrchestratorService.calculatePremium` регистрирует cover-vars (`sumInsured` / `premium` / `deductibleNr`), запускает калькулятор пакета, записывает результаты в `coverages[]` (`premium`, `deductibleId`, `deductibleText`, …) и выставляет `policy.premium` (из `pl_premium` или суммы премий покрытий).

Детали шагов: `PoliTechAPI/docs/POLICY_QUOTE_SAVE.md`.

## 15.3. Мультиобъектность и FX (target)

Целевая модель: несколько объектов в разных валютах → объектная премия в валюте объекта → конвертация в валюту договора → агрегат `policy.premium`; snapshot курсов в `rates[]`.

Пример (целевой сценарий, не текущий hard-limit):

| Объект | Страховая сумма | Валюта | Тариф | Премия объекта |
|---|---:|---|---:|---:|
| Cargo 1 | 10 000 | CNY | 0,8% | 80 CNY |
| Cargo 2 | 10 000 | AUD | 0,8% | 80 AUD |

![Расчёт премии по объектам и конвертация](insurance_chapters_14_15/images/fig15_currency_flow.svg)

*Рисунок 15.1. Целевой поток: объектные премии → FX → агрегат договора.*

## 15.4. Валютные списки продукта

На Product Version — списки допустимых кодов (§14.2): `paymentCurrencyCode`, `contractCurrencyCode`, `insuredObjectCurrencyCodes`. Они ограничивают выбор в UI/валидации, а не задают автоматически единственную «валюту расчётов» формул.

## 15.5. Payment currency

Валюта оплаты выбирается из разрешённого списка `paymentCurrencyCode` продукта / платёжного сценария. Платёжный слой может конвертировать сумму к оплате; сохранённая премия договора при этом не обязана совпадать с валютой платежа.

## 15.6. Общая последовательность Quote / Save

```mermaid
flowchart TD
  Req[Request] --> Map[StdPolicy / wire mapping]
  Map --> Resolve[Load Product Version]
  Resolve --> Meta[PreProcess applyProductMetadata]
  Meta --> Init[initVarContext]
  Init --> Val[Validators / CEL PRE]
  Val --> Calc[calculatePremium calculator]
  Calc --> Post[CEL POST]
  Post --> Dig[Digests / commission]
  Dig --> Quote[Quote response]
  Dig --> Save[Save number snapshot payment]
```

На Quote runtime возвращает рассчитанные значения (в DEV — vars в `processList`). Save — номер, underwriting при необходимости, запись, платёж.

![Поток Quote и Save](insurance_chapters_14_15/images/fig15_quote_pipeline.svg)

*Рисунок 15.2. Общий runtime расчёта и дополнительные этапы Save.*

## 15.7. Премия и источник истины (as-is)

Премия покрытия — результат калькулятора (`co_*_premium` → `coverages[].premium`). Премия договора: `pl_premium`, если > 0, иначе сумма `coverages[].premium`. Опции (add-ons) — отдельный шаг после расчёта.

## 15.8. Snapshot финансовых значений

Оформленный Policy (as-is) сохраняет как минимум:

- `productCode` / версию продукта, пакет, `coverages[]` (код, премии, франшиза);
- `sumInsured` объекта и `policy.premium`;
- комиссию, installments, статус, номер;
- *(target)* валютные контексты объектов, FX-курсы `rates[]`, премии в валюте договора.

Quote может быть пересчитан. Выданный договор не пересчитывается автоматически при смене справочников.

## 15.9. Точность и округление

Финансовые расчёты выполняются decimal-арифметикой, например `BigDecimal`, а не binary floating-point. Правила округления определяются на финансовых границах: объектная премия, конвертация, премия договора и сумма платежа. Промежуточные коэффициенты не округляются без необходимости. Для каждой валюты применяется согласованная точность; правила должны быть одинаковы в тестах и runtime.

## 15.10. Quote и Policy

Quote — результат предварительного расчёта. Он содержит рассчитанные суммы, выбранные условия и диагностические результаты, но не является выданным договором. Policy создаётся при Save и фиксирует номер, статус, данные договора, Product Version, рассчитанные финансовые значения и snapshot использованных FX.

Модель входа Quote и Save может быть общей. Отличия определяются жизненным циклом операции: Quote рассчитывает и возвращает результат; Save дополнительно выполняет выпускные действия и сохраняет договор.

## 15.11. API

| Метод | Endpoint | Назначение |
|---|---|---|
| POST | `…/sales/quotes` | Расчёт предложения |
| POST | `…/sales/policies` | Оформление договора |
| GET | `…/sales/policies/{policyNumber}` | Получение договора (по фактическому Sales API) |

Префикс tenant/API version — как в §11. Wire JSON → `StdPolicy` / PolicyDTO; детали — `POLICY_QUOTE_SAVE.md`, `POLICY_WIRE_ADAPTERS.md`.

## 15.12. Тестирование Product Version

DEV должен позволять выполнять Quote и Save с тестовыми запросами, видеть `processList.vars`, ошибки validators/CEL, результаты тарифов и snapshot. Набор тестов (as-is + целевые валютные):

- обязательные поля, validators и CEL;
- пакеты, покрытия, франшизы (`deductibleId` / COVER-константы);
- расчёт `coverages[].premium` и `policy.premium` (один IO);
- нумерацию, комиссию, документы и выпуск;
- положительные, отрицательные и граничные сценарии;
- *(target)* несколько объектов, FX и валюту оплаты.

## 15.13. DEV и PROD

DEV — среда конфигурации, проверки и тестового выполнения продукта. PROD использует опубликованную версию. Конфигурационные изменения, тарифы, FX-настройки продукта и формы готовятся и проверяются в DEV, затем публикуются как новая Product Version. Policy сохраняет ссылку на версию, по которой он был рассчитан и оформлен.

## 15.14. Итог

Мультивалютность платформы строится вокруг валюты объекта, валюты расчетного контекста продукта, валюты договора и валюты платежного сценария. Product Version ограничивает допустимые валюты объектов и задаёт валюту договора. Объекты рассчитываются автономно; их премии конвертируются в валюту договора перед агрегированием. Общая премия договора, а затем сумма оплаты формируются в соответствующих валютных контекстах. Такая модель сохраняет финансовую прозрачность, поддерживает несколько валют в одном договоре и избегает ненужного усложнения тарифного runtime.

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

# 19. Платежи и комиссия агента

## 19.1. Платежи

Модуль `pt-payments` есть в backend. Конкретный payment provider и полный lifecycle зависят от интеграции.

```text
Policy / Invoice → Payment Created → Provider → success | failure | refund
```

Для финансовых операций нужны идемпотентность, correlation ID и provider reference. Settlement комиссии агента (выплата КВ партнёру) — отдельный контур; ниже описан **расчёт и фиксация КВ на договоре** при quote/save.

## 19.2. Комиссия агента (as-is)

Комиссионное вознаграждение (КВ) настраивается на пару **partner account + product** (+ тип операции), считается **после** премии договора в quote/save и сохраняется в `policy.commission`.

Код: `CommissionServiceImpl`, вызов из `PolicyProcessSupport` / `ProcessOrchestratorService`. Детали quote/save: `PoliTechAPI/docs/POLICY_QUOTE_SAVE.md`.

### 19.2.1. Настройка (partner + product)

**Таблица:** `acc_commission_rates`  
**Ключ:** `tid` + `account_id` + `product_id` + `action` (`sale` | `prolongation`).

| Поле | Смысл |
|---|---|
| `rate_value` | Базовый % КВ (проценты, не доля 0–1) |
| `fixed_amount` | Фиксированная сумма КВ (альтернатива %) |
| `min_amount` / `max_amount` | Нижняя / верхняя граница **суммы** КВ |
| `commission_min_rate` / `commission_max_rate` | Диапазон %, в котором агент может запросить свой `requestedCommissionRate` |
| `agd_number` | Номер агентского договора |

Чтение конфигурации учитывает **иерархию account** (`acc_accounts.parent_id`): ищется ставка у текущего партнёра и предков. Для расчёта ожидается **ровно одна** подходящая запись; иначе сумма КВ = 0.

**Admin API:** `/api/v1/{tenantCode}/admin/commissions/configurations`  
(CRUD: list / get / create / update / delete). UI: commission-edit у клиента/продукта.

Настройка живёт в auth/account-контуре, **не** в Product Version JSON. На продукте лишь указывается, что комиссия участвует в процессе оформления.

### 19.2.2. Хранение на договоре

Объект wire: `policy.commission` (`CommissionDto`).

| Поле | Тип | Смысл |
|---|---|---|
| `requestedCommissionRate` | number | % КВ, запрошенный агентом во входе (может не примениться) |
| `requestedCommissionDiscount` | number | В DTO есть; **расчётом as-is не заполняется** |
| `appliedCommissionRate` | number | Фактически применённый % (при `fixed_amount` обычно null) |
| `commissionAmount` | number | Сумма КВ |
| `agdNumber` | string | Номер АД из настройки |

При `setCommission` на `StdPolicy` синхронизируются runtime-vars:

- `pl_commission` ← `commissionAmount`
- `pl_commRate` ← `appliedCommissionRate`

В индекс полиса (поиск/списки) пишутся `agent_kv_percent` / `agent_kv_amount` из этих полей.

### 19.2.3. Когда считается (quote / save)

Порядок в оркестраторе (и quote, и save):

1. `resolveCommission` — взять `policy.commission` из запроса или пустой объект.
2. `validateRequestedCommission` — если передан `requestedCommissionRate`, проверить конфиг account+product (action `SALE`).
3. `calculatePremium` — премия договора.
4. `calculateCommission(requestedRate, accountId, productId, SALE, premium)`.
5. `stdPolicy.setCommission(...)` — результат в ответ и (на save) в snapshot договора.

Action в quote/save as-is захардкожен как `sale`. Prolongation-конфиг хранится, но в этом пайплайне не выбирается.

```mermaid
flowchart TD
  Admin["Admin: acc_commission_rates"] --> Cfg["Config account+product+sale"]
  Req["Request policy.commission.requestedCommissionRate?"] --> Val["validateRequestedCommission"]
  Prem["calculatePremium → policy.premium"] --> Calc["calculateCommission"]
  Cfg --> Calc
  Val --> Prem
  Calc --> Out["policy.commission + pl_commRate / pl_commission"]
```

### 19.2.4. Алгоритм суммы

`CommissionServiceImpl.calculateCommission`:

1. Найти конфиги по `accountId` + `productId` + `action` (с иерархией account).
2. Если записей 0 или больше 1 → `commissionAmount = 0`, выход.
3. Иначе взять единственный конфиг, проставить `agdNumber`.
4. **Фикс:** если задан `fixed_amount` → `amount = fixed_amount` (процент не используется, `appliedCommissionRate` = null).
5. **По %:**
   - `rate = rate_value` (обязателен, иначе 422);
   - если передан `requestedCommissionRate` **и** он в `[commission_min_rate, commission_max_rate]` → `rate = requestedCommissionRate`;
   - иначе остаётся базовый `rate_value`;
   - `amount = premium × rate / 100`, округление **UP** до 2 знаков.
6. Clamp по сумме: `min_amount` / `max_amount`.
7. Записать в DTO: `requestedCommissionRate`, `appliedCommissionRate` (= `rate` при %-расчёте), `commissionAmount`.

```text
fixed_amount?
  yes → amount = fixed_amount
  no  → rate = requested∈[min,max] ? requested : rate_value
        amount = ceil2(premium * rate / 100)
amount = clamp(amount, min_amount, max_amount)
```

**Нюанс валидации:** вне диапазона запрошенный % при расчёте **не применяется** (остаётся `rate_value`); boolean «вне диапазона» сам по себе quote/save не рвёт — процесс ломает отсутствие/множественность конфига или отсутствие `rate_value` при %-схеме.

### 19.2.5. Что не входит в as-is

- Автоматический settlement / выплата КВ партнёру.
- Выбор `prolongation` в quote/save.
- Заполнение `requestedCommissionDiscount`.
- Комиссия как часть Product Version JSON (ставки только в `acc_commission_rates`).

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

- **Business model first.** Сначала фиксируется смысл сущности, затем DTO и persistence.
- **Immutable product versions.** Published Product Version не меняется задним числом.
- **Policy snapshot.** Полис сохраняет данные, использованные при оформлении.
- **Master Data is provenance.** masterPartyId — источник, а не runtime inheritance.
- **Tenant isolation server-side.** Нельзя полагаться только на tenantId из URL.
- **Privilege + scope.** Permission и область данных — разные измерения доступа.
- **Extensible InsuredObject.** Новые страховые типы добавляют специализированный *Attributes блок.
- **No generic programAttributes.** Специализация должна быть явно именована.
- **Transport is a list.** Мультимодальная перевозка требует массива transport[].
- **Documents are not identifiers.** INN/KPP/OGRN/SNILS — реквизиты, а не документы.
- **Modular monolith first.** Модули разделяют ответственность без преждевременного перехода к микросервисам.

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
