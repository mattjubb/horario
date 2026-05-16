package com.compute.kv;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryKeyValueStoreTest {

    @Test
    void prefixListing() {
        InMemoryKeyValueStore store = new InMemoryKeyValueStore();
        store.put("inst:service:/a", "1".getBytes(StandardCharsets.UTF_8));
        store.put("inst:service:/b", "2".getBytes(StandardCharsets.UTF_8));
        store.put("inst:task:x", "3".getBytes(StandardCharsets.UTF_8));
        List<String> keys = store.listKeys("inst:service:");
        assertEquals(2, keys.size());
        assertTrue(keys.contains("inst:service:/a"));
    }
}
