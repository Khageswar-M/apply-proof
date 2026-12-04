package com.applyproof.applicationservice.service;

import com.applyproof.applicationservice.cache.CacheService;
import com.applyproof.applicationservice.dto.request.ApplicationCreateRequest;
import com.applyproof.applicationservice.dto.request.ApplicationUpdateRequest;
import com.applyproof.applicationservice.dto.response.ApplicationResponse;
import com.applyproof.applicationservice.dto.response.PagedResponse;
import com.applyproof.applicationservice.exception.ApplicationNotFoundException;
import com.applyproof.applicationservice.grpc.AnalyticsServiceGrpcClient;
import com.applyproof.applicationservice.kafka.ApplicationEventProducer;
import com.applyproof.applicationservice.mapper.ApplicationMapper;
import com.applyproof.applicationservice.model.JobApplications;
import com.applyproof.applicationservice.repository.ApplicationRepository;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class ApplicationServiceImpl implements ApplicationService{

    private final ApplicationRepository repository;
    private final AnalyticsServiceGrpcClient grpcClient;
    private final ApplicationEventProducer kafkaProducer;
    private final CacheService cacheService;

    private static final Duration APPLICATION_CACHE_TTL = Duration.ofMinutes(10);
    private static final String USER_APPLICATION_CACHE_PREFIX = "user:apps:page:";
    private static final String USER_APPLICATION_VERSION_PREFIX = "user:apps:version:";
    private static final String COMPANY_SEARCH_CACHE_PREFIX = "user:apps:search";

    public ApplicationServiceImpl(
            ApplicationRepository repository,
            AnalyticsServiceGrpcClient grpcClient,
            ApplicationEventProducer kafkaProducer,
            CacheService cacheService
    ){
        this.repository = repository;
        this.grpcClient = grpcClient;
        this.kafkaProducer = kafkaProducer;
        this.cacheService = cacheService;
    }

    // for testing: userId: "a12f5e90-7b3c-4d81-9a62-1f8e0c5b7d30"

    @Override
    public List<ApplicationResponse> getAllApplications(String userId) {

        List<JobApplications> applications = repository.findByUserId(UUID.fromString(userId));

        log.info("Applications fetched successfully for userId: {}", userId);

        return applications.stream()
                .map(application -> ApplicationResponse.builder()
                        .id(application.getId().toString())
                        .companyName(application.getCompanyName())
                        .jobBoard(application.getJobBoard())
                        .jobRole(application.getJobRole())
                        .appliedResumeName(application.getAppliedResumeName())
                        .currentStatus(application.getCurrentStatus())
                        .note(application.getNote())
                        .appliedDateTime(application.getAppliedDateTime().toString())
                        .build()
                )
                .toList();
    }

    @Override
    public PagedResponse<ApplicationResponse> getAllApplicationsByUserId(String userId, int page, int size) {

        // 1. Validate user ID and pagination parameters.
        UUID parsedUserId = UUID.fromString(userId);

        int safePage = Math.max(page, 0);
        int safeSize = Math.clamp(size, 1, 100);

        // 2. Retrieve the current cache version
        String versionKey = USER_APPLICATION_VERSION_PREFIX + userId;

        long cacheVersion = cacheService.getCacheVersion(versionKey);

        // 3. Generate a version based cache key.
        String cacheKey = USER_APPLICATION_CACHE_PREFIX
                + "v" + cacheVersion + ":"
                + userId + ":"
                + safePage + ":"
                + safeSize;

        // 4. Check Redis before querying MySQL.
        PagedResponse<ApplicationResponse> cachedResponse =
                cacheService.getCache(
                        cacheKey,
                        new TypeReference<PagedResponse<ApplicationResponse>>() {}
                );

        if(cachedResponse != null) {

            log.info(
                    "Redis cache HIT for userId: {}, page: {}, size: {}",
                    userId,
                    safePage,
                    safeSize
            );

            return cachedResponse;
        }

        log.info(
                "Redis cache MISS for userId: {}, page: {}, size: {}",
                userId,
                safePage,
                safeSize
        );

        // 5. Fetch data from MySQL
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "appliedDateTime")
                        .and(Sort.by(Sort.Direction.DESC, "id"))
        );



        Page<JobApplications> applicationsPage = repository.findByUserId(parsedUserId, pageable);

        // 6. Convert entity page into response page.
        Page<ApplicationResponse> responsePage = applicationsPage.map(application ->
                    ApplicationResponse.builder()
                            .id(application.getId().toString())
                            .companyName(application.getCompanyName())
                            .jobBoard(application.getJobBoard())
                            .jobRole(application.getJobRole())
                            .appliedResumeName(application.getAppliedResumeName())
                            .currentStatus(application.getCurrentStatus())
                            .note(application.getNote())
                            .appliedDateTime(application.getAppliedDateTime().toString())
                            .build()
                );

        PagedResponse<ApplicationResponse> response =
                PagedResponse.fromPage(responsePage);

        // 7. Store the response in Redis
        cacheService.addCache(
                cacheKey,
                response,
                APPLICATION_CACHE_TTL
        );

        log.info(
                "Fetched page {} (size {}) of {} total applications for userId: {}",
                responsePage.getNumber(),
                responsePage.getSize(),
                responsePage.getTotalElements(),
                userId
        );


        return response;
    }

    @Override
    public ApplicationResponse updateApplication(
            String applicationId,
            String userId,
            ApplicationUpdateRequest request) {

        // 1. Find existing application.
        JobApplications existingApplication =
                repository.findByIdAndUserId(UUID.fromString(applicationId), UUID.fromString(userId))
                        .orElseThrow(() ->
                                new ApplicationNotFoundException("Job application not found!"));

        // 2. Update application fields.
        existingApplication.setCompanyName(request.companyName());
        existingApplication.setJobBoard(request.jobBoard());
        existingApplication.setJobRole(request.jobRole());
        existingApplication.setAppliedResumeName(request.appliedResumeName());
        existingApplication.setCurrentStatus(request.currentStatus());
        existingApplication.setNote(request.note());

        // 3. Persist changes in MySQL
        JobApplications updatedApplication = repository.save(existingApplication);

        // 4. Invalidate the user's pagination application cache
        invalidateApplicationCacheAfterCommit(userId);

        log.info("Application updated successfully for application id {}", applicationId);

        // 5. Return updated response
        return ApplicationMapper.toDto(updatedApplication);
    }

    @Override
    public ApplicationResponse createApplication(
            String userId,
            ApplicationCreateRequest request
    ) {

        // 1. Build the application entity.
        JobApplications jobApplications = JobApplications.builder()
                .userId(UUID.fromString(userId))
                .companyName(request.companyName())
                .jobBoard(request.jobBoard())
                .jobRole(request.jobRole())
                .appliedResumeName(request.appliedResumeName())
                .currentStatus(request.currentStatus())
                .note(request.note())
                .appliedDateTime(
                        LocalDateTime.parse(request.appliedDateTime())
                )
                .build();

        // 2. Save the application in MySQL.
        JobApplications newJobApplication =
                repository.save(jobApplications);

        // 3. Invalidate existing paginated application caches.
        invalidateApplicationCacheAfterCommit(userId);

        // 4. Publish application event to Kafka.
        kafkaProducer.publishApplyEvent(
                newJobApplication.getUserId().toString(),
                newJobApplication.getAppliedDateTime()
                        .toLocalDate()
                        .toString()
        );

        log.info(
                "Application created successfully for userId: {}, applicationId: {}",
                userId,
                newJobApplication.getId()
        );

        // 5. Return the created application.
        return ApplicationMapper.toDto(newJobApplication);
    }

    @Override
    public void deleteApplication(String applicationId, String userId) {

        // 1. Find the application belonging to the user.
        JobApplications jobApplication = repository.findByIdAndUserId(
                        UUID.fromString(applicationId),
                        UUID.fromString(userId)
                )
                .orElseThrow(() ->
                        new ApplicationNotFoundException("Application not found")
                );

        // 2. Delete the application from MySQL.
        repository.delete(jobApplication);

        // 3. Invalidate the user's paginated application cache after commit.
        invalidateApplicationCacheAfterCommit(userId);

        log.info(
                "Application deleted successfully: {} for userId: {}",
                applicationId,
                userId
        );
    }

    @Override
    public PagedResponse<ApplicationResponse> searchByCompany(String userId, String companyName, int page, int size) {

        // 1. Validate search input.
        if(companyName == null || companyName.isBlank()){
            throw new ApplicationNotFoundException("Application not found");
        }

        UUID parsedUserId = UUID.fromString(userId);

        int safePage = Math.max(page, 0);
        int safeSize = Math.clamp(size, 1, 100);

        String normalizedCompanyName = companyName.trim().toLowerCase();

        // 2. Retrieve current user cache version
        String versionKey = USER_APPLICATION_VERSION_PREFIX + userId;

        long cacheVersion = cacheService.getCacheVersion(versionKey);

        // 3. Generate company search cache key
        String cacheKey = COMPANY_SEARCH_CACHE_PREFIX
                + "v" + cacheVersion + ":"
                + userId + ":"
                + normalizedCompanyName + ":"
                + safePage + ":"
                + safeSize;

        // 4. Check Redis Cache.
        PagedResponse<ApplicationResponse> cachedResponse =
                cacheService.getCache(
                        cacheKey,
                        new TypeReference<PagedResponse<ApplicationResponse>>() {}
                );

        if(cachedResponse != null) {
            log.info(
                    "Company search cache HIT for userId: {}, company: {}",
                    userId,
                    companyName
            );

            return cachedResponse;
        }

        log.info(
                "Company search cache MISS for userId: {}, company: {}",
                userId,
                companyName
        );

        // 5. Fetch matching applications from MySQL
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(
                        Sort.Direction.DESC, "appliedDateTime"
                ).and(
                        Sort.by(Sort.Direction.DESC, "id")
                )
        );

        Page<JobApplications> jobApplications =
                repository.findByUserIdAndCompanyNameStartingWith(
                        parsedUserId,
                        companyName.trim(),
                        pageable
                );


        // 6. Convert entites into response DTOs.
        Page<ApplicationResponse> responsePage =
                jobApplications.map(response ->
                        ApplicationResponse.builder()
                                .id(response.getId().toString())
                                .companyName(response.getCompanyName())
                                .jobBoard(response.getJobBoard())
                                .jobRole(response.getJobRole())
                                .appliedResumeName(response.getAppliedResumeName())
                                .currentStatus(response.getCurrentStatus())
                                .note(response.getNote())
                                .appliedDateTime(response.getAppliedDateTime().toString())
                                .build()
                        );

        PagedResponse<ApplicationResponse> response =
                PagedResponse.fromPage(responsePage);

        // 7. Store search result in Redis.
        cacheService.addCache(
                cacheKey,
                response,
                APPLICATION_CACHE_TTL
        );

        return response;
    }

    private void invalidateApplicationCache(String userId) {
        String versionKey = USER_APPLICATION_VERSION_PREFIX + userId;
        cacheService.invalidateUserCache(versionKey);
    }

    private void invalidateApplicationCacheAfterCommit(String userId) {
        Runnable invalidation = () -> invalidateApplicationCache(userId);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            invalidation.run();
                        }
                    }
            );
        } else {
            invalidation.run();
        }
    }

}
