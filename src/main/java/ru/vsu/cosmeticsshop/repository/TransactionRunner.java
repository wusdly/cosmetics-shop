package ru.vsu.cosmeticsshop.repository;

import java.util.function.Supplier;

public interface TransactionRunner {
    <T> T inTransaction(Supplier<T> action);
}
