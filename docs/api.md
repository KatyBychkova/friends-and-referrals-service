# Запросы к серверу

Адрес по умолчанию — `http://127.0.0.1:8080`. Для запроса с JSON укажите `Content-Type: application/json`. При регистрации ID не нужен. В остальных запросах передавайте заголовок `X-User-Id` с ID своего пользователя. Сервер ищет этого пользователя в базе.

## Маршруты

| Запрос | Что передать | Что вернётся |
| --- | --- | --- |
| `POST /api/users` | `{"login":"user6"}` или `{"login":"user6","referralCode":"DEMO0001"}` | `200`, поля `id`, `login`, `referralCode` и `inviterId` |
| `GET /api/me/referral-code` | — | `200`, например `{"referralCode":"DEMO0001"}` |
| `GET /api/me/invited-users` | — | `200`, например `{"count":1,"items":[{"id":6,"login":"user6"}]}` |
| `POST /api/friend-requests` | `{"recipientId":3}` | `200`, заявка со статусом `pending` |
| `GET /api/friend-requests/incoming` | — | `200`, список ожидающих заявок в поле `items` |
| `POST /api/friend-requests/{requestId}/accept` | ID заявки в адресе | `200`, заявка со статусом `accepted` |
| `POST /api/friend-requests/{requestId}/reject` | ID заявки в адресе | `200`, заявка со статусом `rejected` |
| `GET /api/me/friends` | — | `200`, например `{"items":[{"id":3,"login":"user3"}]}` |
| `DELETE /api/me/friends/{friendId}` | ID друга в адресе | `204` без тела. Повторный запрос тоже вернёт `204` |

У заявки есть ID, отправитель, получатель и статус. Например, `{"id":1,"senderId":2,"recipientId":3,"status":"pending"}`. Элементы списков идут по возрастанию ID. В пустом списке вернётся `"items":[]`.

Если регистрируетесь без приглашения, опустите `referralCode` или передайте `null`. В ответе `inviterId` будет равен `null`. Код состоит из восьми заглавных латинских букв и цифр.

## Ошибки

Сервер возвращает код ошибки и понятное сообщение внутри `error`. Например:

```json
{"error":{"code":"LOGIN_ALREADY_EXISTS","message":"Этот логин уже занят"}}
```

| HTTP | Код | Когда приходит |
| --- | --- | --- |
| 400 | `INVALID_REQUEST` | Ошибка в JSON, значении поля или ID в адресе |
| 400 | `INVALID_REFERRAL_CODE` | Код неизвестен или записан неверно |
| 400 | `CANNOT_FRIEND_SELF` | Пользователь отправил заявку себе |
| 401 | `INVALID_USER_ID` | Заголовок с ID пропущен, повторяется или в нём нет ID существующего пользователя |
| 403 | `FORBIDDEN` | Заявку пытается принять или отклонить человек, которому её не отправляли |
| 404 | `USER_NOT_FOUND` | Пользователя с ID получателя нет |
| 404 | `FRIEND_REQUEST_NOT_FOUND` | Заявки с таким ID нет |
| 404 | `ROUTE_NOT_FOUND` | Адрес не поддерживается |
| 405 | `METHOD_NOT_ALLOWED` | Для адреса указан другой метод. Поддерживаемые методы перечислены в `Allow` |
| 409 | `LOGIN_ALREADY_EXISTS` | Такой логин уже занят |
| 409 | `ALREADY_FRIENDS` | Пользователи уже друзья |
| 409 | `OPPOSITE_REQUEST_PENDING` | У этой пары уже ждёт ответа встречная заявка |
| 409 | `REQUEST_STATUS_CONFLICT` | Кто-то пытается поменять принятое решение на противоположное |
| 500 | `INTERNAL_ERROR` | При обработке запроса на сервере произошла ошибка |

[Ответы работающего приложения](demo-http.md)
