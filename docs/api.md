# REST API

Приложение отвечает на `http://127.0.0.1:8080`. JSON передаётся в UTF-8. Для запросов с телом укажите `Content-Type: application/json`. Регистрация открыта. Для остальных операций нужен ровно один заголовок `X-User-Id` с положительным ID существующего пользователя.

## Операции

| Метод и путь | Тело запроса | Успешный ответ |
| --- | --- | --- |
| `POST /api/users` | `{"login":"user6"}` или `{"login":"user6","referralCode":"DEMO0001"}` | `200`, объект с `id`, `login`, `referralCode` и `inviterId` |
| `GET /api/me/referral-code` | — | `200`, `{"referralCode":"DEMO0001"}` |
| `GET /api/me/invited-users` | — | `200`, `{"count":1,"items":[{"id":6,"login":"user6"}]}` |
| `POST /api/friend-requests` | `{"recipientId":3}` | `200`, заявка со статусом `pending` |
| `GET /api/friend-requests/incoming` | — | `200`, `{"items":[...]}` с ожидающими решения заявками получателя |
| `POST /api/friend-requests/{requestId}/accept` | — | `200`, заявка со статусом `accepted` |
| `POST /api/friend-requests/{requestId}/reject` | — | `200`, заявка со статусом `rejected` |
| `GET /api/me/friends` | — | `200`, `{"items":[{"id":3,"login":"user3"}]}` |
| `DELETE /api/me/friends/{friendId}` | — | `204`, пустое тело, в том числе при повторном вызове |

Пример заявки: `{"id":1,"senderId":2,"recipientId":3,"status":"pending"}`. Списки упорядочены по ID. При отсутствии элементов `items` — пустой массив. Для регистрации без приглашения можно опустить `referralCode` или передать `null`. В этом случае `inviterId` равен `null`. Код состоит из восьми заглавных латинских букв и цифр.

## Ошибки

Ответ содержит одно поле `error` с полями `code` и `message`. Пример: `{"error":{"code":"LOGIN_ALREADY_EXISTS","message":"Этот логин уже занят"}}`.

| HTTP | Код | Когда возвращается |
| --- | --- | --- |
| 400 | `INVALID_REQUEST` | Некорректный JSON, поле или ID в пути |
| 400 | `INVALID_REFERRAL_CODE` | Неизвестный код или строка неправильного формата |
| 400 | `CANNOT_FRIEND_SELF` | Заявка самому себе |
| 401 | `INVALID_USER_ID` | Заголовок отсутствует, повторяется или не определяет существующего пользователя |
| 403 | `FORBIDDEN` | Заявку решает другой пользователь |
| 404 | `USER_NOT_FOUND` | Получатель новой заявки отсутствует |
| 404 | `FRIEND_REQUEST_NOT_FOUND` | Заявка отсутствует |
| 404 | `ROUTE_NOT_FOUND` | Маршрут отсутствует |
| 405 | `METHOD_NOT_ALLOWED` | Для маршрута указан другой метод. Допустимые методы перечислены в `Allow` |
| 409 | `LOGIN_ALREADY_EXISTS` | Логин уже занят |
| 409 | `ALREADY_FRIENDS` | Пользователи уже друзья |
| 409 | `OPPOSITE_REQUEST_PENDING` | Ожидает решения встречная заявка |
| 409 | `REQUEST_STATUS_CONFLICT` | Попытка изменить уже принятое решение на противоположное |
| 500 | `INTERNAL_ERROR` | Внутренняя ошибка сервиса |

[Примеры реальных запросов и ответов](demo-http.md)
