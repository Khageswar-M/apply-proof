package com.applyproof.unit.applicationService;

import com.applyproof.applicationservice.cache.CacheServiceImpl;
import org.junit.jupiter.api.BeforeEach;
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

    private static final String CACHE_KEY = "user:apps:test";
    private static final String VERSION_KEY = "user:apps:version:test";
    private static final Duration TTL = Duration.ofMinutes(10);

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    // --------------------------------------------------
    // ADD CACHE TESTS
    // --------------------------------------------------

    @Test
    void addCache_shouldSerializeAndStoreValueSuccessfully() throws Exception {
        Object value = "Test application data";
        String json = "\"Test application data\"";

        when(objectMapper.writeValueAsString(value)).thenReturn(json);

        cacheService.addCache(CACHE_KEY, value, TTL);

        verify(objectMapper).writeValueAsString(value);
        verify(valueOperations).set(CACHE_KEY, json, TTL);
    }

    @Test
    void addCache_shouldHandleSerializationFailure() throws Exception {
        Object value = "Test application data";

        when(objectMapper.writeValueAsString(value))
                .thenThrow(new RuntimeException("Serialization failed"));

        assertDoesNotThrow(() ->
                cacheService.addCache(CACHE_KEY, value, TTL)
        );

        verify(valueOperations, never())
                .set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void addCache_shouldHandleRedisStorageFailure() throws Exception {
        Object value = "Test application data";
        String json = "\"Test application data\"";

        when(objectMapper.writeValueAsString(value)).thenReturn(json);

        doThrow(new RuntimeException("Redis connection failed"))
                .when(valueOperations)
                .set(CACHE_KEY, json, TTL);

        assertDoesNotThrow(() ->
                cacheService.addCache(CACHE_KEY, value, TTL)
        );

        verify(valueOperations).set(CACHE_KEY, json, TTL);
    }

    // --------------------------------------------------
    // GET CACHE TESTS
    // --------------------------------------------------

    @Test
    void getCache_shouldDeserializeAndReturnValueSuccessfully() throws Exception {
        String json = "\"Test application data\"";
        String expectedValue = "Test application data";
        TypeReference<String> typeReference = new TypeReference<>() {};

        when(valueOperations.get(CACHE_KEY)).thenReturn(json);
        when(objectMapper.readValue(json, typeReference)).thenReturn(expectedValue);

        String actualValue = cacheService.getCache(CACHE_KEY, typeReference);

        assertEquals(expectedValue, actualValue);
        verify(valueOperations).get(CACHE_KEY);
        verify(objectMapper).readValue(json, typeReference);
        verify(redisTemplate, never()).delete(CACHE_KEY);
    }

    @Test
    void getCache_shouldReturnNullWhenCacheDoesNotExist() {
        TypeReference<String> typeReference = new TypeReference<>() {};

        when(valueOperations.get(CACHE_KEY)).thenReturn(null);

        String actualValue = cacheService.getCache(CACHE_KEY, typeReference);

        assertNull(actualValue);
        verify(objectMapper, never()).readValue(anyString(), any(TypeReference.class));
        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void getCache_shouldDeleteCorruptedCacheAndReturnNull() throws Exception {
        String corruptedJson = "{invalid-json}";
        TypeReference<String> typeReference = new TypeReference<>() {};

        when(valueOperations.get(CACHE_KEY)).thenReturn(corruptedJson);
        when(objectMapper.readValue(corruptedJson, typeReference))
                .thenThrow(new RuntimeException("Invalid JSON"));

        String actualValue = cacheService.getCache(CACHE_KEY, typeReference);

        assertNull(actualValue);
        verify(redisTemplate).delete(CACHE_KEY);
    }

    @Test
    void getCache_shouldReturnNullWhenRedisRetrievalFails() {
        TypeReference<String> typeReference = new TypeReference<>() {};

        when(valueOperations.get(CACHE_KEY))
                .thenThrow(new RuntimeException("Redis connection failed"));

        assertNull(cacheService.getCache(CACHE_KEY, typeReference));
        verify(redisTemplate).delete(CACHE_KEY);
        verify(objectMapper, never()).readValue(anyString(), any(TypeReference.class));
    }

    // --------------------------------------------------
    // DELETE CACHE TESTS
    // --------------------------------------------------

    @Test
    void deleteCache_shouldDeleteKeySuccessfully() {
        when(redisTemplate.delete(CACHE_KEY)).thenReturn(true);

        assertDoesNotThrow(() -> cacheService.deleteCache(CACHE_KEY));

        verify(redisTemplate).delete(CACHE_KEY);
    }

    @Test
    void deleteCache_shouldHandleRedisDeletionFailure() {
        doThrow(new RuntimeException("Redis deletion failed"))
                .when(redisTemplate)
                .delete(CACHE_KEY);

        assertDoesNotThrow(() -> cacheService.deleteCache(CACHE_KEY));

        verify(redisTemplate).delete(CACHE_KEY);
    }

    // --------------------------------------------------
    // GET CACHE VERSION TESTS
    // --------------------------------------------------

    @Test
    void getCacheVersion_shouldReturnStoredVersion() {
        when(valueOperations.get(VERSION_KEY)).thenReturn("5");

        long version = cacheService.getCacheVersion(VERSION_KEY);

        assertEquals(5L, version);
        verify(valueOperations).get(VERSION_KEY);
    }

    @Test
    void getCacheVersion_shouldReturnZeroWhenKeyDoesNotExist() {
        when(valueOperations.get(VERSION_KEY)).thenReturn(null);

        long version = cacheService.getCacheVersion(VERSION_KEY);

        assertEquals(0L, version);
    }

    @Test
    void getCacheVersion_shouldReturnZeroWhenVersionIsInvalid() {
        when(valueOperations.get(VERSION_KEY)).thenReturn("invalid");

        long version = cacheService.getCacheVersion(VERSION_KEY);

        assertEquals(0L, version);
    }

    @Test
    void getCacheVersion_shouldReturnZeroWhenRedisFails() {
        when(valueOperations.get(VERSION_KEY))
                .thenThrow(new RuntimeException("Redis connection failed"));

        long version = cacheService.getCacheVersion(VERSION_KEY);

        assertEquals(0L, version);
    }

    // --------------------------------------------------
    // INVALIDATE USER CACHE TESTS
    // --------------------------------------------------

    @Test
    void invalidateUserCache_shouldIncrementVersionSuccessfully() {
        when(valueOperations.increment(VERSION_KEY)).thenReturn(6L);

        assertDoesNotThrow(() -> cacheService.invalidateUserCache(VERSION_KEY));

        verify(valueOperations).increment(VERSION_KEY);
    }

    @Test
    void invalidateUserCache_shouldHandleRedisIncrementFailure() {
        when(valueOperations.increment(VERSION_KEY))
                .thenThrow(new RuntimeException("Redis increment failed"));

        assertDoesNotThrow(() -> cacheService.invalidateUserCache(VERSION_KEY));

        verify(valueOperations).increment(VERSION_KEY);
    }
}