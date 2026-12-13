package ru.vsu.cosmeticsshop.repository.jdbc;

import ru.vsu.cosmeticsshop.exception.DatabaseException;
import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.repository.TransactionRunner;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.function.Supplier;

public final class JdbcDatabase implements TransactionRunner {
    private static final String URL_VARIABLE = "DB_URL";
    private static final String USER_VARIABLE = "DB_USER";
    private static final String PASSWORD_VARIABLE = "DB_PASSWORD";
    private static final String POSTGRESQL_URL_PREFIX = "jdbc:postgresql:";
    private static final String UNIQUE_VIOLATION = "23505";
    private static final String FOREIGN_KEY_VIOLATION = "23503";
    private static final String UNDEFINED_TABLE = "42P01";
    private static final int VALIDATION_TIMEOUT_SECONDS = 5;

    private final String url;
    private final String user;
    private final String password;
    private final ThreadLocal<Connection> transactionConnection = new ThreadLocal<>();

    public JdbcDatabase(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public static JdbcDatabase fromEnvironment() {
        String url = requiredEnvironment(URL_VARIABLE);
        if (!url.startsWith(POSTGRESQL_URL_PREFIX)) {
            throw new ValidationException(URL_VARIABLE + " должна содержать JDBC-адрес PostgreSQL.");
        }
        return new JdbcDatabase(url, requiredEnvironment(USER_VARIABLE), requiredEnvironment(PASSWORD_VARIABLE));
    }

    public void verifyConnection() {
        try (Connection connection = openConnection()) {
            if (!connection.isValid(VALIDATION_TIMEOUT_SECONDS)) {
                throw new SQLException("PostgreSQL connection is invalid");
            }
        } catch (SQLException exception) {
            throw connectionFailure(exception);
        }
    }

    @Override
    public <T> T inTransaction(Supplier<T> action) {
        if (transactionConnection.get() != null) {
            throw new IllegalStateException("Вложенная транзакция не поддерживается.");
        }
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            transactionConnection.set(connection);
            try {
                T result = action.get();
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException | Error exception) {
                rollback(connection, exception);
                throw exception;
            } finally {
                transactionConnection.remove();
            }
        } catch (SQLException exception) {
            throw operationFailure(exception);
        }
    }

    <T> T withConnection(SqlWork<T> work) {
        try {
            Connection activeConnection = transactionConnection.get();
            if (activeConnection != null) {
                return work.run(activeConnection);
            }
            try (Connection connection = openConnection()) {
                return work.run(connection);
            }
        } catch (SQLException exception) {
            throw operationFailure(exception);
        }
    }

    void requireTransaction() {
        if (transactionConnection.get() == null) {
            throw new IllegalStateException("Блокировка товара требует активной транзакции.");
        }
    }

    private Connection openConnection() {
        try {
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException exception) {
            throw connectionFailure(exception);
        }
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new ValidationException("Укажите переменную окружения " + name + ".");
        }
        return value;
    }

    private static void rollback(Connection connection, Throwable cause) {
        try {
            connection.rollback();
        } catch (SQLException exception) {
            cause.addSuppressed(exception);
        }
    }

    private static DatabaseException connectionFailure(SQLException exception) {
        return new DatabaseException("Не удалось подключиться к PostgreSQL. Проверьте сервер и настройки.", exception);
    }

    private static DatabaseException operationFailure(SQLException exception) {
        String state = exception.getSQLState();
        if (UNIQUE_VIOLATION.equals(state)) {
            return new DatabaseException("Запись с таким идентификатором уже существует.", exception);
        }
        if (FOREIGN_KEY_VIOLATION.equals(state)) {
            return new DatabaseException("Операция нарушает связь между записями.", exception);
        }
        if (UNDEFINED_TABLE.equals(state)) {
            return new DatabaseException("Таблицы магазина отсутствуют. Выполните schema.sql.", exception);
        }
        return new DatabaseException("Не удалось выполнить операцию в PostgreSQL.", exception);
    }

    @FunctionalInterface
    interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }
}
