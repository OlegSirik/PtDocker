# Промпт: функциональный клон PoliTechFront

Скопируй всё, что ниже линии «НАЧАЛО ПРОМПТА», в новую сессию LLM. В первой строке подставь целевой стек. Генерируй по фазам из раздела 14, не всё приложение одним ответом.

Пример цели: `TARGET_STACK = Angular 19 + Taiga UI (@taiga-ui/core, @taiga-ui/kit)`.
Taiga UI — библиотека компонентов, не отдельный рантайм. Если цель другой фреймворк, сохрани поведение и контракт API, замени только компоненты и способ сборки.

---

НАЧАЛО ПРОМПТА

Ты разрабатываешь отдельное веб-приложение — личный кабинет и админку страховой платформы PoliTech. Это функциональный клон существующего фронта. Исходный код Angular Material не переноси. Поведение, маршруты, роли, JSON API и подписи на русском сохраняй.

Ограничения:

- Фронт — самостоятельное приложение со своим `package.json` и сборкой. Код бэкенда не импортируй и не вызывай in-process.
- В рантайме фронт и бэкенд живут в одном контейнере и общаются только по HTTP.
- Не выдумывай эндпоинты, поля и роли. Если поля нет в этом промпте, не добавляй его в запрос.
- Интерфейс на русском. Коды, пути API и имена JSON-полей — как написано здесь.
- Сохранение на сервер включай только когда форма грязная. Системные строки (`isUpdatable === false`, `isSystem === true`) не редактируй и не удаляй.
- Ответ расчёта не затирает ввод пользователя.

## 1. Контейнер

Один образ, два процесса:

- Spring Boot слушает `127.0.0.1:8080`.
- nginx слушает `80`.
  - `/` отдаёт собранную статику SPA. Неизвестный путь → `index.html`.
  - `/api/` проксируется на `http://127.0.0.1:8080`.
  - `/actuator/` тоже проксируется на бэкенд.

`BASE_URL` в рантайме пустой: запросы идут на тот же origin, `/api/v1/{tenant}/...`. Шаблон `assets/env.js` подставляет `window.__env.BASE_URL` при старте контейнера, чтобы локально можно было указать другой origin.

Фронт в образ попадает только как результат сборки. Исходники Angular Material в образ не копируй.

## 2. Сессия и доступ

База API: `{origin}/api/v1/{tenantCode}`. `tenantCode` — первый сегмент URL (`/demo/dashboard` → `demo`). Храни его в `localStorage` под ключом `tenant_code`.

Вход: `POST /api/v1/{tenantCode}/auth/login`

```json
{ "userLogin": "", "password": "", "clientId": 0, "tenantCode": "demo" }
```

Ответ: `accessToken`, `tokenType`, `expiresIn`. Токен клади в `localStorage.accessToken`.

Дальше: `GET /api/v1/{tenantCode}/auth/me`.

Пользователь: `accountId`, `accountName`, `clientId`, `clientName`, `tenantId`, `tenantCode`, `username`, `userRole`, `authorities[{authority}]`, `accounts[{id,name,role}]`.

Каждый запрос, кроме логина:

- `Authorization: Bearer {accessToken}`, если токен есть.
- `X-Account-Id: {id}`, если выбран аккаунт.

Выбранный аккаунт: `localStorage.account_id`. Если сохранённый id есть в `accounts`, используй его, иначе `accountId` из `/auth/me`. Смена аккаунта в меню снова вызывает `/auth/me`.

Смена пароля: `POST /api/v1/{tenant}/auth/set-password`, заголовок `X-Imp-Tenant`.

Ошибки:

- `401` — очисти токен и открой `/{tenant}/login`. Если тенанта нет, используй `demo`.
- `403` на GET — пустое состояние экрана, без редиректа.
- `403` на POST/PUT/DELETE — сообщение `Доступ запрещён: {message}`.
- Текст ошибки бери из `error.message`, иначе `error.error`, иначе `error.detail`.

Роли (сравнивай `userRole` и `authorities`, префикс `ROLE_` тоже подходит): `SYS_ADMIN`, `TNT_ADMIN`, `GROUP_ADMIN`, `PRODUCT_ADMIN`, `ACCOUNT`, `SUB`.

Маршруты, кроме `login` и `forbidden`, закрыты сессией. Корень `/{tenant}` ведёт на `dashboard`. URL без тенанта ведёт на `/forbidden`.

Меню:

| Пункт | Путь | Кто видит |
| --- | --- | --- |
| Группа продуктов | `business-line` | PRODUCT_ADMIN |
| Продукты | `products` | PRODUCT_ADMIN |
| Доп.продукты | `admin/addon/sp-list` | PRODUCT_ADMIN |
| Правила | `admin/rules` | PRODUCT_ADMIN |
| Справочники | `admin/refdicts/edit` | PRODUCT_ADMIN |
| Схема договора | `admin/contract-schema` | PRODUCT_ADMIN |
| Dashboard | `dashboard` | GROUP_ADMIN, ACCOUNT |
| Quotes | `lk/quotes` | PRODUCT_ADMIN, GROUP_ADMIN, ACCOUNT |
| Тенанты | `admin/tenants` | SYS_ADMIN, TNT_ADMIN |
| Клиенты | `admin/clients` | SYS_ADMIN, TNT_ADMIN |
| Аккаунты | `admin/accounts/1` | SYS_ADMIN, TNT_ADMIN |

В тулбаре: код тенанта, дата сборки, переключатель светлой и тёмной темы, меню пользователя (профиль, список аккаунтов с отметкой текущего, выход). Тема сохраняется между визитами.

## 3. Маршруты

Все пути ниже относительно `/:tenantId`.

| Путь | Экран |
| --- | --- |
| `login` | Вход |
| `forbidden` | Нет доступа |
| `dashboard` | Показатели продаж |
| `user_profile` | Профиль |
| `business-line` | Список групп продуктов |
| `lob-edit`, `lob-edit/:id` | Редактор группы |
| `products` | Список продуктов |
| `product/new` | Новый продукт |
| `product/:id/version/:versionNo` | Карточка версии |
| `products/:productId/versions/:versionNo/packages/:packageNo/calculator` | Калькулятор |
| `lk/quotes` | Журнал котировок |
| `lk/ns-policy` | Мастер НС, `pageId=ns-policy` |
| `lk/policy_gad001` | Мастер техники, `pageId=policy_gad001` |
| `lk/policy_vehicle` | Мастер ТС, `pageId=policy_vehicle` |
| `admin/tenants` | Тенанты |
| `admin/contract-schema` | Схема договора |
| `admin/rules`, `admin/rules/edit`, `admin/rules/:id` | Правила |
| `admin/refdicts/edit`, `admin/refdicts/select` | Справочники |
| `admin/clients`, `admin/clients/edit`, `admin/clients/:client-id` | Клиенты |
| `admin/clients/:client-id/commission/edit`, `.../commission/:commission-id` | Комиссия |
| `admin/accounts/:id` | Дерево аккаунтов |
| `admin/ins-company/edit`, `admin/ins-company/:id` | Страховая компания |
| `admin/addon/sp-list` | Поставщики доп. продуктов |
| `admin/addon/sp-provider/edit`, `.../:id` | Карточка поставщика |
| `admin/addon/pricelist-edit/edit`, `.../:id` | Прайс-лист |

## 4. Договор: общий каркас

Мастер из трёх шагов: **Предрасчёт → Оформление → Оплата**. Вперёд по шагам можно только на уже достигнутый шаг. Назад можно всегда. Шаг оформления открывается только если премия больше нуля.

Черновик живёт в памяти страницы. Любое изменение входных полей сбрасывает премию, дату окончания, id и номер. Ответ котировки записывает только `premium` и `endDate`.

`POST /sales/quotes` собирается заново из ввода. Не отправляй `id`, `premium`, `covers`, `policyNumber`, `processList`.

```json
{
  "productCode": "CODE",
  "statusCode": "DRAFT",
  "startDate": "2026-11-06T00:00:00Z",
  "policyTerm": "P12M",
  "policyHolder": {
    "person": {
      "firstName": "",
      "lastName": "",
      "middleName": "",
      "birthDate": "1990-01-01",
      "gender": "M",
      "fullName": "",
      "citizenship": ""
    },
    "contacts": { "phone": "", "email": "", "telegram": "" },
    "identifiers": [
      {
        "typeCode": "PASSPORT",
        "number": "",
        "dateIssue": "2010-01-01",
        "whom": "",
        "divisionCode": ""
      }
    ],
    "addresses": [{ "addressStr": "" }]
  },
  "insuredObjects": []
}
```

Пустые строки и пустые объекты не отправляй. `startDate` — полночь UTC выбранного дня. `policyTerm` — `P{n}M`, `n` от 1 до 36. Даты человека и документов — `YYYY-MM-DD`.

Выпуск: `POST /sales/policies` тем же телом. Номер бери из `policyNumber`, если его нет — из `policyNr`. После успеха переходи на оплату и показывай номер и премию. Кнопка «Оплачено» на текущем бэке ничего не вызывает.

Печать PDF: `GET /sales/policies/{policyNr}/printpf/{pfType}`, `pfType` = `policy` или `kid`. Отдай файл как загрузку.

Для PERSON первое застрахованное лицо копируется в страхователя по полям ФИО, даты рождения, пола, полного имени и гражданства. Для DEVICE и VEHICLE страхователя из объекта не копируй.

Срок на шаге предрасчёта: дата начала и срок в месяцах. Рядом показывай премию в рублях и текст ошибки.

Реестр страниц:

| pageId | Блок предрасчёта | Блоки оформления | Оплата |
| --- | --- | --- | --- |
| `ns-policy` | человек, пакет, спорт, сумма | страхователь, застрахованный | да |
| `policy_gad001` | устройство | страхователь | да |
| `policy_vehicle` | транспортное средство | страхователь | да |

`GET /admin/policy-forms/{pageId}` даёт `title` и `ioType`. `POST /admin/policy-forms` сейчас принимает `ioType` только `PERSON` или `DEVICE`. Страницу ТС держи в клиентском реестре по `pageId`. Не ломай создание формы из-за значения `VEHICLE`, пока бэк его не разрешит.

`GET /lk/products-for-quote` возвращает `{productId, productCode, versionNo, title, pageId, ioType}`. Выбор продукта в журнале открывает `/{tenant}/lk/{pageId}?productCode&versionNo&title&ioType`.

### 4.1. НС (`ns-policy`)

Объект: `ioType=PERSON`, `packageCode` по умолчанию `0`, внутри `person`.

Пакеты: `0` НС обычный, `1` НС + потеря работы 150000, `2` НС + потеря работы 300000, `3` НСиБ, `4` НСиБ + потеря работы 150000, `5` НСиБ + потеря работы 300000.

Поля предрасчёта: дата рождения, пол (`M`/`F`), страховая сумма, пакет, срок. Виды спорта (до 5) — только состояние экрана, в JSON котировки не пиши: `FOOTBALL`, `HOCKEY`, `SWIMMING`, `TENNIS`, `RUNNING`, `BOXING`, `SKIING`.

Оформление: карточка застрахованного (ФИО, дата рождения, пол) и карточка страхователя (ФИО, дата рождения, телефон, email, тип документа, номер, дата выдачи, кем выдан, код подразделения, адрес одной строкой). Тип документа по умолчанию `PASSPORT`.

### 4.2. Техника (`policy_gad001`)

Объект: `ioType=DEVICE`, `packageCode` по умолчанию `0`, внутри `device` с `deviceTypeCode=DIGITAL-DEVICE`.

Тип устройства: `DIGITAL-DEVICE` Цифровое устройство, `HOME-DEVICE` Домашнее устройство.

Пакеты: `0` Комплексная защита, `1` Пакет 1, `2` Пакет 2, `3` Пакет 3, `11` Пакет 11, `12` Пакет 12.

Поля устройства, которые уходят в JSON, если заполнены: `deviceName`, `deviceTypeCode`, `tradeMark`, `model`, `serialNr`, `licenseKey`, `imei`, `osName`, `osVersion`, `countryCode`, `devicePrice` (число). На экране предрасчёта достаточно наименования, типа, бренда, модели, серийного номера, IMEI, стоимости, пакета и срока.

Оформление: только страхователь. Объект в страхователя не копируй.

### 4.3. Транспорт (`policy_vehicle`)

`Vehicle` — объект страхования транспортного продукта. В JSON он лежит не под теми именами, которые бывают в текстовом описании продукта. Отправляй только пути схемы договора. Алиасы `yearIssue`, `isNotRegistered`, `vehicleCategoryCode`, `vehicleTypeCode`, `mark`, `hoodTypeCode` в запрос не клади.

Объект:

```json
{
  "ioType": "VEHICLE",
  "packageCode": "0",
  "vehicle": {
    "vin": "",
    "bodyNumber": "",
    "chassisNumber": "",
    "usedSince": "2020-01-01",
    "mileage": 0,
    "cost": 0,
    "manufactureDate": "2020-01-01",
    "isRegistered": "Y",
    "categoryCode": "",
    "typeCode": "",
    "model": {
      "brand": "",
      "model": "",
      "horsePower": 0,
      "engineTypeCode": "",
      "engineVolume": 0,
      "doors": 0,
      "bodyTypeCode": "",
      "gearTypeCode": ""
    }
  },
  "vehicleDocument": {
    "typeCode": "",
    "serial": "",
    "number": "",
    "dateIssue": "2020-01-01",
    "whom": "",
    "countryCode": "RU"
  }
}
```

Соответствие смыслу и проводу:

| Смысл | Тип в UI | Поле JSON |
| --- | --- | --- |
| VIN | текст | `vehicle.vin` |
| Номер кузова | текст | `vehicle.bodyNumber` |
| Номер шасси | текст | `vehicle.chassisNumber` |
| Дата начала эксплуатации | дата | `vehicle.usedSince` |
| Пробег | число | `vehicle.mileage` |
| Стоимость ТС | число | `vehicle.cost` |
| Дата выпуска | дата | `vehicle.manufactureDate` |
| ТС зарегистрировано | справочник `yesNo` | `vehicle.isRegistered` |
| Категория ТС | код | `vehicle.categoryCode` |
| Тип ТС | код | `vehicle.typeCode` |
| Марка | текст | `vehicle.model.brand` |
| Модель | текст | `vehicle.model.model` |
| Мощность | число | `vehicle.model.horsePower` |
| Тип двигателя | код | `vehicle.model.engineTypeCode` |
| Объём двигателя | число | `vehicle.model.engineVolume` |
| Количество дверей | число | `vehicle.model.doors` |
| Тип кузова | код | `vehicle.model.bodyTypeCode` |
| Коробка передач | код | `vehicle.model.gearTypeCode` |
| Тип документа ТС | код | `vehicleDocument.typeCode` |
| Серия документа | текст | `vehicleDocument.serial` |
| Номер документа | текст | `vehicleDocument.number` |
| Дата выдачи | дата | `vehicleDocument.dateIssue` |
| Кем выдан | текст | `vehicleDocument.whom` |
| Страна выдачи | справочник `country2`, по умолчанию `RU` | `vehicleDocument.countryCode` |

`vehicleDocument` — сосед `vehicle` внутри застрахованного объекта, не вложен в `vehicle`. Документ — электронный паспорт ТС или другой регистрационный документ; конкретный вид задаёт продукт через `typeCode`.

`isRegistered` — строка из справочника `yesNo` (`GET /admin/refdicts/yesNo/items`). Чекбокс «нет регистрации» выставляй в значение «нет» этого справочника. Булево `isNotRegistered` не отправляй. Если справочник недоступен, используй `Y` / `N` и подпиши пункты «Да» / «Нет».

Коды категории, типа ТС, двигателя, кузова и КПП — текстовые поля. Если у продукта есть справочник на этот код, показывай выпадающий список, в JSON всё равно уходит код.

На предрасчёте: идентификаторы ТС, эксплуатация и стоимость, модель, документ, пакет, срок, кнопка «Рассчитать». На оформлении: страхователь, как в разделе 4.1. Поля ТС на оформлении не дублируй.

## 5. Журнал котировок

`GET /sales/quotes`. Поиск с паузой 500 мс: `GET /sales/quotes?qstr=`. Статусы фильтра: `DRAFT`, `ISSUED`, `PAID`, `CANCELLED`, `EXPIRED`. Поиск по `phDigest`, `policyNr`, `productCode`. Показывай не больше 20 строк.

Колонки: продукт, номер, страхователь (`phDigest`), статус, премия, даты создания и начала. Команда 1 скачивает ПФ `policy`, команда 2 — `kid`, если у строки `comand1` / `comand2` истинны.

Сверху селект «создать» из `GET /lk/products-for-quote`.

## 6. Dashboard

Фильтр периода: `period` (`day` | `week` | `month` | `year`), необязательные `from` и `to` (`YYYY-MM-DD`).

- `GET /dashboard/cards` → карточки `{title, value, unit}`.
- `GET /dashboard/chart?period` → ряд `{period, amount, sum}`.
- `GET /dashboard/chart-by-products` и `/dashboard/chart-by-clients` → столбцы `{label, amount, sum}`.
- `GET /dashboard/chart-by-portfolios` → `{id, name, nodeType, salesCount, totalSales, agentCommission}`.

Карточки — сводка. Графики — количество и сумма. Портфель — таблица.

## 7. Группа продуктов

Список: `GET /admin/lobs`. Таблица: код, название, действия. Кнопка добавления открывает `lob-edit` без id. Редактирование открывает `lob-edit/:code`. Поиск по коду и названию на клиенте.

Карточка `GET/PUT /admin/lobs/{code}`, создание `POST /admin/lobs`. Код доступен только у новой записи.

Вкладки:

1. **Основная информация.** Код и название. Дерево схемы договора этой группы: показ скрытых узлов, мягкое удаление, правка списка значений. Новые и изменённые узлы помечай до сохранения.
2. **Покрытия.** Код, название, риски. Добавление, правка, удаление, поиск.
3. **Файлы.** Файлы группы.
4. **Строки.** Текстовые фрагменты.
5. **Продуктовые правила.** CEL-правила линии.
6. **Формулы расчёта.**
7. **Тарифные таблицы.**

Пример JSON линии: `GET /admin/lobs/{code}/example`. Импорт и экспорт файла на карточке. LLM линии: `POST /admin/lobs/{code}/llm/assist`.

Переменные схемы: `varCode`, `varName`, `varPath`, `varDataType`, `varType` (`IN`, `VAR`, `FORMULA`, `OBJECT`), `varValue`, `varList`, `varNr`, `isSystem`, `isDeleted`, `parent_id`.

## 8. Продукты

Список: `GET /admin/products`. Удаление продукта: `DELETE /admin/products/{id}`.

Версия:

- `GET /admin/products/{id}/versions/{versionNo}`
- `POST /admin/products` — создание
- `PUT /admin/products/{id}/versions/{versionNo}` — сохранение
- `POST .../cmd/create` — новая версия из PROD
- `POST .../cmd/publish` — вывод DEV в PROD
- `DELETE .../versions/{versionNo}` — удалить DEV

Поля версии: `lob`, `code`, `name`, `insCompanyId`, `versionNo`, `versionStatus` (`DEV`|`PROD`), `phType`, `ioType`, `waitingPeriod`, `policyTerm`, `numberGenerator`, `quoteValidator[]`, `saveValidator[]`, `packages[]`, `vars[]`, `rules.insuredEqualsPolicyHolder`, `policyFormPageId`.

`waitingPeriod` и `policyTerm`: `{validatorType, validatorValue}`. Типы периода ожидания: `RANGE`, `LIST`, `NEXT_MONTH`. Типы срока: `RANGE`, `LIST`. Генератор номера: `mask`, `maxValue`, `resetPolicy` (`YEARLY`|`MONTHLY`), `xorMask`.

Шапка: назад, скачать JSON, загрузить JSON, «Сохранить» только при изменениях. Пока есть несохранённые изменения, серверные команды CRUD заблокированы. В PROD поля версии только для чтения, доступна «Создать новую версию». В DEV доступны «Удалить версию» и «Вывести в прод».

Вкладки:

1. **Основные данные.** LOB, страховая (`GET /admin/insCompanies`), код, название, номер и статус версии, форма LK (`GET /admin/policy-forms`), период до начала действия, срок, генератор номера, флаг «застрахованный равен страхователю».
2. **Правила и проверки.** Две таблицы: `quoteValidator` и `saveValidator`. Строка: `lineNr`, `keyLeft`, `ruleType`, `keyRight`, `valueRight`, `isKeyRightCustomValue`, `dataType`, `errorText`, `isUpdatable`. `validatorType` = `QUOTE` или `SAVE`.
3. **Продуктовые правила.** CEL-правила продукта, только просмотр состава с бэка плюс привязка.
4. **Схема договора.** Дерево `vars` версии.
5. **Пакеты.** Код, название, покрытия, файлы, переход в калькулятор.
6. **Документация.** `GET .../documentation` → markdown. Рядом пример котировки `GET .../example_quote` и пример сохранения `GET .../example_save` (текст).
7. **Test.** Редактор JSON и отправка в `POST /sales/quotes` и `POST /sales/policies`. Черновики текста: `GET/POST /admin/text/quote/{productId}/{versionNo}` и `/admin/text/policy/...`.

Пакет: `POST/PUT/DELETE /admin/products/{id}/versions/{versionNo}/packages/{packageCode}`.

Покрытие внутри пакета: `code`, `isMandatory`, `waitingPeriod`, `coverageTerm`, `isDeductibleMandatory`, `deductibles[]`.

Франшиза: номер, сумма, тип. Эндпоинты покрытий: `.../packages/{packageCode}/covers` и `.../covers/{coverCode}`.

Файл пакета: `fileCode`, `fileName`, `fileId`, `fileNr`, `isStatic`. Загрузка файла: `POST /admin/files` (multipart), скачивание `GET /admin/files/{fileId}`.

Переменная версии: `POST/DELETE .../vars/{varCode}`.

Валидатор: `POST/PUT/DELETE .../validators`.

Страховые компании: `GET/POST/PUT/DELETE /admin/insCompanies`.

LLM продукта: `POST /admin/products/{id}/versions/{versionNo}/llm/assist`. Для пакетов помощник предлагает черновики пакетов и покрытий; пользователь подтверждает применение.

## 9. Калькулятор

`GET/POST/PUT /admin/calculators/products/{productId}/versions/{versionNo}/packages/{packageNo}`.

Вкладки: **Тариф**, **Формула**, **Тарифные таблицы**, **Контекст расчёта**.

Шапка: скачать, загрузить, сделать шаблон, сохранить при изменениях.

Тариф: читаемое текстовое представление констант и таблица констант. Кнопка «AI-агент» показывает поле `llmText`. Если LLM тенанта не настроен, напиши, что интеграция выключена. Вызов: `POST /admin/calculators/products/{productId}/versions/{versionNo}/packages/{packageNo}/llm/assist`.

Коэффициенты: `GET/POST/PUT /admin/calculators/{id}/coefficients/{code}`, SQL: `GET .../coefficients/{code}/SQL`.

Шаблоны: `GET/POST /admin/calculators/templates`, `PUT/DELETE /admin/calculators/templates/{templateId}`. Тело переименования: `{templateName}`.

Колонки тарифной таблицы и переменные формулы редактируются в диалогах: код, тип, путь, подпись.

## 10. Схема договора

Отдельный экран `admin/contract-schema` и то же дерево внутри группы и продукта.

- `GET /admin/schema/models`
- `GET/POST/PUT/DELETE /admin/schema/{contractModel}`
- `GET /admin/schema/{contractModel}/export`
- `POST /admin/schema/import`
- `POST /admin/schema/{contractModel}/llm/assist`

Дерево: имя, путь, тип, значение, справочник. Скрытые узлы по переключателю. Удаление мягкое. Новая строка и изменённая строка видны до «Сохранить». Системный узел не удаляется.

Для транспортного продукта в дереве должны находиться пути из раздела 4.3. Экран их не хардкодит: он показывает то, что вернул API.

## 11. Правила и справочники

Правила: `GET /admin/rules`, карточка `GET/POST/PUT/DELETE /admin/rules/{id}`, перезагрузка `POST /admin/rules/cmd/reload`. Поля: код, имя, область (тенант, линия, продукт), текст CEL, признак активности.

Справочники:

- `GET/POST /admin/refdicts`
- `PUT/DELETE /admin/refdicts/{code}`
- `GET/POST /admin/refdicts/{code}/items`
- `PUT/DELETE /admin/refdicts/{code}/items/{itemCode}`

Элемент: код, название, порядок, признак удаления. Экран `select` — выбор справочника для привязки к полю схемы.

## 12. Тенанты, клиенты, аккаунты

Тенанты обслуживаются от корня ` /api/v1/sys`, не от кода текущего тенанта: `GET/POST/PUT/DELETE /api/v1/sys/admin/tenants`.

Карточка тенанта: имя, код. Вложенные администраторы:

- `GET /admin/admins/members?role=SYS_ADMIN|TNT_ADMIN|PRODUCT_ADMIN`
- `POST /admin/admins/members` — логин, ФИО, должность, пароль для нового логина.

LLM тенанта:

- `GET/PUT /admin/tenant/llm-config`
- `PUT /admin/tenant/llm-config/api-key`
- `POST /admin/tenant/llm-config/test`

Ключ не показывай повторно. На экране: статус «настроен», поля модели и адреса, сохранить, задать ключ, проверить.

Клиенты: `GET/POST/PUT/DELETE /admin/clients`. Карточка: реквизиты клиента, продукты клиента, участники, переход в комиссию.

Продукты клиента: `GET /admin/clients/products`, `GET/POST /admin/clients/{id}/products`, `DELETE /admin/clients/{id}/products/{grantId}`.

Участники: `GET/POST /admin/clients/{id}/members`, `DELETE .../members/{memberId}`.

Комиссия: `GET/POST /admin/commissions/configurations`, `GET/PUT/DELETE /admin/commissions/configurations/{id}`.

Аккаунт — узел дерева. `GET /admin/accounts/{id}`, дети `GET /admin/accounts/{id}/children?nodeType=ACCOUNT|GROUP|SUB|TOKEN`, путь `GET /admin/accounts/{id}/path`.

Создание и правка узла: `POST/PUT /admin/accounts`, удаление `DELETE /admin/accounts/{id}`.

На карточке вкладки или секции:

- группы;
- дочерние аккаунты;
- субаккаунты;
- продукты узла: `productId`, имя, `canRead`, `canQuote`, `canPolicy`; `GET/POST/PUT /admin/accounts/{id}/products`, `DELETE .../products/{productId}`;
- логины: `GET/POST/DELETE /admin/accounts/{id}/logins`;
- токены: `GET` через детей `TOKEN`, `POST/DELETE /admin/accounts/{id}/tokens`;
- участники: `POST/DELETE /admin/accounts/{id}/members`.

Клик по узлу открывает `admin/accounts/{id}`. Хлебные крошки строятся из `path`.

## 13. Доп. продукты и профиль

Поставщики: `GET/POST/PUT/DELETE /admin/addon/providers`. Прайс-листы: `GET/POST/PUT/DELETE /admin/addon/pricelists`, приостановка `POST /admin/addon/pricelists/{id}/suspend`.

Карточки поставщика и прайса: шапка «Назад» и «Сохранить», секции по две колонки полей.

Профиль `user_profile`: имя, роль, клиент, тенант, текущий аккаунт. Смена пароля через `/auth/set-password`.

Логин: тенант из URL, логин, пароль. После успеха — `dashboard`.

## 14. Как генерировать

Сделай отдельный проект. На каждой фазе оставляй приложение собираемым. Не переходи к следующей фазе, пока маршруты текущей открываются и описанные запросы уходят с нужными заголовками.

Фаза 0. Каркас: роутер с тенантом, http-клиент, перехват 401/403, хранение токена и аккаунта, тулбар, тема, login, forbidden, профиль.

Фаза 1. Журнал котировок и три мастера. Обязательно транспортный мастер с JSON из раздела 4.3.

Фаза 2. Dashboard.

Фаза 3. Список и карточка продукта, пакеты, покрытия, франшизы, файлы, валидаторы, тест JSON, документация.

Фаза 4. Калькулятор и шаблоны.

Фаза 5. Группа продуктов и схема договора, дерево с мягким удалением.

Фаза 6. Правила, справочники, тенанты и LLM-настройка, клиенты, комиссия, дерево аккаунтов, доп. продукты.

Фаза 7. Dockerfile: стадия сборки фронта, стадия nginx, прокси `/api/` на `127.0.0.1:8080`, `env.js` из `BASE_URL`.

Для Taiga UI:

- таблица с поиском и кнопкой «добавить» сверху справа — `tui-table` внутри карточки, первичная кнопка с иконкой добавления;
- формы карточек — `tui-input`, `tui-select`, `tui-input-date`, сетка в две колонки;
- диалоги правки — `TuiDialogService`;
- вкладки — `tui-tabs`;
- уведомления — `TuiAlertService`;
- тёмная тема — ночная тема Taiga;
- графики dashboard можно оставить на Chart.js.

Кнопки действий строки: правка и удаление, без текста, с отступом 4px. Заголовок страницы слева, основные действия справа.

## 15. Готово, когда

- Вход под тенантом из URL, повторный заход по токену, выход, смена аккаунта.
- Меню совпадает с ролями из раздела 2.
- Котировка НС, техники и ТС считает премию через `POST /sales/quotes`, сбрасывает её при правке и выпускает договор через `POST /sales/policies`.
- В теле ТС есть `vehicle` и соседний `vehicleDocument` с именами полей из раздела 4.3. Алиасов из текстового описания нет.
- Продукт DEV сохраняется, публикуется и открывает калькулятор пакета.
- Схема договора грузит дерево и отличает новые узлы до сохранения.
- Dashboard показывает карточки и четыре выборки.
- nginx в том же контейнере отдаёт SPA и проксирует `/api/` на бэкенд.

КОНЕЦ ПРОМПТА
