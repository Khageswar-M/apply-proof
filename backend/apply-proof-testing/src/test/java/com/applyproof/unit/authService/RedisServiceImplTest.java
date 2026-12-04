package com.applyproof.unit.authService;

import com.applyproof.authservice.service.redisService.RedisServiceImpl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RedisServiceImplTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private RedisServiceImpl redisService;

    private final String key = "otp:test@example.com";
    private final String value = "123456";
    private final Duration expiration = Duration.ofMinutes(5);

    // ==================================================
    // 1. set(key, value) TESTS
    // ==================================================

    @Test
    void set_shouldStoreValueWithoutExpiration() {

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        assertDoesNotThrow(() ->
                redisService.set(key, value)
        );

        verify(valueOperations).set(key, value);
    }

    // ==================================================
    // 2. set(key, value, expiration) TESTS
    // ==================================================

    @Test
    void set_shouldStoreValueWithExpiration() {

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        assertDoesNotThrow(() ->
                redisService.set(key, value, expiration)
        );

        verify(valueOperations).set(key, value, expiration);
    }

    // ==================================================
    // 3. get() TESTS
    // ==================================================

    @Test
    void get_shouldReturnStoredValue() {

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(key)).thenReturn(value);

        String result = redisService.get(key);

        assertEquals(value, result);

        verify(valueOperations).get(key);
    }

    @Test
    void get_shouldReturnNullWhenKeyDoesNotExist() {

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(key)).thenReturn(null);

        String result = redisService.get(key);

        assertNull(result);

        verify(valueOperations).get(key);
    }

    // ==================================================
    // 4. exists() TESTS
    // ==================================================

    @Test
    void exists_shouldReturnTrueWhenKeyExists() {

        when(redisTemplate.hasKey(key)).thenReturn(true);

        boolean result = redisService.exists(key);

        assertTrue(result);

        verify(redisTemplate).hasKey(key);
    }

    @Test
    void exists_shouldReturnFalseWhenKeyDoesNotExist() {

        when(redisTemplate.hasKey(key)).thenReturn(false);

        boolean result = redisService.exists(key);

        assertFalse(result);

        verify(redisTemplate).hasKey(key);
    }

    @Test
    void exists_shouldReturnFalseWhenRedisReturnsNull() {

        when(redisTemplate.hasKey(key)).thenReturn(null);

        boolean result = redisService.exists(key);

        assertFalse(result);

        verify(redisTemplate).hasKey(key);
    }

    // ==================================================
    // 5. delete() TESTS
    // ==================================================

    @Test
    void delete_shouldReturnTrueWhenKeyIsDeleted() {

        when(redisTemplate.delete(key)).thenReturn(true);

        boolean result = redisService.delete(key);

        assertTrue(result);

        verify(redisTemplate).delete(key);
    }

    @Test
    void delete_shouldReturnFalseWhenKeyDoesNotExist() {

        when(redisTemplate.delete(key)).thenReturn(false);

        boolean result = redisService.delete(key);

        assertFalse(result);

        verify(redisTemplate).delete(key);
    }

    @Test
    void delete_shouldReturnFalseWhenRedisReturnsNull() {

        when(redisTemplate.delete(key)).thenReturn(null);

        boolean result = redisService.delete(key);

        assertFalse(result);

        verify(redisTemplate).delete(key);
    }

    // ==================================================
    // 6. expire() TESTS
    // ==================================================

    @Test
    void expire_shouldReturnTrueWhenExpirationIsSet() {

        when(redisTemplate.expire(key, expiration)).thenReturn(true);

        boolean result = redisService.expire(key, expiration);

        assertTrue(result);

        verify(redisTemplate).expire(key, expiration);
    }

    @Test
    void expire_shouldReturnFalseWhenExpirationCannotBeSet() {

        when(redisTemplate.expire(key, expiration)).thenReturn(false);

        boolean result = redisService.expire(key, expiration);

        assertFalse(result);

        verify(redisTemplate).expire(key, expiration);
    }

    @Test
    void expire_shouldReturnFalseWhenRedisReturnsNull() {

        when(redisTemplate.expire(key, expiration)).thenReturn(null);

        boolean result = redisService.expire(key, expiration);

        assertFalse(result);

        verify(redisTemplate).expire(key, expiration);
    }

    // ==================================================
    // 7. getTTL() TESTS
    // ==================================================

    @Test
    void getTTL_shouldReturnRemainingExpirationInSeconds() {

        Long expectedTTL = 240L;

        when(redisTemplate.getExpire(key, TimeUnit.SECONDS))
                .thenReturn(expectedTTL);

        Long result = redisService.getTTL(key);

        assertEquals(expectedTTL, result);

        verify(redisTemplate).getExpire(key, TimeUnit.SECONDS);
    }

    @Test
    void getTTL_shouldReturnNullWhenRedisReturnsNull() {

        when(redisTemplate.getExpire(key, TimeUnit.SECONDS))
                .thenReturn(null);

        Long result = redisService.getTTL(key);

        assertNull(result);

        verify(redisTemplate).getExpire(key, TimeUnit.SECONDS);
    }

    @Test
    void getTTL_shouldReturnNegativeValueWhenKeyHasNoExpiration() {

        when(redisTemplate.getExpire(key, TimeUnit.SECONDS))
                .thenReturn(-1L);

        Long result = redisService.getTTL(key);

        assertEquals(-1L, result);

        verify(redisTemplate).getExpire(key, TimeUnit.SECONDS);
    }

    @Test
    void getTTL_shouldReturnNegativeTwoWhenKeyDoesNotExist() {

        when(redisTemplate.getExpire(key, TimeUnit.SECONDS))
                .thenReturn(-2L);

        Long result = redisService.getTTL(key);

        assertEquals(-2L, result);
    }
}