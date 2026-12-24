# Новые ручки

Существующие CRUD платформы не меняются. Workbench продолжает использовать `/admin/products`, `/admin/lobs`, `/admin/calculators`, `/admin/rules`, `/admin/refdicts`.

## Платформа: Operations API

Контроллер в `pt-launcher`, путь `/api/v1/{tenantCode}/admin/operations`.

- `GET /api/v1/{tenantCode}/admin/operations` — каталог операций текущего пользователя.
- `GET /api/v1/{tenantCode}/admin/operations/{operationId}` — одна `BusinessOperationDefinition`.
- `POST /api/v1/{tenantCode}/admin/operations/{operationId}` — исполнение операции.

Отдельный URL на каждую бизнес-операцию не создаётся. `operationId` передаётся в пути.

Операции первого прогона:

- `getOperationCatalog`
- `listProductGroups`
- `getProductGroupContext`
- `createProductDraft`
- `getProductContext`
- `applyProductChanges`
- `validateProduct`
- `calculateTestQuote`
- `publishProductVersion`

## pt-mcp: транспорт MCP

- `POST /api/v1/{tenantCode}/mcp` — Streamable HTTP MCP.

`pt-mcp` вызывает платформу по HTTP:

- `GET /api/v1/{tenantCode}/admin/operations`
- `POST /api/v1/{tenantCode}/admin/operations/{operationId}`

JWT клиента передаётся без изменений. Доменных сервисов в `pt-mcp` нет.

## Диалог внутреннего агента

- `POST /api/v1/{tenantCode}/admin/products/agent`

Браузер MCP не вызывает. Сервер вызывает LLM тенанта и те же операции каталога.

## Поток

```text
MCP client
  POST /api/v1/{tenant}/mcp
    -> pt-mcp
      GET  /admin/operations
      POST /admin/operations/{operationId}

Диалог UI
  POST /admin/products/agent
    -> launcher agent
      OperationService / admin/operations

Workbench
  существующие CRUD
```
