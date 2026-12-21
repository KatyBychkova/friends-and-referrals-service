# Как проверить сервис

## Запуск тестов

Откройте терминал в папке с `pom.xml`.

```sh
mvn clean verify
mvn test "-Dtest=JarDemoIT"
```

Первая команда собирает приложение и запускает все 13 сценариев из раздела 6.2 ТЗ. Во второй команде тест `JarDemoIT` дважды запускает собранный JAR с одним файлом базы. Он сверяет данные до и после перезапуска и сохраняет запросы и ответы в `target/demo-http.md`.

Результаты тестов находятся в `target/surefire-reports`. Если нужно повторить только сценарий 12 с удалением друга, выполните:

```sh
mvn test "-Dtest=FullScenarioTest#s12*"
```

## Тестовые пользователи

Каждый сквозной тест сам создаёт новую базу и добавляет в неё пять пользователей. В начале между ними нет приглашений, заявок и дружбы.

| Пользователь из ТЗ | ID | Логин | Код |
| --- | ---: | --- | --- |
| U1 | 1 | user1 | DEMO0001 |
| U2 | 2 | user2 | DEMO0002 |
| U3 | 3 | user3 | DEMO0003 |
| U4 | 4 | user4 | DEMO0004 |
| U5 | 5 | user5 | DEMO0005 |

## Проверка вручную

Для примеров с фиксированными ID 1–5 нужна свежая база. Если установлен `sqlite3`, выполните команды ниже в PowerShell. Если `data/demo.sqlite` уже существует, выберите другое имя файла в обеих командах.

```powershell
New-Item -ItemType Directory -Path data -Force | Out-Null
sqlite3 -bail data/demo.sqlite ".read src/main/resources/db/schema.sql" ".read docs/seed-demo.sql"
$env:DB_PATH = 'data/demo.sqlite'
java -jar target/friends-and-referrals-service.jar
```

Во втором окне запросите код первого пользователя:

```powershell
curl.exe -i -H "X-User-Id: 1" http://127.0.0.1:8080/api/me/referral-code
```

Сервер должен вернуть `200` и `{"referralCode":"DEMO0001"}`. Остальные запросы можно взять из [протокола](demo-http.md). ID новой заявки и коды новых пользователей берите из ответов своего запуска. Чтобы проверить сохранность, остановите приложение и запустите его с тем же `DB_PATH`.

[Результаты тестов и вывод Maven](verification.md)
