# Заявки в друзья и перезапуск JAR

Процесс Java 19680, адрес http://127.0.0.1:12149

## Проверка прав и адресата

```http
GET /api/friend-requests/incoming

HTTP 401
{"error":{"code":"INVALID_USER_ID","message":"Укажите ID существующего пользователя в X-User-Id"}}
```

```http
GET /api/friend-requests/incoming
X-User-Id: 999

HTTP 401
{"error":{"code":"INVALID_USER_ID","message":"Укажите ID существующего пользователя в X-User-Id"}}
```

```http
POST /api/friend-requests
X-User-Id: 2
Content-Type: application/json

{"recipientId":2}

HTTP 400
{"error":{"code":"CANNOT_FRIEND_SELF","message":"Нельзя отправить заявку самому себе"}}
```

```http
POST /api/friend-requests
X-User-Id: 2
Content-Type: application/json

{"recipientId":999}

HTTP 404
{"error":{"code":"USER_NOT_FOUND","message":"Пользователь не найден"}}
```

## Отправка, повтор и встречная заявка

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
{"error":{"code":"FORBIDDEN","message":"У пользователя нет права выполнить это действие"}}
```

```http
POST /api/friend-requests
X-User-Id: 3
Content-Type: application/json

{"recipientId":2}

HTTP 409
{"error":{"code":"OPPOSITE_REQUEST_PENDING","message":"Уже есть открытая встречная заявка"}}
```

## Отклонение, новая заявка и принятие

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
{"error":{"code":"REQUEST_STATUS_CONFLICT","message":"Решение по заявке уже принято"}}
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
{"error":{"code":"ALREADY_FRIENDS","message":"Пользователи уже друзья"}}
```

```http
POST /api/friend-requests
X-User-Id: 4
Content-Type: application/json

{"recipientId":5}

HTTP 200
{"id":3,"senderId":4,"recipientId":5,"status":"pending"}
```

Перед остановкой в SQLite сохранены заявки [[1, 2, 3, rejected], [2, 2, 3, accepted], [3, 4, 5, pending]] и дружба U2 ↔ U3.

## Запуск нового процесса с тем же файлом SQLite

Процесс Java 13228, адрес http://127.0.0.1:12152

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

Проверка пройдена. Совпали пять пользователей с кодами, три заявки и одна дружба.
