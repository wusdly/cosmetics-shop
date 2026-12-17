# cosmetics-shop

веб-приложение с консольным режимом для управления магазином косметики.
данные хранятся в PostgreSQL.

## возможности

- управление товарами, категориями и брендами
- продажа и пополнение товаров
- контроль минимального остатка
- просмотр истории складских операций

## технологии

Java 21, JDBC, PostgreSQL, Gradle, Docker, JUnit 5

## запуск

запуск базы данных:

```powershell
docker compose up -d
```

создание таблиц при первом запуске:

```powershell
Get-Content src/main/resources/schema.sql |
    docker compose exec -T postgres psql -U postgres -d cosmetics_shop -v ON_ERROR_STOP=1
```

настройка подключения и запуск приложения:

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/cosmetics_shop'
$env:DB_USER = 'postgres'
$env:DB_PASSWORD = Read-Host 'пароль PostgreSQL'
.\gradlew.bat run
```

пароль и внешний порт указаны в docker-compose.yaml. если порт отличается от 5432, укажи его в DB_URL.

для запуска веб-версии:

```powershell
.\gradlew.bat run --args="--web"
```

открой http://127.0.0.1:8080 в браузере.

в консоли список доступных команд — `help`, выход — `exit`.

## тесты

модульные тесты:

```powershell
.\gradlew.bat test
```

для интеграционных тестов используется отдельная база данных.

создание тестовой базы и таблиц:

```powershell
docker compose exec -T postgres createdb -U postgres cosmetics_shop_test

Get-Content src/main/resources/schema.sql |
    docker compose exec -T postgres psql -U postgres -d cosmetics_shop_test -v ON_ERROR_STOP=1
```

запуск интеграционных тестов:

```powershell
$env:TEST_DB_URL = 'jdbc:postgresql://localhost:5432/cosmetics_shop_test'
$env:TEST_DB_USER = $env:DB_USER
$env:TEST_DB_PASSWORD = $env:DB_PASSWORD
.\gradlew.bat integrationTest
```