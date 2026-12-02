
package com.applyproof.unit.analyticService;

import com.applyproof.analyticservice.cache.CacheService;
import com.applyproof.analyticservice.dto.response.StatsResponse;
import com.applyproof.analyticservice.modal.DailyApplicationStats;
import com.applyproof.analyticservice.repository.DailyApplicationStatsRepository;
import com.applyproof.analyticservice.service.DailyApplicationStatsServiceImpl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.core.type.TypeReference;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DailyApplicationStatsServiceImplTest {

    @Mock
    private DailyApplicationStatsRepository repository;

    @Mock
    private CacheService cacheService;

    @InjectMocks
    private DailyApplicationStatsServiceImpl service;

    private final UUID userId = UUID.randomUUID();
    private final LocalDate date = LocalDate.of(2026, 12, 2);

    private final String expectedVersionKey =
            "analytics:stats:version:" + userId;


    // 1. Existing daily record: increment the count.
    @Test
    void recordApplication_shouldIncrementExistingRecord() {

        when(repository.increment(userId, date)).thenReturn(1);

        assertDoesNotThrow(() ->
                service.recordApplication(userId, date)
        );

        verify(repository).increment(userId, date);

        verify(repository, never())
                .save(any(DailyApplicationStats.class));

        verify(cacheService)
                .invalidateUserCache(expectedVersionKey);
    }


    // 2. No existing record: create a new record with count = 1.
    @Test
    void recordApplication_shouldCreateNewDailyRecord() {

        when(repository.increment(userId, date)).thenReturn(0);

        ArgumentCaptor<DailyApplicationStats> captor =
                ArgumentCaptor.forClass(DailyApplicationStats.class);

        assertDoesNotThrow(() ->
                service.recordApplication(userId, date)
        );

        verify(repository).save(captor.capture());

        DailyApplicationStats savedStats = captor.getValue();

        assertEquals(userId, savedStats.getUserId());
        assertEquals(date, savedStats.getApplyDate());
        assertEquals(1, savedStats.getApplyCount());

        verify(repository, times(1))
                .increment(userId, date);

        verify(cacheService)
                .invalidateUserCache(expectedVersionKey);
    }


    // 3. Concurrent insert: increment the record created by another request.
    @Test
    void recordApplication_shouldHandleConcurrentInsert() {

        when(repository.increment(userId, date)).thenReturn(0, 1);

        when(repository.save(any(DailyApplicationStats.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Duplicate daily application record"
                ));

        assertDoesNotThrow(() ->
                service.recordApplication(userId, date)
        );

        verify(repository, times(2))
                .increment(userId, date);

        verify(repository)
                .save(any(DailyApplicationStats.class));

        verify(cacheService)
                .invalidateUserCache(expectedVersionKey);
    }


    // 4. Unexpected persistence exception should propagate.

    @Test
    void recordApplication_shouldPropagateUnexpectedSaveException() {

        when(repository.increment(userId, date)).thenReturn(0);

        when(repository.save(any(DailyApplicationStats.class)))
                .thenThrow(new RuntimeException("Database unavailable"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> service.recordApplication(userId, date)
        );

        assertEquals("Database unavailable", exception.getMessage());

        // Initial increment is expected to happen once.
        verify(repository, times(1))
                .increment(userId, date);

        // Cache invalidation should not happen after an unexpected failure.
        verify(cacheService, never())
                .invalidateUserCache(anyString());
    }


    // 5. Cache hit: return cached analytics without querying database.
    @Test
    void getAllStatsFrom_shouldReturnCachedStats() {

        long version = 2L;

        String versionKey = "analytics:stats:version:" + userId;
        String cacheKey = "analytics:stats:all:v" + version + ":" + userId;

        List<StatsResponse> cachedStats = List.of(
                StatsResponse.builder()
                        .date(date)
                        .count(5)
                        .build()
        );

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(version);

        when(cacheService.<List<StatsResponse>>getCache(
                eq(cacheKey), any(TypeReference.class)))
                .thenReturn(cachedStats);

        List<StatsResponse> result = service.getAllStatsFrom(userId);

        assertSame(cachedStats, result);
        assertEquals(1, result.size());

        verify(cacheService).getCacheVersion(versionKey);

        verify(cacheService).getCache(
                eq(cacheKey), any(TypeReference.class));

        verify(repository, never())
                .findByUserIdOrderByApplyDateAsc(userId);

        verify(cacheService, never())
                .addCache(anyString(), any(), any(Duration.class));
    }


    // 6. Cache miss: fetch records, map them and store in cache.
    @Test
    void getAllStatsFrom_shouldFetchAndCacheStatsOnCacheMiss() {

        long version = 1L;

        String versionKey = "analytics:stats:version:" + userId;
        String cacheKey = "analytics:stats:all:v" + version + ":" + userId;

        DailyApplicationStats firstRecord = DailyApplicationStats.builder()
                .userId(userId)
                .applyDate(LocalDate.of(2026, 12, 1))
                .applyCount(3)
                .build();

        DailyApplicationStats secondRecord = DailyApplicationStats.builder()
                .userId(userId)
                .applyDate(LocalDate.of(2026, 12, 2))
                .applyCount(5)
                .build();

        List<DailyApplicationStats> databaseRecords =
                List.of(firstRecord, secondRecord);

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(version);

        when(cacheService.<List<StatsResponse>>getCache(
                eq(cacheKey), any(TypeReference.class)))
                .thenReturn(null);

        when(repository.findByUserIdOrderByApplyDateAsc(userId))
                .thenReturn(databaseRecords);

        List<StatsResponse> result = service.getAllStatsFrom(userId);

        assertNotNull(result);
        assertEquals(2, result.size());

        assertEquals(LocalDate.of(2026, 12, 1), result.get(0).date());
        assertEquals(3, result.get(0).count());

        assertEquals(LocalDate.of(2026, 12, 2), result.get(1).date());
        assertEquals(5, result.get(1).count());

        verify(repository).findByUserIdOrderByApplyDateAsc(userId);

        verify(cacheService).addCache(
                eq(cacheKey),
                eq(result),
                eq(Duration.ofMinutes(10))
        );
    }


    // 7. Empty database result: return and cache an empty list.
    @Test
    void getAllStatsFrom_shouldReturnEmptyListWhenNoRecordsExist() {

        long version = 0L;

        String versionKey = "analytics:stats:version:" + userId;
        String cacheKey = "analytics:stats:all:v" + version + ":" + userId;

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(version);

        when(cacheService.<List<StatsResponse>>getCache(
                eq(cacheKey), any(TypeReference.class)))
                .thenReturn(null);

        when(repository.findByUserIdOrderByApplyDateAsc(userId))
                .thenReturn(List.of());

        List<StatsResponse> result = service.getAllStatsFrom(userId);

        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(repository).findByUserIdOrderByApplyDateAsc(userId);

        verify(cacheService).addCache(
                eq(cacheKey),
                eq(result),
                eq(Duration.ofMinutes(10))
        );
    }


    // 8. Multiple records: verify correct entity-to-DTO mapping.
    @Test
    void getAllStatsFrom_shouldMapAllDatabaseRecordsCorrectly() {

        LocalDate firstDate = LocalDate.of(2026, 11, 30);
        LocalDate secondDate = LocalDate.of(2026, 12, 1);
        LocalDate thirdDate = LocalDate.of(2026, 12, 2);

        List<DailyApplicationStats> databaseRecords = List.of(
                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(firstDate)
                        .applyCount(2)
                        .build(),

                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(secondDate)
                        .applyCount(4)
                        .build(),

                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(thirdDate)
                        .applyCount(6)
                        .build()
        );

        when(cacheService.getCacheVersion(anyString()))
                .thenReturn(0L);

        when(cacheService.<List<StatsResponse>>getCache(
                anyString(), any(TypeReference.class)))
                .thenReturn(null);

        when(repository.findByUserIdOrderByApplyDateAsc(userId))
                .thenReturn(databaseRecords);

        List<StatsResponse> result = service.getAllStatsFrom(userId);

        assertEquals(3, result.size());

        for (int i = 0; i < databaseRecords.size(); i++) {
            assertEquals(
                    databaseRecords.get(i).getApplyDate(),
                    result.get(i).date()
            );

            assertEquals(
                    databaseRecords.get(i).getApplyCount(),
                    result.get(i).count()
            );
        }
    }


    // 9. Cache version change: verify the latest version is used in cache key.
    @Test
    void getAllStatsFrom_shouldUseLatestCacheVersion() {

        long version = 5L;

        String versionKey = "analytics:stats:version:" + userId;
        String expectedCacheKey =
                "analytics:stats:all:v5:" + userId;

        List<StatsResponse> cachedStats = new ArrayList<>();

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(version);

        when(cacheService.<List<StatsResponse>>getCache(
                eq(expectedCacheKey), any(TypeReference.class)))
                .thenReturn(cachedStats);

        List<StatsResponse> result = service.getAllStatsFrom(userId);

        assertSame(cachedStats, result);

        verify(cacheService).getCache(
                eq(expectedCacheKey), any(TypeReference.class));

        verify(repository, never())
                .findByUserIdOrderByApplyDateAsc(userId);
    }


    private final LocalDate fromDate = LocalDate.of(2026, 11, 1);
    private final LocalDate toDate = LocalDate.of(2026, 12, 2);


    // 10. Cache hit: return cached stats without database access.
    @Test
    void getStatsForUserBetween_shouldReturnCachedStats() {

        long version = 2L;

        String versionKey = "analytics:stats:version:" + userId;

        String cacheKey = "analytics:stats:range:v2:"
                + userId + ":" + fromDate + ":" + toDate;

        List<StatsResponse> cachedStats = List.of(
                StatsResponse.builder()
                        .date(LocalDate.of(2026, 11, 15))
                        .count(4)
                        .build()
        );

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(version);

        when(cacheService.<List<StatsResponse>>getCache(
                eq(cacheKey), any(TypeReference.class)))
                .thenReturn(cachedStats);

        List<StatsResponse> result =
                service.getStatsForUserBetween(userId, fromDate, toDate);

        assertSame(cachedStats, result);
        assertEquals(1, result.size());

        verify(repository, never())
                .findByUserIdAndApplyDateBetweenOrderByApplyDateAsc(
                        any(UUID.class),
                        any(LocalDate.class),
                        any(LocalDate.class)
                );

        verify(cacheService, never())
                .addCache(anyString(), any(), any(Duration.class));
    }


    // 11. Cache miss: fetch records, map them and store in Redis.
    @Test
    void getStatsForUserBetween_shouldFetchAndCacheStatsOnCacheMiss() {

        long version = 1L;

        String cacheKey = "analytics:stats:range:v1:"
                + userId + ":" + fromDate + ":" + toDate;

        List<DailyApplicationStats> databaseRecords = List.of(
                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(LocalDate.of(2026, 11, 10))
                        .applyCount(3)
                        .build(),

                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(LocalDate.of(2026, 11, 20))
                        .applyCount(5)
                        .build()
        );

        when(cacheService.getCacheVersion(anyString()))
                .thenReturn(version);

        when(cacheService.<List<StatsResponse>>getCache(
                eq(cacheKey), any(TypeReference.class)))
                .thenReturn(null);

        when(repository.findByUserIdAndApplyDateBetweenOrderByApplyDateAsc(
                userId, fromDate, toDate))
                .thenReturn(databaseRecords);

        List<StatsResponse> result =
                service.getStatsForUserBetween(userId, fromDate, toDate);

        assertNotNull(result);
        assertEquals(2, result.size());

        assertEquals(LocalDate.of(2026, 11, 10), result.get(0).date());
        assertEquals(3, result.get(0).count());

        assertEquals(LocalDate.of(2026, 11, 20), result.get(1).date());
        assertEquals(5, result.get(1).count());

        verify(repository).findByUserIdAndApplyDateBetweenOrderByApplyDateAsc(
                userId, fromDate, toDate
        );

        verify(cacheService).addCache(
                eq(cacheKey),
                eq(result),
                eq(Duration.ofMinutes(10))
        );
    }


    // 12. Empty database result: return and cache an empty list.
    @Test
    void getStatsForUserBetween_shouldReturnEmptyListWhenNoRecordsExist() {

        when(cacheService.getCacheVersion(anyString()))
                .thenReturn(0L);

        when(cacheService.<List<StatsResponse>>getCache(
                anyString(), any(TypeReference.class)))
                .thenReturn(null);

        when(repository.findByUserIdAndApplyDateBetweenOrderByApplyDateAsc(
                userId, fromDate, toDate))
                .thenReturn(List.of());

        List<StatsResponse> result =
                service.getStatsForUserBetween(userId, fromDate, toDate);

        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(cacheService).addCache(
                anyString(),
                eq(result),
                eq(Duration.ofMinutes(10))
        );
    }


    // 13. Verify all database records are mapped correctly.
    @Test
    void getStatsForUserBetween_shouldMapAllRecordsCorrectly() {

        List<DailyApplicationStats> databaseRecords = List.of(
                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(LocalDate.of(2026, 11, 5))
                        .applyCount(2)
                        .build(),

                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(LocalDate.of(2026, 11, 15))
                        .applyCount(4)
                        .build(),

                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(LocalDate.of(2026, 11, 25))
                        .applyCount(6)
                        .build()
        );

        when(cacheService.getCacheVersion(anyString()))
                .thenReturn(0L);

        when(cacheService.<List<StatsResponse>>getCache(
                anyString(), any(TypeReference.class)))
                .thenReturn(null);

        when(repository.findByUserIdAndApplyDateBetweenOrderByApplyDateAsc(
                userId, fromDate, toDate))
                .thenReturn(databaseRecords);

        List<StatsResponse> result =
                service.getStatsForUserBetween(userId, fromDate, toDate);

        assertEquals(3, result.size());

        for (int i = 0; i < databaseRecords.size(); i++) {

            assertEquals(
                    databaseRecords.get(i).getApplyDate(),
                    result.get(i).date()
            );

            assertEquals(
                    databaseRecords.get(i).getApplyCount(),
                    result.get(i).count()
            );
        }
    }


    // 14. Verify exact user ID and date-range arguments passed to repository.
    @Test
    void getStatsForUserBetween_shouldUseCorrectDateRange() {

        when(cacheService.getCacheVersion(anyString()))
                .thenReturn(0L);

        when(cacheService.<List<StatsResponse>>getCache(
                anyString(), any(TypeReference.class)))
                .thenReturn(null);

        when(repository.findByUserIdAndApplyDateBetweenOrderByApplyDateAsc(
                userId, fromDate, toDate))
                .thenReturn(List.of());

        service.getStatsForUserBetween(userId, fromDate, toDate);

        verify(repository).findByUserIdAndApplyDateBetweenOrderByApplyDateAsc(
                eq(userId),
                eq(fromDate),
                eq(toDate)
        );
    }


    // 15. Verify latest cache version is used in the cache key.
    @Test
    void getStatsForUserBetween_shouldUseLatestCacheVersion() {

        long version = 5L;

        String expectedCacheKey = "analytics:stats:range:v5:"
                + userId + ":" + fromDate + ":" + toDate;

        List<StatsResponse> cachedStats = List.of();

        when(cacheService.getCacheVersion(anyString()))
                .thenReturn(version);

        when(cacheService.<List<StatsResponse>>getCache(
                eq(expectedCacheKey), any(TypeReference.class)))
                .thenReturn(cachedStats);

        List<StatsResponse> result =
                service.getStatsForUserBetween(userId, fromDate, toDate);

        assertSame(cachedStats, result);

        verify(cacheService).getCache(
                eq(expectedCacheKey),
                any(TypeReference.class)
        );

        verify(repository, never())
                .findByUserIdAndApplyDateBetweenOrderByApplyDateAsc(
                        any(UUID.class),
                        any(LocalDate.class),
                        any(LocalDate.class)
                );
    }


    // 16. Cache hit: return cached count without database access.
    @Test
    void getCountForDate_shouldReturnCachedCount() {

        int expectedCount = 5;
        long version = 2L;

        String versionKey = "analytics:stats:version:" + userId;

        String cacheKey = "analytics:stats:date:v2:"
                + userId + ":" + date;

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey), any(TypeReference.class)))
                .thenReturn(expectedCount);

        int result = service.getCountForDate(userId, date);

        assertEquals(expectedCount, result);

        verify(repository, never())
                .findByUserIdAndApplyDate(userId, date);

        verify(cacheService, never())
                .addCache(anyString(), any(), any(Duration.class));
    }


    // 17. Cache miss: retrieve count from database and cache it.
    @Test
    void getCountForDate_shouldFetchAndCacheCountOnCacheMiss() {

        int expectedCount = 8;
        long version = 1L;

        String cacheKey = "analytics:stats:date:v1:"
                + userId + ":" + date;

        DailyApplicationStats dailyStats = DailyApplicationStats.builder()
                .userId(userId)
                .applyDate(date)
                .applyCount(expectedCount)
                .build();

        when(cacheService.getCacheVersion(anyString()))
                .thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey), any(TypeReference.class)))
                .thenReturn(null);

        when(repository.findByUserIdAndApplyDate(userId, date))
                .thenReturn(java.util.Optional.of(dailyStats));

        int result = service.getCountForDate(userId, date);

        assertEquals(expectedCount, result);

        verify(repository).findByUserIdAndApplyDate(userId, date);

        verify(cacheService).addCache(
                eq(cacheKey),
                eq(expectedCount),
                eq(Duration.ofMinutes(10))
        );
    }


    // 18. Record not found: return zero and cache the result.
    @Test
    void getCountForDate_shouldReturnZeroWhenRecordDoesNotExist() {

        String cacheKey = "analytics:stats:date:v0:"
                + userId + ":" + date;

        when(cacheService.getCacheVersion(anyString()))
                .thenReturn(0L);

        when(cacheService.<Integer>getCache(
                eq(cacheKey), any(TypeReference.class)))
                .thenReturn(null);

        when(repository.findByUserIdAndApplyDate(userId, date))
                .thenReturn(java.util.Optional.empty());

        int result = service.getCountForDate(userId, date);

        assertEquals(0, result);

        verify(repository).findByUserIdAndApplyDate(userId, date);

        verify(cacheService).addCache(
                eq(cacheKey),
                eq(0),
                eq(Duration.ofMinutes(10))
        );
    }


    // 19. Cache version change: use the latest version in cache key.
    @Test
    void getCountForDate_shouldUseLatestCacheVersion() {

        long version = 5L;
        int expectedCount = 12;

        String expectedCacheKey = "analytics:stats:date:v5:"
                + userId + ":" + date;

        when(cacheService.getCacheVersion(anyString()))
                .thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(expectedCacheKey), any(TypeReference.class)))
                .thenReturn(expectedCount);

        int result = service.getCountForDate(userId, date);

        assertEquals(expectedCount, result);

        verify(cacheService).getCache(
                eq(expectedCacheKey),
                any(TypeReference.class)
        );

        verify(repository, never())
                .findByUserIdAndApplyDate(userId, date);
    }


    // 20. Existing database record has zero applications.
    @Test
    void getCountForDate_shouldReturnZeroWhenDatabaseCountIsZero() {

        DailyApplicationStats dailyStats = DailyApplicationStats.builder()
                .userId(userId)
                .applyDate(date)
                .applyCount(0)
                .build();

        when(cacheService.getCacheVersion(anyString()))
                .thenReturn(0L);

        when(cacheService.<Integer>getCache(
                anyString(), any(TypeReference.class)))
                .thenReturn(null);

        when(repository.findByUserIdAndApplyDate(userId, date))
                .thenReturn(java.util.Optional.of(dailyStats));

        int result = service.getCountForDate(userId, date);

        assertEquals(0, result);

        verify(cacheService).addCache(
                anyString(),
                eq(0),
                eq(Duration.ofMinutes(10))
        );
    }

    // 21.
    @Test
    void getCountForDate_service_shouldReturnCachedCount() {
        long version = 2L;
        int expectedCount = 5;

        String cacheKey = "analytics:stats:date:v" + version + ":" + userId + ":" + date;

        when(cacheService.getCacheVersion(expectedVersionKey)).thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(expectedCount);

        int result = service.getCountForDate(userId, date);

        assertEquals(expectedCount, result);

        verify(cacheService).getCacheVersion(expectedVersionKey);
        verify(repository, never()).findByUserIdAndApplyDate(any(), any());
        verify(cacheService, never()).addCache(anyString(), any(), any());
    }

    // 22
    @Test
    void getCountForDate_shouldFetchCountFromDatabase() {
        long version = 1L;
        int expectedCount = 8;

        String cacheKey = "analytics:stats:date:v" + version + ":" + userId + ":" + date;

        DailyApplicationStats stats = DailyApplicationStats.builder()
                .userId(userId)
                .applyDate(date)
                .applyCount(expectedCount)
                .build();

        when(cacheService.getCacheVersion(expectedVersionKey)).thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(null);

        when(repository.findByUserIdAndApplyDate(userId, date))
                .thenReturn(Optional.of(stats));

        int result = service.getCountForDate(userId, date);

        assertEquals(expectedCount, result);

        verify(repository).findByUserIdAndApplyDate(userId, date);

        verify(cacheService).addCache(
                eq(cacheKey),
                eq(expectedCount),
                eq(Duration.ofMinutes(10))
        );
    }

    // 23
    @Test
    void getCountForDate_shouldReturnZeroWhenNoRecordExists() {
        long version = 0L;

        String cacheKey = "analytics:stats:date:v" + version + ":" + userId + ":" + date;

        when(cacheService.getCacheVersion(expectedVersionKey)).thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(null);

        when(repository.findByUserIdAndApplyDate(userId, date))
                .thenReturn(Optional.empty());

        int result = service.getCountForDate(userId, date);

        assertEquals(0, result);

        verify(repository).findByUserIdAndApplyDate(userId, date);

        verify(cacheService).addCache(
                eq(cacheKey),
                eq(0),
                eq(Duration.ofMinutes(10))
        );
    }

    // 24
    @Test
    void getCountForDate_service_shouldUseLatestCacheVersion() {
        long version = 5L;
        int expectedCount = 12;

        String cacheKey = "analytics:stats:date:v" + version + ":" + userId + ":" + date;

        when(cacheService.getCacheVersion(expectedVersionKey)).thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(expectedCount);

        int result = service.getCountForDate(userId, date);

        assertEquals(expectedCount, result);

        verify(cacheService).getCache(
                eq(cacheKey),
                any(TypeReference.class)
        );

        verify(repository, never()).findByUserIdAndApplyDate(any(), any());
    }

    // 25
    @Test
    void getCountForDate_shouldCacheZeroWhenExistingRecordHasZeroCount() {
        long version = 3L;

        String cacheKey = "analytics:stats:date:v" + version + ":" + userId + ":" + date;

        DailyApplicationStats stats = DailyApplicationStats.builder()
                .userId(userId)
                .applyDate(date)
                .applyCount(0)
                .build();

        when(cacheService.getCacheVersion(expectedVersionKey)).thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(null);

        when(repository.findByUserIdAndApplyDate(userId, date))
                .thenReturn(Optional.of(stats));

        int result = service.getCountForDate(userId, date);

        assertEquals(0, result);

        verify(repository).findByUserIdAndApplyDate(userId, date);

        verify(cacheService).addCache(
                eq(cacheKey),
                eq(0),
                eq(Duration.ofMinutes(10))
        );
    }

    // 26
    @Test
    void getTotalApplications_shouldReturnCachedTotal() {
        long version = 2L;
        int expectedTotal = 25;

        String cacheKey = "analytics:stats:total:v" + version + ":" + userId;

        when(cacheService.getCacheVersion(expectedVersionKey)).thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(expectedTotal);

        int result = service.getTotalApplications(userId);

        assertEquals(expectedTotal, result);

        verify(cacheService).getCacheVersion(expectedVersionKey);
        verify(repository, never()).findByUserIdOrderByApplyDateAsc(any());
        verify(cacheService, never()).addCache(anyString(), any(), any());
    }

    // 27
    @Test
    void getTotalApplications_shouldCalculateTotalFromDatabase() {
        long version = 1L;

        String cacheKey = "analytics:stats:total:v" + version + ":" + userId;

        List<DailyApplicationStats> statsList = List.of(
                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(LocalDate.of(2026, 11, 30))
                        .applyCount(5)
                        .build(),
                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(LocalDate.of(2026, 12, 1))
                        .applyCount(8)
                        .build(),
                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(LocalDate.of(2026, 12, 2))
                        .applyCount(7)
                        .build()
        );

        int expectedTotal = 20;

        when(cacheService.getCacheVersion(expectedVersionKey)).thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(null);

        when(repository.findByUserIdOrderByApplyDateAsc(userId))
                .thenReturn(statsList);

        int result = service.getTotalApplications(userId);

        assertEquals(expectedTotal, result);

        verify(repository).findByUserIdOrderByApplyDateAsc(userId);

        verify(cacheService).addCache(
                eq(cacheKey),
                eq(expectedTotal),
                eq(Duration.ofMinutes(10))
        );
    }

    // 28
    @Test
    void getTotalApplications_shouldReturnZeroWhenNoRecordsExist() {
        long version = 0L;

        String cacheKey = "analytics:stats:total:v" + version + ":" + userId;

        when(cacheService.getCacheVersion(expectedVersionKey)).thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(null);

        when(repository.findByUserIdOrderByApplyDateAsc(userId))
                .thenReturn(List.of());

        int result = service.getTotalApplications(userId);

        assertEquals(0, result);

        verify(repository).findByUserIdOrderByApplyDateAsc(userId);

        verify(cacheService).addCache(
                eq(cacheKey),
                eq(0),
                eq(Duration.ofMinutes(10))
        );
    }

    // 29
    @Test
    void getTotalApplications_shouldUseLatestCacheVersion() {
        long version = 5L;
        int expectedTotal = 40;

        String cacheKey = "analytics:stats:total:v" + version + ":" + userId;

        when(cacheService.getCacheVersion(expectedVersionKey)).thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(expectedTotal);

        int result = service.getTotalApplications(userId);

        assertEquals(expectedTotal, result);

        verify(cacheService).getCache(
                eq(cacheKey),
                any(TypeReference.class)
        );

        verify(repository, never()).findByUserIdOrderByApplyDateAsc(any());
    }

    // 30
    @Test
    void getTotalApplications_shouldCacheZeroWhenTotalCountIsZero() {
        long version = 3L;

        String cacheKey = "analytics:stats:total:v" + version + ":" + userId;

        List<DailyApplicationStats> statsList = List.of(
                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(LocalDate.of(2026, 12, 1))
                        .applyCount(0)
                        .build(),
                DailyApplicationStats.builder()
                        .userId(userId)
                        .applyDate(LocalDate.of(2026, 12, 2))
                        .applyCount(0)
                        .build()
        );

        when(cacheService.getCacheVersion(expectedVersionKey)).thenReturn(version);

        when(cacheService.<Integer>getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(null);

        when(repository.findByUserIdOrderByApplyDateAsc(userId))
                .thenReturn(statsList);

        int result = service.getTotalApplications(userId);

        assertEquals(0, result);

        verify(repository).findByUserIdOrderByApplyDateAsc(userId);

        verify(cacheService).addCache(
                eq(cacheKey),
                eq(0),
                eq(Duration.ofMinutes(10))
        );
    }


}
