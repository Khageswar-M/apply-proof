package com.applyproof.unit.analyticService;

import com.applyproof.analyticservice.cache.CacheServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CacheServiceImplTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private CacheServiceImpl cacheService;

    private final String cacheKey = "analytics:stats:test:user-123";
    private final String json = "{\"count\":10}";
    private final Duration ttl = Duration.ofMinutes(10);

    // --------------------------------------------------
    // 1. addCache() TESTS
    // --------------------------------------------------

    @Test
    void addCache_shouldSerializeAndStoreValue() {
        Object value = new Object();

        when(objectMapper.writeValueAsString(value)).thenReturn(json);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        assertDoesNotThrow(() ->
                cacheService.addCache(cacheKey, value, ttl)
        );

        verify(objectMapper).writeValueAsString(value);

        verify(valueOperations).set(
                cacheKey,
                json,
                ttl
        );
    }

    @Test
    void addCache_shouldHandleSerializationException() {
        Object value = new Object();

        when(objectMapper.writeValueAsString(value))
                .thenThrow(new RuntimeException("Serialization failed"));

        assertDoesNotThrow(() ->
                cacheService.addCache(cacheKey, value, ttl)
        );

        verify(objectMapper).writeValueAsString(value);

        verify(redisTemplate, never()).opsForValue();
    }

    @Test
    void addCache_shouldHandleRedisException() {
        Object value = new Object();

        when(objectMapper.writeValueAsString(value)).thenReturn(json);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        doThrow(new RuntimeException("Redis unavailable"))
                .when(valueOperations)
                .set(cacheKey, json, ttl);

        assertDoesNotThrow(() ->
                cacheService.addCache(cacheKey, value, ttl)
        );

        verify(valueOperations).set(cacheKey, json, ttl);
    }

    // --------------------------------------------------
    // 2. getCache() TESTS
    // --------------------------------------------------

    @Test
    void getCache_shouldDeserializeAndReturnCachedValue() {
        String expectedValue = "cached-data";

        TypeReference<String> typeReference = new TypeReference<>() {};

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(cacheKey)).thenReturn(json);
        when(objectMapper.readValue(json, typeReference))
                .thenReturn(expectedValue);

        String result = cacheService.getCache(cacheKey, typeReference);

        assertEquals(expectedValue, result);

        verify(valueOperations).get(cacheKey);
        verify(objectMapper).readValue(json, typeReference);
        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void getCache_shouldReturnNullWhenCacheDoesNotExist() {
        TypeReference<String> typeReference = new TypeReference<>() {};

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(cacheKey)).thenReturn(null);

        String result = cacheService.getCache(cacheKey, typeReference);

        assertNull(result);

        verify(valueOperations).get(cacheKey);
        verifyNoInteractions(objectMapper);
        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void getCache_shouldDeleteCorruptedCacheAndReturnNull() {
        TypeReference<String> typeReference = new TypeReference<>() {};

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(cacheKey)).thenReturn(json);

        when(objectMapper.readValue(json, typeReference))
                .thenThrow(new RuntimeException("Invalid JSON"));

        String result = cacheService.getCache(cacheKey, typeReference);

        assertNull(result);

        verify(redisTemplate).delete(cacheKey);
    }

    @Test
    void getCache_shouldDeleteCacheWhenRedisReadFails() {
        TypeReference<String> typeReference = new TypeReference<>() {};

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        when(valueOperations.get(cacheKey))
                .thenThrow(new RuntimeException("Redis unavailable"));

        String result = cacheService.getCache(cacheKey, typeReference);

        assertNull(result);

        verify(redisTemplate).delete(cacheKey);
        verifyNoInteractions(objectMapper);
    }

    // --------------------------------------------------
    // 3. deleteCache() TESTS
    // --------------------------------------------------

    @Test
    void deleteCache_shouldDeleteRedisKey() {
        when(redisTemplate.delete(cacheKey)).thenReturn(true);

        assertDoesNotThrow(() ->
                cacheService.deleteCache(cacheKey)
        );

        verify(redisTemplate).delete(cacheKey);
    }

    @Test
    void deleteCache_shouldHandleRedisException() {
        doThrow(new RuntimeException("Redis unavailable"))
                .when(redisTemplate)
                .delete(cacheKey);

        assertDoesNotThrow(() ->
                cacheService.deleteCache(cacheKey)
        );

        verify(redisTemplate).delete(cacheKey);
    }

    // --------------------------------------------------
    // 4. getCacheVersion() TESTS
    // --------------------------------------------------

    @Test
    void getCacheVersion_shouldReturnStoredVersion() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(cacheKey)).thenReturn("5");

        long result = cacheService.getCacheVersion(cacheKey);

        assertEquals(5L, result);

        verify(valueOperations).get(cacheKey);
    }

    @Test
    void getCacheVersion_shouldReturnZeroWhenVersionDoesNotExist() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(cacheKey)).thenReturn(null);

        long result = cacheService.getCacheVersion(cacheKey);

        assertEquals(0L, result);
    }

    @Test
    void getCacheVersion_shouldReturnZeroWhenVersionIsInvalid() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(cacheKey)).thenReturn("invalid-version");

        long result = cacheService.getCacheVersion(cacheKey);

        assertEquals(0L, result);
    }

    @Test
    void getCacheVersion_shouldReturnZeroWhenRedisIsUnavailable() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        when(valueOperations.get(cacheKey))
                .thenThrow(new RuntimeException("Redis unavailable"));

        long result = cacheService.getCacheVersion(cacheKey);

        assertEquals(0L, result);
    }

    // --------------------------------------------------
    // 5. invalidateUserCache() TESTS
    // --------------------------------------------------

    @Test
    void invalidateUserCache_shouldIncrementVersion() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(cacheKey)).thenReturn(2L);

        assertDoesNotThrow(() ->
                cacheService.invalidateUserCache(cacheKey)
        );

        verify(valueOperations).increment(cacheKey);
    }

    @Test
    void invalidateUserCache_shouldHandleRedisException() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        when(valueOperations.increment(cacheKey))
                .thenThrow(new RuntimeException("Redis unavailable"));

        assertDoesNotThrow(() ->
                cacheService.invalidateUserCache(cacheKey)
        );

        verify(valueOperations).increment(cacheKey);
    }
}