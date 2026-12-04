package com.applyproof.applicationservice.cache;

import tools.jackson.core.type.TypeReference;

import java.time.Duration;

public interface CacheService {

    void addCache(String key, Object value, Duration ttl);

    <T> T getCache(String key, TypeReference<T> typeReference);

    void deleteCache(String key);

    long getCacheVersion(String key);

    void invalidateUserCache(String versionKey);
}
