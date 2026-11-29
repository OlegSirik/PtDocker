# PtFrontTest

Один Spring Boot: Angular + Taiga UI и BFF. Страницы: вход, поиск продуктов, редактирование версии продукта. Котировки по-прежнему доступны через `POST /bff/quotes`.

Интерфейс: `ui/` (Angular 19, Taiga UI 5). В контейнере `npm run build` кладёт статику в jar. Локально UI: `cd ui && npm start` (http://localhost:4200, прокси `/bff` на `:8081`).

```
Browser → Spring Boot (:8081)
            ├─ static UI
            └─ /bff/*  →  PoliTechAPI
```

Токен хранится в серверной сессии (cookie `PTFTSESSION`).

## Конфиг

| Переменная | Назначение | По умолчанию |
|---|---|---|
| `POLITECH_API_URL` | URL PoliTechAPI | `http://host.docker.internal:8080` |
| `PORT` | Порт приложения | `8081` |
| `PT_FRONT_TEST_PORT` | Порт на хосте | `8081` |

## Запуск

```bash
cd PtFrontTest
docker compose up -d --build
```

UI: http://localhost:8081

## Локально

BFF на порту 8081, UI отдельно:

```bash
cd ui
npm start
```
