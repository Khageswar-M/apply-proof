package com.applyproof.analyticservice.cache;

import tools.jackson.core.type.TypeReference;

import java.time.Duration;

public interface CacheService {

    /**
     * Stores a value in Redis with a specified TTL.
     */
    void addCache(String key, Object value, Duration ttl);

    /**
     * Retrieves a cached value deserialized to the target type.
     * Returns null when the key does not exist or cannot be read.
     */
    <T> T getCache(String key, TypeReference<T> typeReference);

    /**
     * Deletes a specific cache entry.
     */
    void deleteCache(String key);

    /**
     * Retrieves the current cache version.
     * Returns 0 when the version key does not exist.
     */
    long getCacheVersion(String key);

    /**
     * Increments the cache version to invalidate
     * previously generated cache keys.
     */
    void invalidateUserCache(String versionKey);
}
