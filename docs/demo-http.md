# Запросы и ответы при проверке сервиса

Это запросы из прогона `JarDemoIT`. Тест поднял собранный JAR с пятью готовыми пользователями. Чтобы повторить проверку, откройте [инструкцию](TESTING.md).

Процесс Java 26972, адрес http://127.0.0.1:37783

## Регистрация и приглашения

```http
GET /api/me/referral-code
X-User-Id: 1

HTTP 200
{"referralCode":"DEMO0001"}
```

```http
GET /api/me/referral-code
X-User-Id: 1

HTTP 200
{"referralCode":"DEMO0001"}
```

```http
POST /api/users
Content-Type: application/json

{"login":"user6","referralCode":"ZZZZ9999"}

HTTP 400
{"error":{"message":"Неверный реферальный код","code":"INVALID_REFERRAL_CODE"}}
```

```http
POST /api/users
Content-Type: application/json

{"login":"user6","referralCode":"DEMO0001"}

HTTP 200
{"id":6,"login":"user6","referralCode":"FKY2P0N5","inviterId":1}
```

```http
GET /api/me/referral-code
X-User-Id: 6

HTTP 200
{"referralCode":"FKY2P0N5"}
```

```http
GET /api/me/invited-users
X-User-Id: 1

HTTP 200
{"count":1,"items":[{"id":6,"login":"user6"}]}
```

```http
GET /api/me/invited-users
X-User-Id: 2

HTTP 200
{"count":0,"items":[]}
```

```http
GET /api/me/friends
X-User-Id: 1

HTTP 200
{"items":[]}
```

```http
GET /api/me/friends
X-User-Id: 6

HTTP 200
{"items":[]}
```

```http
POST /api/users
Content-Type: application/json

{"login":"user7"}

HTTP 200
{"id":7,"login":"user7","referralCode":"WXUI14Z7","inviterId":null}
```

```http
POST /api/users
Content-Type: application/json

{"login":"user7"}

HTTP 409
{"error":{"message":"Этот логин уже занят","code":"LOGIN_ALREADY_EXISTS"}}
```

## Ошибки в запросах

```http
GET /api/friend-requests/incoming

HTTP 401
{"error":{"message":"Укажите ID существующего пользователя в X-User-Id","code":"INVALID_USER_ID"}}
```

```http
GET /api/friend-requests/incoming
X-User-Id: 999

HTTP 401
{"error":{"message":"Укажите ID существующего пользователя в X-User-Id","code":"INVALID_USER_ID"}}
```

```http
POST /api/friend-requests
X-User-Id: 2
Content-Type: application/json

{"recipientId":2}

HTTP 400
{"error":{"message":"Нельзя отправить заявку самому себе","code":"CANNOT_FRIEND_SELF"}}
```

```http
POST /api/friend-requests
X-User-Id: 2
Content-Type: application/json

{"recipientId":999}

HTTP 404
{"error":{"message":"Пользователь не найден","code":"USER_NOT_FOUND"}}
```

## Как приходят заявки в друзья

```http
POST /api/friend-requests
X-User-Id: 2
Content-Type: application/json

{"recipientId":3}

HTTP 200
{"id":1,"senderId":2,"recipientId":3,"status":"pending"}
```

```http
POST /api/friend-requests
X-User-Id: 2
Content-Type: application/json

{"recipientId":3}

HTTP 200
{"id":1,"senderId":2,"recipientId":3,"status":"pending"}
```

```http
GET /api/friend-requests/incoming
X-User-Id: 3

HTTP 200
{"items":[{"id":1,"senderId":2,"recipientId":3,"status":"pending"}]}
```

```http
GET /api/friend-requests/incoming
X-User-Id: 2

HTTP 200
{"items":[]}
```

```http
POST /api/friend-requests/1/accept
X-User-Id: 4

HTTP 403
{"error":{"message":"У пользователя нет права выполнить это действие","code":"FORBIDDEN"}}
```

```http
POST /api/friend-requests
X-User-Id: 3
Content-Type: application/json

{"recipientId":2}

HTTP 409
{"error":{"message":"Уже есть открытая встречная заявка","code":"OPPOSITE_REQUEST_PENDING"}}
```

## Что происходит при отклонении и принятии

```http
POST /api/friend-requests/1/reject
X-User-Id: 3

HTTP 200
{"id":1,"senderId":2,"recipientId":3,"status":"rejected"}
```

```http
POST /api/friend-requests/1/reject
X-User-Id: 3

HTTP 200
{"id":1,"senderId":2,"recipientId":3,"status":"rejected"}
```

```http
POST /api/friend-requests/1/accept
X-User-Id: 3

HTTP 409
{"error":{"message":"Решение по заявке уже принято","code":"REQUEST_STATUS_CONFLICT"}}
```

```http
POST /api/friend-requests
X-User-Id: 2
Content-Type: application/json

{"recipientId":3}

HTTP 200
{"id":2,"senderId":2,"recipientId":3,"status":"pending"}
```

```http
POST /api/friend-requests/2/accept
X-User-Id: 3

HTTP 200
{"id":2,"senderId":2,"recipientId":3,"status":"accepted"}
```

```http
POST /api/friend-requests/2/accept
X-User-Id: 3

HTTP 200
{"id":2,"senderId":2,"recipientId":3,"status":"accepted"}
```

```http
GET /api/friend-requests/incoming
X-User-Id: 3

HTTP 200
{"items":[]}
```

```http
POST /api/friend-requests
X-User-Id: 3
Content-Type: application/json

{"recipientId":2}

HTTP 409
{"error":{"message":"Пользователи уже друзья","code":"ALREADY_FRIENDS"}}
```

```http
POST /api/friend-requests
X-User-Id: 4
Content-Type: application/json

{"recipientId":5}

HTTP 200
{"id":3,"senderId":4,"recipientId":5,"status":"pending"}
```

```http
GET /api/me/friends
X-User-Id: 2

HTTP 200
{"items":[{"id":3,"login":"user3"}]}
```

```http
GET /api/me/friends
X-User-Id: 3

HTTP 200
{"items":[{"id":2,"login":"user2"}]}
```

Перед остановкой в SQLite сохранены заявки [[1, 2, 3, rejected], [2, 2, 3, accepted], [3, 4, 5, pending]] и дружба U2 ↔ U3.

## Что сохранилось после перезапуска

Процесс Java 18276, адрес http://127.0.0.1:37788

```http
GET /api/friend-requests/incoming
X-User-Id: 5

HTTP 200
{"items":[{"id":3,"senderId":4,"recipientId":5,"status":"pending"}]}
```

```http
POST /api/friend-requests/2/accept
X-User-Id: 3

HTTP 200
{"id":2,"senderId":2,"recipientId":3,"status":"accepted"}
```

```http
GET /api/me/referral-code
X-User-Id: 1

HTTP 200
{"referralCode":"DEMO0001"}
```

```http
GET /api/me/invited-users
X-User-Id: 1

HTTP 200
{"items":[{"id":6,"login":"user6"}],"count":1}
```

```http
GET /api/me/friends
X-User-Id: 2

HTTP 200
{"items":[{"id":3,"login":"user3"}]}
```

```http
GET /api/me/friends
X-User-Id: 3

HTTP 200
{"items":[{"id":2,"login":"user2"}]}
```

После перезапуска совпали семь пользователей с кодами, приглашение, три заявки и одна дружба.

## Как удалить друга и сохранить приглашение

```http
POST /api/friend-requests
X-User-Id: 1
Content-Type: application/json

{"recipientId":6}

HTTP 200
{"id":4,"senderId":1,"recipientId":6,"status":"pending"}
```

```http
POST /api/friend-requests/4/accept
X-User-Id: 6

HTTP 200
{"id":4,"senderId":1,"recipientId":6,"status":"accepted"}
```

```http
GET /api/me/friends
X-User-Id: 1

HTTP 200
{"items":[{"id":6,"login":"user6"}]}
```

```http
GET /api/me/friends
X-User-Id: 6

HTTP 200
{"items":[{"id":1,"login":"user1"}]}
```

```http
DELETE /api/me/friends/1
X-User-Id: 6

HTTP 204

```

```http
DELETE /api/me/friends/1
X-User-Id: 6

HTTP 204

```

```http
POST /api/friend-requests/4/accept
X-User-Id: 6

HTTP 200
{"id":4,"senderId":1,"recipientId":6,"status":"accepted"}
```

```http
GET /api/me/friends
X-User-Id: 1

HTTP 200
{"items":[]}
```

```http
GET /api/me/friends
X-User-Id: 6

HTTP 200
{"items":[]}
```

```http
GET /api/me/invited-users
X-User-Id: 1

HTTP 200
{"items":[{"id":6,"login":"user6"}],"count":1}
```

Дружба U1 и U6 удалена. Приглашение U1 → U6 и другая дружба остались в SQLite.
