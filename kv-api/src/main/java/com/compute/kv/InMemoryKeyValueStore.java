package com.compute.kv;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class InMemoryKeyValueStore implements KeyValueStore {
    private final ConcurrentMap<String, byte[]> data = new ConcurrentHashMap<>();

    @Override
    public Optional<byte[]> get(String key) {
        return Optional.ofNullable(data.get(key));
    }

    @Override
    public void put(String key, byte[] value, PutOptions options) {
        data.put(key, value.clone());
    }

    @Override
    public boolean delete(String key) {
        return data.remove(key) != null;
    }

    @Override
    public boolean compareAndSwap(String key, byte[] expected, byte[] newValue) {
        return data.replace(key, expected, newValue.clone())
                || (expected == null && data.putIfAbsent(key, newValue.clone()) == null);
    }

    @Override
    public List<String> listKeys(String prefix) {
        List<String> keys = new ArrayList<>();
        for (String key : data.keySet()) {
            if (key.startsWith(prefix)) {
                keys.add(key);
            }
        }
        keys.sort(String::compareTo);
        return keys;
    }
}
