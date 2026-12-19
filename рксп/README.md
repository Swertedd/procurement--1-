# Procurement — управление закупками и поставщиками (вариант №3)

Spring Boot 4.1.1, Java 17, Maven, PostgreSQL, JWT в cookie, Swagger, Caffeine, Apache POI.
Структура и стиль — как в учебном проекте `equiprent` (пакеты `controller`, `service`, `repository`,
`model`, `dto`, `exception`, `jwt`, `config`, `report`, `scheduler`).

## Запуск

1. База: `docker compose up -d` (PostgreSQL 16, БД/пользователь/пароль: `procurement`).
   Если PostgreSQL установлен локально — создайте БД `procurement`, а логин/пароль задайте
   переменными `DB_USERNAME` / `DB_PASSWORD`.
2. Приложение: `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`)
   или запустить `ProcurementApplication` из IDE.
3. Swagger: http://localhost:8081/swagger-ui/index.html

При первом запуске создаются пользователи (логин = пароль) и 6 поставщиков:

| логин   | роль    | что может                                                                 |
|---------|---------|---------------------------------------------------------------------------|
| user    | USER    | создавать заявки, смотреть заявки, предложения и поставщиков              |
| manager | MANAGER | всё выше + вносить предложения, выбирать, принимать поставки, импорт, отчёты, добавлять поставщиков |
| admin   | ADMIN   | то же, что manager                                                        |

Вход: `POST /api/auth/login` с телом `{"username":"manager","password":"manager"}` — токены кладутся в cookie.

## API

| метод и путь | назначение | права |
|---|---|---|
| `POST /api/procurement-requests` | создать заявку (`itemDescription`, `quantity`, `neededBy`) | REQUEST:WRITE |
| `GET /api/procurement-requests?status=` | список заявок с фильтром по статусу, постранично | REQUEST:READ |
| `POST /api/procurement-requests/{id}/quotes` | добавить предложение (`supplierId`, `pricePerUnit`, `leadTimeDays`) | ORDER:WRITE |
| `GET /api/procurement-requests/{id}/quotes` | предложения по заявке, от дешёвого к дорогому (для сравнения) | REQUEST:READ |
| `PUT /api/procurement-requests/{id}/select-quote/{quoteId}` | выбрать предложение, создать `PurchaseOrder` | ORDER:WRITE |
| `PUT /api/purchase-orders/{id}/receive` | зафиксировать поставку, пересчитать рейтинг | ORDER:WRITE |
| `GET /api/suppliers?sortBy=reliabilityScore` | рейтинг поставщиков (`reliabilityScore` или `name`) | SUPPLIER:READ |
| `POST /api/suppliers` | добавить поставщика (`name`, `contactInfo`) | SUPPLIER:WRITE |
| `GET /api/reports/suppliers/export?format=xlsx` | сводный отчёт + тепловая карта (Excel) | REPORT:READ |
| `POST /api/purchase-orders/import` | импорт истории закупок из CSV | ORDER:WRITE |
| `GET /api/reports/stream` | SSE-лента уведомлений | авторизован |

## Как всё работает

Статусы заявки: `OPEN` → (первое предложение) `QUOTES_COLLECTED` → (выбор предложения) `ORDERED` → (приёмка) `CLOSED`.
Предложения можно вносить только пока заявка `OPEN` или `QUOTES_COLLECTED`; один поставщик — одно предложение на заявку.

`select-quote`: предложение помечается `selected`, создаётся заказ: `orderedAt` = сегодня,
`expectedDeliveryDate` = сегодня + `leadTimeDays`, статус `PENDING`.

`receive` (тело: `receivedQuantity` — обязательно; `actualDeliveryDate` — по умолчанию сегодня;
`actualPricePerUnit` — по умолчанию равна заявленной): заказ → `DELIVERED`, заявка → `CLOSED`,
в ответе `quantityMatches` (совпало ли принятое количество с запрошенным), рейтинг поставщика пересчитывается.

### Рейтинг поставщика (0..5)

```
рейтинг = 5 * (0.6 * доля поставок в срок + 0.4 * соответствие цены заявленной)
соответствие цены по заказу = max(0, 1 - |факт - заявлено| / заявлено)
```
Считается по всем полученным заказам поставщика (среднее). Пока поставок нет — рейтинг 3.0.
Поставка «в срок», если `actualDeliveryDate <= expectedDeliveryDate`.

### Дополнительно

* **Уведомление о просрочке.** Раз в минуту (`app.procurement.overdue-check-rate-ms`) планировщик ищет заказы
  `PENDING`, у которых `expectedDeliveryDate` прошла, а `actualDeliveryDate` пуста, переводит их в `DELAYED`,
  пишет предупреждение в лог и шлёт SSE-событие `delivery-overdue` (в нём поле `responsible` — автор заявки).
* **Excel-отчёт.** Лист «Поставщики»: поставок, % в срок, средний срок поставки, отклонение цены, средняя цена, рейтинг.
  Лист «Тепловая карта»: надёжность (зеленее — лучше) и средняя цена (краснее — дороже). После формирования
  приходит SSE-событие `report-ready`.
* **Импорт истории из CSV** (`history.csv` — пример). Колонки:
  `supplierName,itemDescription,quantity,quotedPricePerUnit,actualPricePerUnit,orderedAt,expectedDeliveryDate,actualDeliveryDate`
  (даты `2026-03-15`). Каждая строка — завершённая закупка. Неизвестный поставщик создаётся. Ошибки по строкам
  возвращаются в ответе, остальные строки импортируются. После импорта рейтинги пересчитываются.

## Порядок проверки

1. Войти как `manager`, `GET /api/suppliers` — 6 поставщиков.
2. `POST /api/purchase-orders/import` с файлом `history.csv` — рейтинги изменятся (`GET /api/suppliers`).
3. `POST /api/procurement-requests` — `{"itemDescription":"Мука","quantity":100,"neededBy":"2027-12-31"}`.
4. `POST /api/procurement-requests/1/quotes` для нескольких поставщиков; `GET .../quotes` — сравнить.
5. `PUT /api/procurement-requests/1/select-quote/{quoteId}` — создан заказ.
6. `PUT /api/purchase-orders/1/receive` — `{"receivedQuantity":100,"actualPricePerUnit":46.5}`; рейтинг пересчитан.
7. `GET /api/reports/suppliers/export?format=xlsx` — скачать отчёт.
8. Просрочка: в БД `update purchase_orders set expected_delivery_date = current_date - 3 where id = 2;`
   (для заказа в статусе `PENDING`) — через минуту придёт `delivery-overdue`.

## SSE

Открыть Swagger под `manager`, в консоли браузера вставить `scripts/check-sse.js` — выведутся события
`report-ready` и `delivery-overdue`.

## Что добавлено к моделям из задания

В `PurchaseOrder` добавлены `receivedQuantity` и `actualPricePerUnit` — без них нельзя ни зафиксировать
соответствие количеству, ни посчитать отклонение итоговой цены от заявленной.
