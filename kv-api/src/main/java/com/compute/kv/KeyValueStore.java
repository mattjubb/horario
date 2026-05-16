package com.compute.kv;

import java.util.List;
import java.util.Optional;

public interface KeyValueStore {
    Optional<byte[]> get(String key);

    void put(String key, byte[] value, PutOptions options);

    default void put(String key, byte[] value) {
        put(key, value, PutOptions.NONE);
    }

    boolean delete(String key);

    boolean compareAndSwap(String key, byte[] expected, byte[] newValue);

    List<String> listKeys(String prefix);
}
