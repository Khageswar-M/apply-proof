package com.applyproof.applicationservice.service;

import com.applyproof.applicationservice.cache.CacheService;
import com.applyproof.applicationservice.dto.response.ApplicationResponse;
import com.applyproof.applicationservice.dto.response.PagedResponse;
import com.applyproof.applicationservice.exception.UserNotFoundException;
import com.applyproof.applicationservice.mapper.ApplicationMapper;
import com.applyproof.applicationservice.model.JobApplications;
import com.applyproof.applicationservice.repository.ApplicationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class ApplicationFilterServiceImpl implements ApplicationFilterService{

    private static final Duration CACHE_TTL = Duration.ofMinutes(10);
    private static final String VERSION_KEY = "user:apps:version:";

    private final ApplicationRepository repository;
    private final CacheService cacheService;

    public ApplicationFilterServiceImpl(
            ApplicationRepository repository,
            CacheService cacheService
    ){
        this.repository = repository;
        this.cacheService = cacheService;
    }


    @Override
    public PagedResponse<ApplicationResponse> latestApplications(String userId, int page, int size) {
        log.info("Latest applications service called by {}", userId);
        LocalDateTime startOfDay = LocalDateTime.now().toLocalDate().atStartOfDay();
        return since(userId, startOfDay, page, size, "latest");
    }

    @Override
    public PagedResponse<ApplicationResponse> lastWeekApplications(String userId, int page, int size) {
        log.info("Last week applications service called by {}", userId);
        return since(userId, LocalDateTime.now().minusWeeks(1), page, size, "last-week");
    }

    @Override
    public PagedResponse<ApplicationResponse> lastMonthApplications(String userId, int page, int size) {
        log.info("Last month applications service called by {}", userId);
        return since(userId, LocalDateTime.now().minusMonths(1), page, size, "last-month");
    }

    @Override
    public PagedResponse<ApplicationResponse> lastSixMonthApplications(String userId, int page, int size) {
        log.info("Last six month service called by {}", userId);
        return since(userId, LocalDateTime.now().minusMonths(6), page, size, "last-six-months");
    }

    @Override
    public PagedResponse<ApplicationResponse> lastYearApplications(String userId, int page, int size) {
        log.info("Last year applications service called by {}", userId);
        return since(userId, LocalDateTime.now().minusYears(1), page, size, "last-year");
    }

    // supported for paged response
    PagedResponse<ApplicationResponse> since(
            String userId,
            LocalDateTime from,
            int page,
            int size,
            String filter
    ) {

        UUID userUUID = UUID.fromString(userId);

        int safePage = Math.max(page, 0);
        int safeSize = Math.clamp(size, 1, 100);

        String versionKey = VERSION_KEY + userUUID;

        long version = cacheService.getCacheVersion(versionKey);

        String cacheKey = String.format(
                "user:app:filter:%s:v%d:%s:%d:%d",
                filter,
                version,
                userUUID,
                safePage,
                safeSize
        );

        // 1. Check Redis Cache
        PagedResponse<ApplicationResponse> cachedResponse =
                cacheService.getCache(
                        cacheKey,
                        new TypeReference<PagedResponse<ApplicationResponse>>() {}
                );

        if(cachedResponse != null) {
            log.info(
                    "Filter cache HIT: {}",
                    cacheKey
            );
            return cachedResponse;
        }

        log.info(
                "Filter cache MISS: {}",
                cacheKey
        );

        // 2. Fetch from database
        Pageable pageable = PageRequest.of(page, size);

        Page<JobApplications> applications =
                repository.findByUserIdSince(
                        userUUID,
                        from,
                        pageable
                );
        // 3. Convert to paged response
        PagedResponse<ApplicationResponse> response =
                toPagedResponse(applications);

        // 4. Store in Redis
        cacheService.addCache(
                cacheKey,
                response,
                CACHE_TTL
        );


        return response;
    }

    PagedResponse<ApplicationResponse> toPagedResponse(
            Page<JobApplications> applications
    ) {
        Page<ApplicationResponse> responsePage =
                applications.map(ApplicationMapper::toDto);

        return PagedResponse.fromPage(responsePage);
    }
}
