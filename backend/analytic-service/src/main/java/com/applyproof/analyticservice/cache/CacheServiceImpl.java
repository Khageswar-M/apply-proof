package com.applyproof.analyticservice.cache;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

@Slf4j
@Service
public class CacheServiceImpl implements CacheService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public CacheServiceImpl(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void addCache(String key, Object value, Duration ttl) {
        try {

            String json = objectMapper.writeValueAsString(value);

            redisTemplate.opsForValue().set(key, json, ttl);

            log.debug("Redis cache added: {}", key);

        } catch (Exception exception) {

            log.warn(
                    "Unable to add Redis cache for key: {}",
                    key,
                    exception
            );
        }
    }

    @Override
    public <T> T getCache(
            String key,
            TypeReference<T> typeReference
    ) {
        try {

            String cachedValue = redisTemplate.opsForValue().get(key);

            if (cachedValue == null) {
                return null;
            }

            return objectMapper.readValue(cachedValue, typeReference);

        } catch (Exception exception) {

            log.warn(
                    "Unable to retrieve Redis cache for key: {}",
                    key,
                    exception
            );

            // Treat corrupted or unavailable cache as a cache miss.
            deleteCache(key);

            return null;
        }
    }

    @Override
    public void deleteCache(String key) {
        try {

            redisTemplate.delete(key);

            log.debug("Redis cache deleted: {}", key);

        } catch (RuntimeException exception) {

            log.warn(
                    "Unable to delete Redis cache for key: {}",
                    key,
                    exception
            );
        }
    }

    @Override
    public long getCacheVersion(String key) {
        try {

            String version = redisTemplate.opsForValue().get(key);

            return version == null ? 0L : Long.parseLong(version);

        } catch (RuntimeException exception) {

            log.warn(
                    "Unable to retrieve Redis cache version: {}",
                    key,
                    exception
            );

            // Continue with database access if Redis is unavailable.
            return 0L;
        }
    }

    @Override
    public void invalidateUserCache(String versionKey) {
        try {

            redisTemplate.opsForValue().increment(versionKey);

            log.debug(
                    "Analytics cache version incremented: {}",
                    versionKey
            );

        } catch (RuntimeException exception) {

            log.warn(
                    "Unable to invalidate analytics cache: {}",
                    versionKey,
                    exception
            );
        }
    }
}
