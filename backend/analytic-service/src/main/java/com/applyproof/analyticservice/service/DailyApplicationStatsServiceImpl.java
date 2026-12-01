package com.applyproof.analyticservice.service;

import com.applyproof.analyticservice.cache.CacheService;
import com.applyproof.analyticservice.dto.response.StatsResponse;
import com.applyproof.analyticservice.modal.DailyApplicationStats;
import com.applyproof.analyticservice.repository.DailyApplicationStatsRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class DailyApplicationStatsServiceImpl implements DailyApplicationStatsService{

    private final DailyApplicationStatsRepository repository;
    private final CacheService cacheService;

    private static final String ANALYTICS_VERSION_KEY_PREFIX = "analytics:stats:version:";
    private static final Duration ANALYTICS_CACHE_TTL = Duration.ofMinutes(10);

    public DailyApplicationStatsServiceImpl(
            DailyApplicationStatsRepository repository,
            CacheService cacheService
    ){
        this.repository = repository;
        this.cacheService = cacheService;
    }

    @Override
    public void recordApplication(UUID userId, LocalDate date) {

        // 1. Try to bump an existing row for that day
        int updated = repository.increment(userId, date);
        if(updated > 0) {
            invalidateAnalyticsCache(userId);
            return;
        }

        // 2. No row exists, so create one with count = 1
        try {
            repository.save(DailyApplicationStats.builder()
                    .userId(userId)
                    .applyDate(date)
                    .applyCount(1)
                    .build());

            log.info("New application recorded by user id {}", userId);

            invalidateAnalyticsCache(userId);

        }catch (DataIntegrityViolationException ex){
            // Another request inserted the same (user, date) row first
            // The unique constraint rejected ours, so just increment theirs.
            repository.increment(userId, date);

            log.info("Existing record count updated by user id {}", userId);

            invalidateAnalyticsCache(userId);
        }
    }

    @Override
    public List<StatsResponse> getAllStatsFrom(UUID userId) {

        // 1. Get the current cache version.
        String versionKey = "analytics:stats:version:" + userId;
        long version = cacheService.getCacheVersion(versionKey);

        // 2. Generate a version-based cache key
        String cacheKey = "analytics:stats:all:v" + version + ":" + userId;

        // 3. Check Redis cache.
        List<StatsResponse> cachedStats = cacheService.getCache(
                cacheKey,
                new TypeReference<List<StatsResponse>>() {}
        );

        if (cachedStats != null) {
            log.info(
                    "Returning cached analytics stats for user id {}",
                    userId
            );

            return cachedStats;
        }

        // 4. Cache miss: fetch data from the database.
        List<DailyApplicationStats> applications =
                repository.findByUserIdOrderByApplyDateAsc(userId);

        List<StatsResponse> stats = applications.stream()
                        .map(application -> StatsResponse.builder()
                                .date(application.getApplyDate())
                                .count(application.getApplyCount())
                                .build())
                                .toList();

        log.info("Fetched all stats from user id {}", userId);


        // 5. Store the result in Redis.
        cacheService.addCache(cacheKey, stats, ANALYTICS_CACHE_TTL);

        return stats;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StatsResponse> getStatsForUserBetween(
            UUID userId,
            LocalDate from,
            LocalDate to
    ) {

        // 1. Get the current analytics cache version
        String versionKey = "analytics:stats:version:" + userId;
        long version = cacheService.getCacheVersion(versionKey);

        // 2. Generate a unique cache key for this date range.
        String cacheKey = "analytics:stats:range:v" + version
                + ":" + userId
                + ":" + from
                + ":" + to;

        // 3. Check Redis.
        List<StatsResponse> cachedStats = cacheService.getCache(
                cacheKey,
                new TypeReference<List<StatsResponse>>() {}
        );

        if(cachedStats != null) {
            log.info(
                    "Returning cached date-range stats for user id {}", userId
            );

            return cachedStats;
        }

        // 4. Cache miss: fetch data from the database
        List<DailyApplicationStats> stats =
                repository.findByUserIdAndApplyDateBetweenOrderByApplyDateAsc(
                        userId,
                        from,
                        to
                );

        List<StatsResponse> response = stats.stream()
                .map(
                        stat -> StatsResponse.builder()
                                .date(stat.getApplyDate())
                                .count(stat.getApplyCount())
                                .build())
                .toList();

        // 5. Store the response in Redis for 10 minutes.
        cacheService.addCache(
                cacheKey,
                response,
                ANALYTICS_CACHE_TTL
        );

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public int getCountForDate(UUID userId, LocalDate date) {
        log.info("Get count for date requested by user {}", userId);

        // 1. Get the current analytics cache version
        String versionKey = "analytics:stats:version:" + userId;
        long version = cacheService.getCacheVersion(versionKey);

        // 2. Generate the cache key
        String cacheKey = "analytics:stats:date:v" + version
                + ":" + userId
                + ":" + date;

        // 3. Check Redis cache.
        Integer cachedCount = cacheService.getCache(
                cacheKey,
                new TypeReference<Integer>() {}
        );

        if(cachedCount != null) {
            log.info("Returning cached daily count for user {}", userId);
            return cachedCount;
        }

        // 4. Cache miss: fetch count from the database
        int count = repository.findByUserIdAndApplyDate(userId, date)
                .map(DailyApplicationStats::getApplyCount)
                .orElse(0);

        // 5. Store the result in Redis.
        cacheService.addCache(
                cacheKey,
                count,
                ANALYTICS_CACHE_TTL
        );


        return count;
    }

    @Override
    @Transactional(readOnly = true)
    public int getTotalApplications(UUID userId) {

        // 1. Get the current analytics cache version.
        String versionKey = "analytics:stats:version:" + userId;
        long version = cacheService.getCacheVersion(versionKey);

        // 2. Generate the cache key
        String cacheKey = "analytics:stats:total:v"
                + version + ":" + userId;

        // 3. Check Redis cache.
        Integer cachedTotal = cacheService.getCache(
                cacheKey,
                new TypeReference<Integer>() {}
        );

        if(cachedTotal != null) {
            log.info("Returning cached total applications for user {}", userId);
            return cachedTotal;
        }

        // 4. Cache miss: calculate the total from the database
        int total = repository.findByUserIdOrderByApplyDateAsc(userId)
                .stream()
                .mapToInt(DailyApplicationStats::getApplyCount)
                .sum();

        // 5. Store the result in Redis
        cacheService.addCache(
                cacheKey,
                total,
                ANALYTICS_CACHE_TTL
        );

        return total;
    }

    private void invalidateAnalyticsCache(UUID userId) {
        String versionKey = ANALYTICS_VERSION_KEY_PREFIX + userId;
        cacheService.invalidateUserCache(versionKey);
    }
}
