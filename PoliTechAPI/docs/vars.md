# Vars: схема → LOB → продукт

Цепочка словаря переменных:

```
mt_attribute_def  (схема договора, tenant + document_id)
        ↓  addAttribute / create LOB / createVersionFrom
   LobModel.mpVars  (JSON в pt_lob.lob)
        ↓  create product / createVersionFrom / cascade addVar
ProductVersionModel.vars  (JSON в pt_product_version.product)
        ↓  quote / save / calc
   runtime (PvVarDefinition, VariableContext)
```

Ключ сопоставления на всех уровнях — **`varCode`** (уникален в рамках `tenant_id + document_id` в схеме; в LOB/продукте — в списке vars версии).

---

## 1. Типы

### `varType` (источник / роль)

В схеме и LOB/продукте (домен):

| Значение | Смысл |
|----------|--------|
| `OBJECT` | Узел дерева, контейнер детей. Может иметь `masterDocumentId`. |
| `IN` | Вход с договора по JsonPath (`varPath`). Для metadata-скелета — только листья `IN`. |
| `VAR` | Вычисляемая / промежуточная переменная домена. |
| `MAGIC` | Системная вычисляемая (возраст и т.п.). |
| `TEXT` | Текстовый шаблон; значение — шаблон в `varValue`. Может жить только в LOB (не в схеме). |

Runtime (`PvVarDefinition.VarSourceType`) также знает `CONST`, `COEFFICIENT`, `CALC`, `POLICY`, `COVER` — в основном для калькулятора, не для `mt_attribute_def`.

### `varDataType` (тип значения)

Канон: `STRING` | `NUMBER` | `OBJECT`. Неизвестное при разборе → `STRING`.

### Флаги по уровням

| Поле | Где | Смысл |
|------|-----|--------|
| `defaultState` | схема (`ENABLED`/`DISABLED`) | При создании LOB: `DISABLED` → `isDeleted=true` |
| `isSystem` | схема → LOB → продукт | Системный атрибут |
| `isDeleted` | LOB, продукт | Выключен в этом LOB/версии (soft) |
| `isOptional` | продукт | `false` → авто `NOT_NULL` в SAVE-валидаторах |
| `isTarifFactor` | продукт | `true` → авто `NOT_NULL` в QUOTE-валидаторах |
| `masterDocumentId` | схема, только `OBJECT` | Код мастер-документа (`PARTY` / `ADDRESS` / `DOCUMENT` / …) |
| `varList` | все уровни | Код справочника; на продукте при update может породить `IN_LIST` |

---

## 2. Схема: `mt_attribute_def`

**Сервис:** `SchemaServiceImpl`  
**API:** `SchemaController` (`getAttributes`, `addAttribute`, `updateAttribute`, `deleteAttribute`)  
**DTO:** `LobVar` (обмен), сущность `AttributeDefEntity`

Хранение: таблица `mt_attribute_def`, дерево через `parent_id`.  
`document_id` = код модели (`INSURANCE_CONTRACT`, `PARTY`, `ADDRESS`, `DOCUMENT`, …).

Seed: `PARTY` / `ADDRESS` / `DOCUMENT` — `V3__metadata.sql` (tid=1) → copy DEMO в `V19`.  
`INSURANCE_CONTRACT` — JSON `bootstrap/Metadata/Insurance_contract.json` через `InitialDataBootstrapRunner` (tid=1 и tid=10), как продукты/LOB; админ UI: export/import на `/admin/contract-schema`.  
Новый tenant: `SchemaServiceImpl.newTenantCreated` копирует модели и атрибуты с tid=1.

### Создание (`addAttribute`)

1. AuthZ `TENANT` / `MANAGE`.
2. Обязательны: `varCode`, `varName`, `varType`.
3. `varCode`: `^[a-z][a-zA-Z0-9_-]*$`.
4. Для `IN` — `varPath` не пустой.
5. `masterDocumentId` только при `varType=OBJECT` (иначе 400); пустое → `null`.
6. Если задан `parent_id` — узел должен быть в той же схеме (`tenant` + `document_id`).
7. Save → `lobVar.id` = новый id.
8. **Каскад в LOB/продукты:** `LobService.appendSchemaAttributeAsDeleted` — во все активные LOB tenant’а добавляет var с `isDeleted=true` (если ещё нет); в DEV-версии продуктов этого LOB — `ProductService.addVar` (тоже deleted).

Обновление схемы **не** каскадирует правки полей в существующие LOB/продукты — только add.

### Изменение (`updateAttribute`)

1. Те же валидации code/name/type/path/masterDocumentId.
2. Узел должен существовать в схеме.
3. **`assertNotUnderMasterDocument`:** обход вверх (включая себя). Если у узла или предка задан `masterDocumentId` → 400:  
   `Редактирование возможно только через документ {code}`.
4. Поля переписываются из `LobVar` (`applyLobVarToEntity`).

### Удаление (`deleteAttribute`)

1. Тот же запрет по `masterDocumentId` (обход вверх).
2. Нельзя удалить узел, у которого есть дети (`existsByParentId…`) — сначала дети.
3. Hard delete строки в `mt_attribute_def`.
4. Существующие LOB/продукты **не** чистятся автоматически.

### Import / export

- Export: дерево `ContractSchemaNodeDto` (без id/parent_id в JSON), с `masterDocumentId` / `defaultState`.
- Import: полная замена атрибутов документа; вставка с новыми id; те же правила path/masterDocumentId.

### Metadata JSON

`getAttributesMetadataJson` — скелет договора по листьям `IN` и их `varPath` (JsonPath).  
`OBJECT` нужны только чтобы понять, есть ли у узла дети (лист vs нет).

---

## 3. LOB: `LobModel.mpVars`

**Сервис:** `LobServiceImpl`  
**Хранение:** JSON-поле `pt_lob.lob` → `LobModel`.

### Создание LOB (`create`)

Цель: словарь LOB = схема `INSURANCE_CONTRACT` + особые TEXT из payload.

1. Берётся схема: `schemaService.getAttributes(tenantId, INSURANCE_CONTRACT)`.
2. Для каждого var из payload с `varCode`, найденным в схеме:
   - подставляются `id`, `parent_id`, `isSystem`, `name`, `defaultState` из схемы;
   - если схема `DISABLED` → `isDeleted=true`.
3. Payload-var, которого нет в схеме → `isDeleted=true` (потом отбрасывается логикой ниже, кроме TEXT).
4. Итоговый список = **все** vars схемы:
   - если кода нет в «активных» payload-кодах **или** схема `DISABLED` → `isDeleted=true`;
   - иначе остаётся как в схеме (обычно `isDeleted=false`).
5. Дополнительно в список добавляются payload-`TEXT`, которых нет в схеме (кастомные тексты LOB).
6. `payload.setMpVars(schemaLob)` — сохранение.

Итог: при создании LOB нельзя «придумать» произвольный IN/OBJECT вне схемы; можно выключить (deleted) и добавить свои TEXT.

### Обновление LOB (`update`)

JSON сохраняется как пришёл (включая правки `mpVars` / `isDeleted`).  
Повторной синхронизации со схемой **нет**.  
`syncCoversVars` сейчас закомментирован (генерация cover-vars из `mpCovers`).

### Каскад со схемы (`appendSchemaAttributeAsDeleted`)

Вызывается из `SchemaService.addAttribute`:

1. По всем активным LOB tenant’а: если `varCode` ещё нет → добавить копию с `isDeleted=true`.
2. По DEV-продуктам с этим `lob`: `addVar` с `isDeleted=true`, `isOptional=true` (ошибка «already exists» глушится).

Удаление/правка атрибута в схеме на LOB не распространяется.

---

## 4. Продукт: `ProductVersionModel.vars`

**Сервис:** `ProductServiceImpl`  
**API:** `ProductController.updateVar` / `deleteVar`  
**DTO:** `PvVar` (наследует смысл LobVar + `isOptional`, `isTarifFactor`)

Хранение: JSON версии продукта.

### Создание продукта (первая версия)

1. Берётся LOB по коду.
2. Все `lob.mpVars` копируются в `PvVar` (id/parent_id/type/path/value/isDeleted/…).
3. Если в запросе создания уже был набор `varCode`, то vars LOB, **не** входящие в этот набор, получают `isDeleted=true`.
4. `isTarifFactor=false` по умолчанию.

### Новая DEV-версия (`createVersionFrom` → `mergeProductVarsWithLob`)

1. База = полный словарь **текущего LOB**.
2. Если `varCode` был в PROD/исходной версии — переносятся продуктовые настройки:  
   `isDeleted`, `isTarifFactor`, `isOptional`, `varValue`.
3. Если кода не было в старой версии — `isDeleted=true`, `isTarifFactor=false`.
4. Vars, которых больше нет в LOB, в новую версию **не** попадают.

### `addVar` (internal)

Не в публичном ProductController. Используется каскадом со схемы.

- Только если `varCode` ещё нет; иначе 400.
- Добавляет `PvVar` как есть (обычно уже `isDeleted=true`).
- Транзакция `REQUIRES_NEW`, чтобы сбой не откатил addAttribute схемы.

### `updateVar` (публичный API)

Меняются только продуктовые поля:

- `varValue`, `varList`
- `isDeleted`, `isTarifFactor`, `isOptional`

Структурные поля (`varName`, `varPath`, `varType`, `varDataType`, …) **не** обновляются этим методом.

Побочный эффект — автовалидаторы:

| Условие | Валидатор |
|---------|-----------|
| `varList` не пуст и `varValue` не пуст | SAVE `IN_LIST` (не updatable) |
| `isOptional=false` | SAVE `NOT_NULL` |
| `isTarifFactor=true` | QUOTE `NOT_NULL` |

Старые авто-правила по тому же `varCode` снимаются и создаются заново.

### `deleteVar`

Soft: `isDeleted=true` (строка остаётся в JSON).

---

## 5. Правила обогащения (кратко)

| Событие | Что происходит |
|---------|----------------|
| Seed / new tenant | Копия `mt_attribute_def` (+ contract models) с tid=1 |
| `addAttribute` в схеме | + строка в БД; во все LOB tenant’а var deleted; в DEV-продукты LOB — `addVar` deleted |
| `update`/`delete` в схеме | Только схема (с проверкой master-document); LOB/продукт не трогаются |
| Create LOB | Словарь = схема IC + TEXT из payload; DISABLED/лишнее → deleted |
| Update LOB | Без ресинка со схемой |
| Create product | Копия vars из LOB (+ optional filter deleted) |
| New product version | Merge LOB ∪ настройки старой версии |
| Update product var | Только флаги/value/list + автовалидаторы |
| Delete product var | Soft delete |

---

## 6. Master document

- Колонка `master_document_id` — код другой модели (`PARTY`, `ADDRESS`, `DOCUMENT`, …).
- Заполняется только у `OBJECT`.
- При update/delete атрибута схемы: если у узла или предка есть master → правка запрещена; править нужно в документе с этим кодом.
- Канонические деревья `PARTY` / `ADDRESS` / `DOCUMENT` живут отдельными `document_id` в `mt_attribute_def` (см. V3).

---

## 7. Ключевые файлы

| Слой | Файлы |
|------|--------|
| Схема | `AttributeDefEntity`, `SchemaService` / `SchemaServiceImpl`, `SchemaController`, `AttributeDefaultState` |
| LOB | `LobVar`, `LobModel`, `LobServiceImpl` |
| Продукт | `PvVar`, `ProductVersionModel`, `ProductServiceImpl`, `ProductController` |
| Runtime | `PvVarDefinition`, `VariableContextImpl` |
| SQL | `V1` (таблица), `V3` (PARTY/ADDRESS/DOCUMENT), `V19` (copy → DEMO) |
| JSON seed | `bootstrap/Metadata/Insurance_contract.json` (`InitialDataBootstrapRunner`) |

---

## 8. Практические следствия

1. Новый атрибут договора сначала заводят в схеме → он появится в LOB/DEV-продуктах как **выключенный**; включение — на LOB (`isDeleted=false`) и/или на продукте.
2. Структуру (`path`, `type`, дерево) меняют в схеме (если не под master-document); продукт правит только поведение версии.
3. TEXT-шаблоны можно держать на LOB без строки в схеме.
4. Cover-специфичные vars (`co_{code}_…`) задуманы через `syncCoversVars`, но на create/update LOB сейчас не вызываются.
