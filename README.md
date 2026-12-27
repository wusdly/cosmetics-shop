# cosmetics-shop

магазин косметики с веб-интерфейсом, REST API и консольным режимом.
данные хранятся в PostgreSQL.

## возможности

- каталог товаров, бренды и категории
- поиск по артикулу и просмотр архива
- продажи, пополнение и контроль минимального остатка
- история складских операций

## технологии

Java 21, Gradle, Jakarta Servlet, встроенный Apache Tomcat 10.1, JDBC, PostgreSQL, Docker Compose и JUnit 5.

## запуск

в PowerShell из папки проекта запусти PostgreSQL. при первом запуске создай таблицы.

```powershell
docker compose up -d --wait
Get-Content src/main/resources/schema.sql |
    docker compose exec -T postgres psql -U postgres -d cosmetics_shop -v ON_ERROR_STOP=1
```

задай параметры подключения в том же окне. пароль указан в `docker-compose.yaml`.

```powershell
$port = (docker compose port postgres 5432).Split(':')[-1]
$env:DB_URL = "jdbc:postgresql://127.0.0.1:$port/cosmetics_shop"
$env:DB_USER = 'postgres'
$env:DB_PASSWORD = Read-Host 'пароль PostgreSQL'
```

запусти веб-версию и открой http://127.0.0.1:8080. Tomcat запускается вместе с приложением.

```powershell
.\gradlew.bat run --args="--web"
```

для остановки нажми `Ctrl+C`. для консольного режима выполни `.\gradlew.bat run`.
список команд — `help`, выход — `exit`.

## тесты

сборка, модульные и HTTP-тесты на Java 21

```powershell
.\gradlew.bat clean build --console=plain
```

для интеграционных тестов один раз создай отдельную базу

```powershell
docker compose exec -T postgres createdb -U postgres cosmetics_shop_test
Get-Content src/main/resources/schema.sql |
    docker compose exec -T postgres psql -U postgres -d cosmetics_shop_test -v ON_ERROR_STOP=1
```

в окне с параметрами подключения запусти интеграционные тесты

```powershell
$env:TEST_DB_URL = "jdbc:postgresql://127.0.0.1:$port/cosmetics_shop_test"
$env:TEST_DB_USER = $env:DB_USER
$env:TEST_DB_PASSWORD = $env:DB_PASSWORD
.\gradlew.bat integrationTest --console=plain
```
