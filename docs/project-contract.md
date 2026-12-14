# Стартовый проектный контракт

Команда № 10 «Ученые пельмени» · Кейс № 1 «Сервис друзей и реферальных приглашений»

Это рабочее предложение для старта. По нему можно параллельно делать каркас, пользователей, заявки, дружбу и тесты. Если понадобится поменять маршрут, поле JSON или схему, обновляем этот документ вместе с кодом, который использует прежний вариант.

## Стек и сборка

- **Java 17 и Maven 3.9**, один Maven-модуль с `pom.xml` в корне. Компиляция с `release=17` и кодировкой UTF-8.
- **HTTP** — встроенный `com.sun.net.httpserver.HttpServer`. Катя регистрирует общий обработчик `/api/` и разбирает внутри него точный путь и метод. Для первой версии достаточно одного рабочего потока и одного процесса сервиса. [Документация HttpServer](https://docs.oracle.com/en/java/javase/17/docs/api/jdk.httpserver/com/sun/net/httpserver/HttpServer.html)
- **JSON** — `com.fasterxml.jackson.core:jackson-databind`. **Данные** — JDBC и файловая SQLite через `org.xerial:sqlite-jdbc`. Для проверки достаточно JDK, Maven и HTTP-клиента. [Драйвер SQLite JDBC](https://github.com/xerial/sqlite-jdbc#usage)
- **Тесты** — `org.junit.jupiter:junit-jupiter`, Maven Surefire и встроенный `java.net.http.HttpClient` для сквозных проверок.

Команды после добавления каркаса. Maven Shade на этапе `package` собирает JAR с зависимостями, `Main-Class` равен `ru.mephi.hackathon.friends.Main`, имя артефакта задано через `build.finalName`. В Shade нужны `ManifestResourceTransformer` для точки входа и `ServicesResourceTransformer` для регистрации JDBC-драйвера. [Исполняемый JAR в Maven](https://maven.apache.org/plugins/maven-shade-plugin/examples/executable-jar.html), [объединение регистраций сервисов](https://maven.apache.org/plugins/maven-shade-plugin/examples/resource-transformers.html#ServicesResourceTransformer)

```sh
mvn clean verify
java -jar target/friends-and-referrals-service.jar
```

По умолчанию сервер доступен на `http://127.0.0.1:8080`, база — `./data/friends.sqlite`. Порт и путь к БД задаются через `PORT` и `DB_PATH`. При первом запуске приложение создаёт каталог для файла и применяет схему. Для перезапуска используется тот же файл. Каталог `data/` добавляем в `.gitignore` вместе с каркасом.

## Структура репозитория

```text
pom.xml                                    # Катя — сборка и зависимости
src/main/java/ru/mephi/hackathon/friends/
  Main.java                                # Катя — запуск и сборка компонентов
  http/                                    # Катя — маршрутизация, X-User-Id, JSON и ошибки
  users/                                   # Кристина — регистрация, коды и приглашённые
  requests/                                # Даниил — заявки и смена статуса
  friends/                                 # Константин — список и удаление дружбы, запись пары
  db/                                      # Константин — JDBC-подключение и инициализация
src/main/resources/db/schema.sql            # Константин — общая схема SQLite
src/test/java/ru/mephi/hackathon/friends/    # Дилара — сквозные проверки
docs/                                      # Контракт, примеры HTTP и материалы к проверке
README.md                                  # Дилара — инструкция по запуску и демонстрации
```

HTTP-обработчики читают JSON и передают параметры сервисам. Сервисы применяют правила кейса и управляют транзакциями. Репозитории выполняют SQL с параметрами через `PreparedStatement`. Пакеты можно делать в отдельных ветках одной кодовой базы.

## REST API

`POST /api/users` открытый. Во всех остальных запросах передаём `X-User-Id`, например `X-User-Id: 2`. Общий обработчик проверяет, что ID положительный и пользователь существует. Если заголовок отсутствует или не распознан, ответ `401`. В `/me` текущий пользователь всегда определяется заголовком.

ID пользователей и заявок — положительные числа (`long` в Java, `INTEGER` в SQLite, целое число в JSON). Статусы заявок в JSON и БД — `pending`, `accepted`, `rejected`. Если у запроса или ответа есть тело, используем JSON в UTF-8 и `Content-Type: application/json`. Пустой список возвращаем как `{"items":[]}`, а пустой список приглашённых как `{"count":0,"items":[]}`. Списки сортируем по `id` по возрастанию.

| Метод и путь | Тело запроса | Успешный ответ | Блок |
| --- | --- | --- | --- |
| `POST /api/users` | `{"login":"user6","referralCode":"DEMO0001"}` | `200` · `{"id":6,"login":"user6","referralCode":"K3Q7T2XA","inviterId":1}` | Кристина |
| `GET /api/me/referral-code` | — | `200` · `{"referralCode":"DEMO0001"}` | Кристина |
| `GET /api/me/invited-users` | — | `200` · `{"count":1,"items":[{"id":6,"login":"user6"}]}` | Кристина |
| `POST /api/friend-requests` | `{"recipientId":3}` | `200` · `{"id":1,"senderId":2,"recipientId":3,"status":"pending"}` | Даниил |
| `GET /api/friend-requests/incoming` | — | `200` · `{"items":[{"id":1,"senderId":2,"recipientId":3,"status":"pending"}]}` | Даниил |
| `POST /api/friend-requests/{requestId}/accept` | — | `200` · `{"id":1,"senderId":2,"recipientId":3,"status":"accepted"}` | Даниил + Константин |
| `POST /api/friend-requests/{requestId}/reject` | — | `200` · `{"id":1,"senderId":2,"recipientId":3,"status":"rejected"}` | Даниил |
| `GET /api/me/friends` | — | `200` · `{"items":[{"id":3,"login":"user3"}]}` | Константин |
| `DELETE /api/me/friends/{friendId}` | — | `204` · без тела, в том числе при повторе | Константин |

Для регистрации без приглашения отправляем `{"login":"user6"}`. `referralCode: null` в запросе тоже означает регистрацию без приглашения. В обоих случаях ответ содержит новый код и `"inviterId":null`. `login` обязателен, пробелы по краям удаляем, пустой результат отклоняем. Уникальность логина проверяем с учётом регистра. Код приглашения при передаче должен соответствовать `[A-Z0-9]{8}`.

### Единый формат ошибок

```json
{"error":{"code":"LOGIN_ALREADY_EXISTS","message":"Этот логин уже занят"}}
```

| HTTP | `error.code` | Когда |
| --- | --- | --- |
| 400 | `INVALID_REQUEST` | Некорректный JSON, пустой логин, неверный тип поля или ID в пути или теле |
| 400 | `INVALID_REFERRAL_CODE` | Код передан строкой, но имеет неверный формат или отсутствует в базе |
| 400 | `CANNOT_FRIEND_SELF` | Отправитель и получатель совпадают |
| 401 | `INVALID_USER_ID` | Заголовок `X-User-Id` отсутствует, содержит неверный ID или пользователя с таким ID нет |
| 403 | `FORBIDDEN` | Заявку решает пользователь, которому она не адресована |
| 404 | `USER_NOT_FOUND` | Получатель новой заявки не существует |
| 404 | `FRIEND_REQUEST_NOT_FOUND` | Указанной заявки нет |
| 409 | `LOGIN_ALREADY_EXISTS` | Логин уже занят |
| 409 | `ALREADY_FRIENDS` | Пользователи уже друзья |
| 409 | `OPPOSITE_REQUEST_PENDING` | Есть открытая встречная заявка |
| 409 | `REQUEST_STATUS_CONFLICT` | Запрошено решение, противоположное уже принятому |
| 500 | `INTERNAL_ERROR` | Неожиданная ошибка приложения. Подробности пишем в лог сервера |

## Схема SQLite для Константина

- `users.inviter_id` — ссылка на пригласившего пользователя. Она заполняется при регистрации. Список приглашённых выбирается по `inviter_id`, а `count` равен числу записей в списке.
- `friend_requests` — история направленных заявок, включая все принятые и отклонённые. Частичный уникальный индекс оставляет максимум одну открытую заявку на пару в любом направлении. [Индексы по выражениям](https://www.sqlite.org/expridx.html), [частичные уникальные индексы](https://www.sqlite.org/partialindex.html#unique_partial_indexes)
- `friendships` — одна строка на активную дружбу. В `user_low_id` кладём меньший ID, в `user_high_id` больший. Для списка друга берём ID с противоположной стороны каждой строки, где текущий пользователь стоит с любой стороны, и подставляем логин из `users`.

`Database.open()` включает `PRAGMA foreign_keys = ON` на каждом соединении сразу после открытия. Схему применяем при запуске до обработки HTTP-запросов. [Внешние ключи SQLite](https://www.sqlite.org/foreignkeys.html#fk_enable)

```sql
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY CHECK (id > 0),
    login TEXT COLLATE BINARY NOT NULL UNIQUE CHECK (length(login) > 0),
    referral_code TEXT NOT NULL UNIQUE
        CHECK (length(referral_code) = 8 AND referral_code NOT GLOB '*[^A-Z0-9]*'),
    inviter_id INTEGER REFERENCES users(id),
    CHECK (inviter_id IS NULL OR inviter_id <> id)
);

CREATE TABLE IF NOT EXISTS friend_requests (
    id INTEGER PRIMARY KEY CHECK (id > 0),
    sender_id INTEGER NOT NULL REFERENCES users(id),
    recipient_id INTEGER NOT NULL REFERENCES users(id),
    status TEXT NOT NULL CHECK (status IN ('pending', 'accepted', 'rejected')),
    CHECK (sender_id <> recipient_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS friend_requests_one_pending_per_pair
    ON friend_requests (min(sender_id, recipient_id), max(sender_id, recipient_id))
    WHERE status = 'pending';

CREATE TABLE IF NOT EXISTS friendships (
    user_low_id INTEGER NOT NULL REFERENCES users(id),
    user_high_id INTEGER NOT NULL REFERENCES users(id),
    PRIMARY KEY (user_low_id, user_high_id),
    CHECK (user_low_id < user_high_id)
);
```

## Где проходят транзакции

Сервис, который выполняет операцию записи, открывает JDBC-соединение, управляет `commit` и `rollback` и закрывает соединение. Репозитории получают это же соединение параметром, закрывают свои `PreparedStatement` и `ResultSet`. HTTP-ответ об успехе отправляется после `commit`.

| Операция | Что делаем на одном соединении в одной транзакции |
| --- | --- |
| Регистрация | Проверить, занят ли логин. Если передан код, проверить формат и найти пригласившего. Сгенерировать случайный код из восьми заглавных латинских букв и цифр и вставить строку `users` вместе с `inviter_id`. При коллизии `referral_code` сгенерировать новый код. Коллизия `login` даёт `409`. При любой ошибке регистрации записи в БД не остаётся. |
| Отправка заявки | Вернуть `400` при попытке добавить себя, `404` для неизвестного получателя, `409` при существующей дружбе. Если есть `pending` с тем же направлением, вернуть её ID и `200`. Для встречной `pending` вернуть `409`. В остальных случаях создать новую `pending`. |
| Принятие заявки | Загрузить заявку и проверить, что текущий пользователь её получатель. Для `pending` обновить статус на `accepted` и создать строку в `friendships`. Откат включает оба изменения. Если статус уже `accepted`, вернуть `200` с тем же ID без записи дружбы, даже после её удаления. Если статус `rejected`, вернуть `409`. |
| Отклонение заявки | Загрузить заявку и проверить получателя. `pending` перевести в `rejected`. Повторный `rejected` возвращает `200`, попытка отклонить `accepted` — `409`. |
| Удаление друга | Удалить упорядоченную пару из `friendships` одним `DELETE`. Отсутствие такой пары для корректного ID тоже даёт `204`. Записи в `users` и `friend_requests` сохраняются. |

**Стык между пакетами.** Константин предоставляет `db.Database#open()` → `Connection` и `friends.FriendshipRepository#exists(Connection, long, long)` → `boolean`, `#insert(Connection, long, long)` → `void`. Репозиторий дружбы сам упорядочивает пару ID. Кристина предоставляет `users.UserRepository#exists(Connection, long)` → `boolean` для проверки текущего пользователя и получателя. Методы пробрасывают `SQLException`. Даниил передаёт `FriendshipRepository.insert` то же соединение, на котором меняет статус заявки.

## От чего отталкиваться в тестах

На чистой тестовой БД Дилара создаёт пользователей `user1`…`user5` с ID `1`…`5` и кодами `DEMO0001`…`DEMO0005`. Это соответствие `U1`…`U5` из ТЗ. После регистрации шестого пользователя в примере у него ID `6`, а выданный код берётся из ответа. Для отдельных сценариев поднимается отдельная тестовая БД. Для проверки перезапуска сервер останавливается и запускается с тем же файлом.

По § 6 ТЗ проверяем все 13 сценариев, включая состояние данных. Например, регистрация по коду даёт одного приглашённого и пустой список друзей. После отдельного принятия заявки дружба видна с обеих сторон. После удаления друг исчезает из обоих списков, приглашение сохраняется, а повторное принятие старой заявки возвращает `200` и оставляет списки друзей пустыми.
