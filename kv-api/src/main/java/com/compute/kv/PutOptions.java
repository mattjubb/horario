package com.compute.kv;

public record PutOptions(Long ttlSeconds) {
    public static final PutOptions NONE = new PutOptions(null);

    public static PutOptions withTtl(long seconds) {
        return new PutOptions(seconds);
    }
}
