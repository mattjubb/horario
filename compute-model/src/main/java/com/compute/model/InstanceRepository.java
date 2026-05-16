package com.compute.model;

import com.compute.kv.KeyValueStore;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class InstanceRepository {
    private final KeyValueStore store;

    public InstanceRepository(KeyValueStore store) {
        this.store = store;
    }

    public void save(InstanceRecord record, String key) {
        try {
            byte[] bytes = JsonMapper.get().writeValueAsBytes(record);
            store.put(key, bytes);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize instance", e);
        }
    }

    public Optional<InstanceRecord> find(String key) {
        return store.get(key).map(bytes -> {
            try {
                return JsonMapper.get().readValue(bytes, InstanceRecord.class);
            } catch (Exception e) {
                throw new IllegalStateException("Failed to deserialize instance", e);
            }
        });
    }

    public List<InstanceRecord> listByPrefix(String prefix) {
        List<InstanceRecord> records = new ArrayList<>();
        for (String key : store.listKeys(prefix)) {
            find(key).ifPresent(records::add);
        }
        return records;
    }

    public List<InstanceRecord> listByType(ComputeType type) {
        return listByPrefix(KeyConventions.prefixInstances(type));
    }
}
