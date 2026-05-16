package com.compute.kv;

import java.util.ServiceLoader;

public final class KeyValueStoreProvider {
    private static final String PROPERTY = "compute.kv.impl";

    private KeyValueStoreProvider() {}

    public static KeyValueStore load() {
        String impl = System.getProperty(PROPERTY);
        if (impl != null && !impl.isBlank()) {
            try {
                Class<?> clazz = Class.forName(impl);
                Object instance = clazz.getDeclaredConstructor().newInstance();
                if (instance instanceof KeyValueStore store) {
                    return store;
                }
                throw new IllegalStateException(impl + " does not implement KeyValueStore");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Failed to load KeyValueStore: " + impl, e);
            }
        }

        ServiceLoader<KeyValueStore> loader = ServiceLoader.load(KeyValueStore.class);
        for (KeyValueStore store : loader) {
            return store;
        }

        return new InMemoryKeyValueStore();
    }
}
