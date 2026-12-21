# Проверка сервиса

## Автоматический прогон

Из каталога с `pom.xml` выполните `mvn clean verify`. Тест `FullScenarioTest` выполняет все 13 сценариев из раздела 6.2 ТЗ. Номера методов `s01`–`s13` совпадают с номерами сценариев. Каждый тест получает отдельный файл SQLite и пять стартовых пользователей без приглашений, заявок и друзей.

| Пользователь из ТЗ | ID | Логин | Код |
| --- | ---: | --- | --- |
| U1 | 1 | user1 | DEMO0001 |
| U2 | 2 | user2 | DEMO0002 |
| U3 | 3 | user3 | DEMO0003 |
| U4 | 4 | user4 | DEMO0004 |
| U5 | 5 | user5 | DEMO0005 |

После сборки выполните `mvn test "-Dtest=JarDemoIT"`. Тест запускает собранный JAR, записывает HTTP-запросы и ответы, перезапускает приложение с тем же файлом SQLite и сверяет данные. Отчёты JUnit сохраняются в `target/surefire-reports`, протокол — в `target/demo-http.md`.

```sh
mvn test "-Dtest=FullScenarioTest#s12*"
```

Команда выше повторяет только сценарий 12 с удалением друга.

## Ручная проверка

Автоматические тесты создают свои базы сами. Для ручного воспроизведения протокола с ID 1–5 можно заполнить **новую** базу `data/demo.sqlite` с помощью SQLite CLI. Пример для PowerShell:

```powershell
New-Item -ItemType Directory -Path data -Force | Out-Null
sqlite3 -bail data/demo.sqlite ".read src/main/resources/db/schema.sql" ".read docs/seed-demo.sql"
$env:DB_PATH = 'data/demo.sqlite'
java -jar target/friends-and-referrals-service.jar
```

Во втором окне начните с `curl.exe -i -H "X-User-Id: 1" http://127.0.0.1:8080/api/me/referral-code`. Ожидается `200` и `{"referralCode":"DEMO0001"}`. Затем повторяйте запросы из протокола в порядке разделов. Код и ID в своих запросах берите из ответов текущего запуска. Для демонстрации сохранности остановите сервер и запустите его с тем же `DB_PATH`.

[Результаты проверок](verification.md) · [Протокол HTTP](demo-http.md)
