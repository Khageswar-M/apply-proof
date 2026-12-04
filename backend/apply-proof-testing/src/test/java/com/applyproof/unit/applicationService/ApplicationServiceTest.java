
package com.applyproof.unit.applicationService;

import com.applyproof.applicationservice.dto.request.ApplicationCreateRequest;
import com.applyproof.applicationservice.dto.request.ApplicationUpdateRequest;
import com.applyproof.applicationservice.dto.response.ApplicationResponse;
import com.applyproof.applicationservice.dto.response.PagedResponse;
import com.applyproof.applicationservice.exception.ApplicationNotFoundException;
import com.applyproof.applicationservice.model.JobApplications;
import com.applyproof.applicationservice.service.ApplicationServiceImpl;
import com.applyproof.applicationservice.repository.ApplicationRepository;
import com.applyproof.applicationservice.grpc.AnalyticsServiceGrpcClient;
import com.applyproof.applicationservice.kafka.ApplicationEventProducer;
import com.applyproof.applicationservice.cache.CacheService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.core.type.TypeReference;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock
    private ApplicationRepository repository;

    @Mock
    private AnalyticsServiceGrpcClient grpcClient;

    @Mock
    private ApplicationEventProducer kafkaProducer;

    @Mock
    private CacheService cacheService;

    @InjectMocks
    private ApplicationServiceImpl applicationService;

    private UUID userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
    }

    @Test
    void shouldReturnAllApplications() {

        // Arrange
        var app1 = new JobApplications();
        app1.setId(UUID.randomUUID());
        app1.setCompanyName("Google");
        app1.setAppliedDateTime(LocalDateTime.now());

        var app2 = new JobApplications();
        app2.setId(UUID.randomUUID());
        app2.setCompanyName("Microsoft");
        app2.setAppliedDateTime(LocalDateTime.now());

        when(repository.findByUserId(userId))
                .thenReturn(List.of(app1, app2));

        // Act
        var result = applicationService
                .getAllApplications(userId.toString());

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());

        assertEquals("Google", result.get(0).companyName());
        assertEquals("Microsoft", result.get(1).companyName());

        verify(repository, times(1))
                .findByUserId(userId);
    }

    @Test
    void shouldReturnCachedApplicationsWhenCacheHit() {

        // Arrange
        String userId = UUID.randomUUID().toString();

        int page = 0;
        int size = 10;

        String versionKey = "user:apps:version:" + userId;
        String cacheKey = "user:apps:page:v1:" + userId + ":0:10";

        ApplicationResponse application = ApplicationResponse.builder()
                .id(UUID.randomUUID().toString())
                .companyName("Google")
                .appliedDateTime(LocalDateTime.now().toString())
                .build();

        PagedResponse<ApplicationResponse> cachedResponse =
                mock(PagedResponse.class);

        when(cacheService.getCacheVersion(versionKey)).thenReturn(1L);

        when(cacheService.getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(cachedResponse);

        // Act
        PagedResponse<ApplicationResponse> result =
                applicationService.getAllApplicationsByUserId(userId, page, size);

        // Assert
        assertNotNull(result);
        assertSame(cachedResponse, result);

        verify(cacheService).getCacheVersion(versionKey);
        verify(cacheService).getCache(eq(cacheKey), any(TypeReference.class));

        // MySQL should not be queried on a cache hit.
        verifyNoInteractions(repository);

        // No cache write should happen.
        verify(cacheService, never()).addCache(
                anyString(),
                any(),
                any(Duration.class)
        );
    }

    @Test
    void shouldFetchApplicationsFromDatabaseWhenCacheMiss() {

        // Arrange
        UUID parsedUserId = UUID.randomUUID();
        String userId = parsedUserId.toString();

        int page = 1;
        int size = 20;

        String versionKey = "user:apps:version:" + userId;
        String cacheKey = "user:apps:page:v3:" + userId + ":1:20";

        JobApplications app1 = new JobApplications();
        app1.setId(UUID.randomUUID());
        app1.setCompanyName("Google");
        app1.setAppliedDateTime(LocalDateTime.of(2026, 12, 1, 10, 0));

        JobApplications app2 = new JobApplications();
        app2.setId(UUID.randomUUID());
        app2.setCompanyName("Microsoft");
        app2.setAppliedDateTime(LocalDateTime.of(2026, 12, 1, 11, 0));

        Pageable expectedPageable = PageRequest.of(
                page,
                size,
                org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.DESC,
                        "appliedDateTime"
                ).and(
                        org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.DESC,
                                "id"
                        )
                )
        );

        Page<JobApplications> applicationsPage = new PageImpl<>(
                List.of(app1, app2),
                expectedPageable,
                42
        );

        when(cacheService.getCacheVersion(versionKey)).thenReturn(3L);

        when(cacheService.getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(null);

        when(repository.findByUserId(
                eq(parsedUserId),
                any(Pageable.class)
        )).thenReturn(applicationsPage);

        // Act
        PagedResponse<ApplicationResponse> result =
                applicationService.getAllApplicationsByUserId(userId, page, size);

        // Assert
        assertNotNull(result);

        assertEquals(2, result.content().size());

        assertEquals("Google", result.content().get(0).companyName());
        assertEquals("Microsoft", result.content().get(1).companyName());

        assertEquals(app1.getId().toString(), result.content().get(0).id());
        assertEquals(app2.getId().toString(), result.content().get(1).id());

        assertEquals(1, result.page());
        assertEquals(20, result.size());
        assertEquals(42, result.totalElements());
        assertEquals(3, result.totalPages());

        // Verify database interaction.
        verify(repository).findByUserId(
                eq(parsedUserId),
                any(Pageable.class)
        );

        // Verify Redis cache version and cache lookup.
        verify(cacheService).getCacheVersion(versionKey);
        verify(cacheService).getCache(eq(cacheKey), any(TypeReference.class));

        // Verify the result is stored in Redis.
        verify(cacheService).addCache(
                eq(cacheKey),
                same(result),
                any(Duration.class)
        );
    }

    @Test
    void shouldNormalizeInvalidPaginationParameters() {

        // Arrange
        UUID parsedUserId = UUID.randomUUID();
        String userId = parsedUserId.toString();

        String versionKey = "user:apps:version:" + userId;

        when(cacheService.getCacheVersion(versionKey)).thenReturn(0L);

        when(cacheService.getCache(
                anyString(),
                any(TypeReference.class)
        )).thenReturn(mock(PagedResponse.class));

        // Act
        PagedResponse<ApplicationResponse> result =
                applicationService.getAllApplicationsByUserId(userId, -5, 500);

        // Assert
        assertNotNull(result);

        // Normalized page = 0, normalized size = 100.
        verify(cacheService).getCache(
                eq("user:apps:page:v0:" + userId + ":0:100"),
                any(TypeReference.class)
        );

        verifyNoInteractions(repository);
    }

    @Test
    void shouldUpdateApplicationSuccessfully() {

        // Arrange
        UUID applicationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        String applicationIdString = applicationId.toString();
        String userIdString = userId.toString();

        JobApplications existingApplication = new JobApplications();

        existingApplication.setId(applicationId);
        existingApplication.setCompanyName("Google");
        existingApplication.setAppliedDateTime(
                LocalDateTime.of(2026, 12, 1, 10, 0)
        );

        ApplicationUpdateRequest request = new ApplicationUpdateRequest(
                "Microsoft",
                "LinkedIn",
                "Java Developer",
                "Java_Resume_v2.pdf",
                null,
                "Updated application details"
        );

        when(repository.findByIdAndUserId(applicationId, userId))
                .thenReturn(Optional.of(existingApplication));

        when(repository.save(any(JobApplications.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        ApplicationResponse result = applicationService.updateApplication(
                applicationIdString,
                userIdString,
                request
        );

        // Assert
        assertNotNull(result);

        assertEquals(applicationIdString, result.id());
        assertEquals("Microsoft", result.companyName());

        // Verify updated entity fields.
        assertEquals("Microsoft", existingApplication.getCompanyName());
        assertEquals("LinkedIn", existingApplication.getJobBoard());
        assertEquals("Java Developer", existingApplication.getJobRole());
        assertEquals("Java_Resume_v2.pdf",
                existingApplication.getAppliedResumeName());
        assertEquals("Updated application details",
                existingApplication.getNote());

        // Verify repository interactions.
        verify(repository).findByIdAndUserId(applicationId, userId);
        verify(repository).save(existingApplication);

        // Verify Redis cache invalidation.
        verify(cacheService).invalidateUserCache(
                "user:apps:version:" + userIdString
        );
    }

    @Test
    void shouldThrowExceptionWhenApplicationNotFound() {

        // Arrange
        UUID applicationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        ApplicationUpdateRequest request = new ApplicationUpdateRequest(
                "Microsoft",
                "LinkedIn",
                "Java Developer",
                "Java_Resume_v2.pdf",
                null,
                "Updated application details"
        );

        when(repository.findByIdAndUserId(applicationId, userId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                ApplicationNotFoundException.class,
                () -> applicationService.updateApplication(
                        applicationId.toString(),
                        userId.toString(),
                        request
                )
        );

        // Application should not be saved.
        verify(repository).findByIdAndUserId(applicationId, userId);
        verify(repository, never()).save(any(JobApplications.class));

        // Cache should not be invalidated.
        verifyNoInteractions(cacheService);
    }

    @Test
    void shouldInvalidateCacheOnlyAfterTransactionCommit() {

        // Arrange
        UUID applicationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        JobApplications existingApplication = new JobApplications();
        existingApplication.setId(applicationId);
        existingApplication.setCompanyName("Google");
        existingApplication.setAppliedDateTime(LocalDateTime.now());

        ApplicationUpdateRequest request = new ApplicationUpdateRequest(
                "Microsoft",
                "LinkedIn",
                "Java Developer",
                "Java_Resume_v2.pdf",
                null,
                "Updated application details"
        );

        when(repository.findByIdAndUserId(applicationId, userId))
                .thenReturn(Optional.of(existingApplication));

        when(repository.save(any(JobApplications.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransactionSynchronizationManager.initSynchronization();

        try {
            // Act
            applicationService.updateApplication(
                    applicationId.toString(),
                    userId.toString(),
                    request
            );

            // Before commit, cache must not be invalidated.
            verify(cacheService, never()).invalidateUserCache(anyString());

            // Simulate transaction commit.
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);

            // After commit, cache must be invalidated once with the expected key.
            verify(cacheService).invalidateUserCache("user:apps:version:" + userId);
            verifyNoMoreInteractions(cacheService);

        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void shouldCreateApplicationSuccessfully() {

        // Arrange
        UUID userId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();

        String appliedDateTime = "2026-12-02T10:30:00";

        ApplicationCreateRequest request = new ApplicationCreateRequest(
                userId.toString(),
                "Google",
                "LinkedIn",
                "Java Developer",
                "Java_Resume_v2.pdf",
                null,
                "Applied through LinkedIn",
                appliedDateTime
        );

        JobApplications savedApplication = JobApplications.builder()
                .id(applicationId)
                .userId(userId)
                .companyName("Google")
                .jobBoard("LinkedIn")
                .jobRole("Java Developer")
                .appliedResumeName("Java_Resume_v2.pdf")
                .currentStatus(null)
                .note("Applied through LinkedIn")
                .appliedDateTime(LocalDateTime.parse(appliedDateTime))
                .build();

        when(repository.save(any(JobApplications.class)))
                .thenReturn(savedApplication);

        // Act
        ApplicationResponse result = applicationService.createApplication(
                userId.toString(),
                request
        );

        // Assert
        assertNotNull(result);

        assertEquals(applicationId.toString(), result.id());
        assertEquals("Google", result.companyName());
        assertEquals("LinkedIn", result.jobBoard());
        assertEquals("Java Developer", result.jobRole());
        assertEquals("Java_Resume_v2.pdf", result.appliedResumeName());

        verify(repository).save(any(JobApplications.class));

        verify(kafkaProducer).publishApplyEvent(
                userId.toString(),
                "2026-12-02"
        );
    }

    @Test
    void shouldMapCreateRequestToApplicationEntity() {

        // Arrange
        UUID userId = UUID.randomUUID();

        String appliedDateTime = "2026-12-02T10:30:00";

        ApplicationCreateRequest request = new ApplicationCreateRequest(
                userId.toString(),
                "Microsoft",
                "Naukri",
                "Java Full Stack Developer",
                "Java_Resume_v3.pdf",
                null,
                "Application submitted",
                appliedDateTime
        );

        JobApplications savedApplication = JobApplications.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .companyName("Microsoft")
                .appliedDateTime(LocalDateTime.parse(appliedDateTime))
                .build();

        when(repository.save(any(JobApplications.class)))
                .thenReturn(savedApplication);

        ArgumentCaptor<JobApplications> captor =
                ArgumentCaptor.forClass(JobApplications.class);

        // Act
        applicationService.createApplication(userId.toString(), request);

        // Assert
        verify(repository).save(captor.capture());

        JobApplications capturedApplication = captor.getValue();

        assertEquals(userId, capturedApplication.getUserId());
        assertEquals("Microsoft", capturedApplication.getCompanyName());
        assertEquals("Naukri", capturedApplication.getJobBoard());
        assertEquals("Java Full Stack Developer",
                capturedApplication.getJobRole());
        assertEquals("Java_Resume_v3.pdf",
                capturedApplication.getAppliedResumeName());
        assertEquals("Application submitted", capturedApplication.getNote());
        assertEquals(
                LocalDateTime.parse(appliedDateTime),
                capturedApplication.getAppliedDateTime()
        );
    }

    @Test
    void shouldInvalidateApplicationCacheAfterCreation() {

        // Arrange
        UUID userId = UUID.randomUUID();

        String appliedDateTime = "2026-12-02T10:30:00";

        ApplicationCreateRequest request = new ApplicationCreateRequest(
                userId.toString(),
                "Amazon",
                "LinkedIn",
                "Java Developer",
                "Resume.pdf",
                null,
                "Applied",
                appliedDateTime
        );

        JobApplications savedApplication = JobApplications.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .companyName("Amazon")
                .appliedDateTime(LocalDateTime.parse(appliedDateTime))
                .build();

        when(repository.save(any(JobApplications.class)))
                .thenReturn(savedApplication);

        // Act
        applicationService.createApplication(userId.toString(), request);

        // Assert
        verify(cacheService).invalidateUserCache(
                "user:apps:version:" + userId
        );
    }

    @Test
    void shouldPublishApplicationEventToKafka() {

        // Arrange
        UUID userId = UUID.randomUUID();

        String appliedDateTime = "2026-12-02T14:45:00";

        ApplicationCreateRequest request = new ApplicationCreateRequest(
                userId.toString(),
                "Infosys",
                "Naukri",
                "Java Developer",
                "Resume.pdf",
                null,
                "Applied successfully",
                appliedDateTime
        );

        JobApplications savedApplication = JobApplications.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .appliedDateTime(LocalDateTime.parse(appliedDateTime))
                .build();

        when(repository.save(any(JobApplications.class)))
                .thenReturn(savedApplication);

        // Act
        applicationService.createApplication(userId.toString(), request);

        // Assert
        verify(kafkaProducer).publishApplyEvent(
                userId.toString(),
                "2026-12-02"
        );
    }

    @Test
    void shouldThrowExceptionWhenAppliedDateTimeIsInvalid() {

        // Arrange
        UUID userId = UUID.randomUUID();

        ApplicationCreateRequest request = new ApplicationCreateRequest(
                userId.toString(),
                "Google",
                "LinkedIn",
                "Java Developer",
                "Resume.pdf",
                null,
                "Applied",
                "invalid-date"
        );

        // Act & Assert
        assertThrows(
                java.time.format.DateTimeParseException.class,
                () -> applicationService.createApplication(
                        userId.toString(),
                        request
                )
        );

        verifyNoInteractions(repository);
        verifyNoInteractions(kafkaProducer);
        verifyNoInteractions(cacheService);
    }

    @Test
    void shouldDeleteApplicationSuccessfully() {

        // Arrange
        UUID applicationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        JobApplications existingApplication = JobApplications.builder()
                .id(applicationId)
                .userId(userId)
                .companyName("Google")
                .appliedDateTime(LocalDateTime.now())
                .build();

        when(repository.findByIdAndUserId(applicationId, userId))
                .thenReturn(Optional.of(existingApplication));

        // Act
        assertDoesNotThrow(() ->
                applicationService.deleteApplication(
                        applicationId.toString(),
                        userId.toString()
                )
        );

        // Assert
        verify(repository).findByIdAndUserId(applicationId, userId);
        verify(repository).delete(existingApplication);

        verify(cacheService).invalidateUserCache(
                "user:apps:version:" + userId
        );
    }

    @Test
    void shouldThrowExceptionWhenDeletingNonExistingApplication() {

        // Arrange
        UUID applicationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(repository.findByIdAndUserId(applicationId, userId))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                ApplicationNotFoundException.class,
                () -> applicationService.deleteApplication(
                        applicationId.toString(),
                        userId.toString()
                )
        );

        // Verify no deletion occurs.
        verify(repository).findByIdAndUserId(applicationId, userId);

        verify(repository, never()).delete(any(JobApplications.class));

        // Cache must not be invalidated.
        verifyNoInteractions(cacheService);
    }

    @Test
    void shouldInvalidateCacheOnlyAfterTransactionCommitWhenDeleting() {

        // Arrange
        UUID applicationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        JobApplications existingApplication = JobApplications.builder()
                .id(applicationId)
                .userId(userId)
                .companyName("Microsoft")
                .appliedDateTime(LocalDateTime.now())
                .build();

        when(repository.findByIdAndUserId(applicationId, userId))
                .thenReturn(Optional.of(existingApplication));

        TransactionSynchronizationManager.initSynchronization();

        try {

            // Act
            applicationService.deleteApplication(
                    applicationId.toString(),
                    userId.toString()
            );

            // Cache must not be invalidated before commit.
            verify(cacheService, never())
                    .invalidateUserCache(anyString());

            // Simulate transaction commit.
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(TransactionSynchronization::afterCommit);

            // Assert
            verify(cacheService).invalidateUserCache(
                    "user:apps:version:" + userId
            );

        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void shouldThrowExceptionWhenApplicationIdIsInvalid() {

        // Arrange
        String invalidApplicationId = "invalid-id";
        String userId = UUID.randomUUID().toString();

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> applicationService.deleteApplication(
                        invalidApplicationId,
                        userId
                )
        );

        verifyNoInteractions(repository);
        verifyNoInteractions(cacheService);
    }

    @Test
    void shouldThrowExceptionWhenCompanyNameIsBlank() {

        // Arrange
        String userId = UUID.randomUUID().toString();

        // Act & Assert
        assertThrows(
                ApplicationNotFoundException.class,
                () -> applicationService.searchByCompany(
                        userId,
                        "   ",
                        0,
                        10
                )
        );

        verifyNoInteractions(repository);
        verifyNoInteractions(cacheService);
    }

    @Test
    void shouldThrowExceptionWhenCompanyNameIsNull() {

        // Arrange
        String userId = UUID.randomUUID().toString();

        // Act & Assert
        assertThrows(
                ApplicationNotFoundException.class,
                () -> applicationService.searchByCompany(
                        userId,
                        null,
                        0,
                        10
                )
        );

        verifyNoInteractions(repository);
        verifyNoInteractions(cacheService);
    }

    @Test
    void shouldReturnCachedApplicationsWhenCompanySearchCacheHit() {

        // Arrange
        UUID userId = UUID.randomUUID();
        String userIdString = userId.toString();

        String versionKey = "user:apps:version:" + userIdString;
        String cacheKey =
                "user:apps:searchv2:" + userIdString + ":google:0:10";

        @SuppressWarnings("unchecked")
        PagedResponse<ApplicationResponse> cachedResponse =
                mock(PagedResponse.class);

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(2L);

        when(cacheService.getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(cachedResponse);

        // Act
        PagedResponse<ApplicationResponse> result =
                applicationService.searchByCompany(
                        userIdString,
                        " Google ",
                        0,
                        10
                );

        // Assert
        assertNotNull(result);
        assertSame(cachedResponse, result);

        verify(cacheService).getCacheVersion(versionKey);
        verify(cacheService).getCache(eq(cacheKey), any(TypeReference.class));

        // MySQL should not be queried.
        verifyNoInteractions(repository);

        // No unnecessary cache write.
        verify(cacheService, never()).addCache(
                anyString(),
                any(),
                any(Duration.class)
        );
    }

    @Test
    void shouldFetchCompanySearchResultsFromDatabaseWhenCacheMiss() {

        // Arrange
        UUID userId = UUID.randomUUID();
        String userIdString = userId.toString();

        int page = 1;
        int size = 20;

        String versionKey = "user:apps:version:" + userIdString;
        String cacheKey =
                "user:apps:searchv3:" + userIdString + ":google:1:20";

        JobApplications app1 = JobApplications.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .companyName("Google")
                .jobBoard("LinkedIn")
                .jobRole("Java Developer")
                .appliedResumeName("Java_Resume.pdf")
                .note("Applied through LinkedIn")
                .appliedDateTime(LocalDateTime.of(2026, 12, 1, 10, 0))
                .build();

        JobApplications app2 = JobApplications.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .companyName("Google India")
                .jobBoard("Naukri")
                .jobRole("Backend Developer")
                .appliedResumeName("Backend_Resume.pdf")
                .note("Application submitted")
                .appliedDateTime(LocalDateTime.of(2026, 12, 1, 11, 0))
                .build();

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "appliedDateTime")
                        .and(Sort.by(Sort.Direction.DESC, "id"))
        );

        Page<JobApplications> databasePage = new PageImpl<>(
                List.of(app1, app2),
                pageable,
                42
        );

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(3L);

        when(cacheService.getCache(
                eq(cacheKey),
                any(TypeReference.class)
        )).thenReturn(null);

        when(repository.findByUserIdAndCompanyNameStartingWith(
                eq(userId),
                eq("Google"),
                any(Pageable.class)
        )).thenReturn(databasePage);

        // Act
        PagedResponse<ApplicationResponse> result =
                applicationService.searchByCompany(
                        userIdString,
                        " Google ",
                        page,
                        size
                );

        // Assert
        assertNotNull(result);

        assertEquals(2, result.content().size());

        assertEquals("Google", result.content().get(0).companyName());
        assertEquals("Google India", result.content().get(1).companyName());

        assertEquals(
                app1.getId().toString(),
                result.content().get(0).id()
        );

        assertEquals(
                app2.getId().toString(),
                result.content().get(1).id()
        );

        assertEquals(1, result.page());
        assertEquals(20, result.size());
        assertEquals(42, result.totalElements());
        assertEquals(3, result.totalPages());

        // Verify repository interaction.
        verify(repository).findByUserIdAndCompanyNameStartingWith(
                eq(userId),
                eq("Google"),
                any(Pageable.class)
        );

        // Verify cache lookup.
        verify(cacheService).getCacheVersion(versionKey);
        verify(cacheService).getCache(eq(cacheKey), any(TypeReference.class));

        // Verify cache storage.
        verify(cacheService).addCache(
                eq(cacheKey),
                same(result),
                any(Duration.class)
        );
    }

    @Test
    void shouldNormalizeInvalidPaginationParametersForSearchByCompany() {

        // Arrange
        UUID userId = UUID.randomUUID();
        String userIdString = userId.toString();

        String versionKey = "user:apps:version:" + userIdString;

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(0L);

        when(cacheService.getCache(
                anyString(),
                any(TypeReference.class)
        )).thenReturn(null);

        Page<JobApplications> emptyPage = new PageImpl<>(
                List.of(),
                PageRequest.of(0, 100),
                0
        );

        when(repository.findByUserIdAndCompanyNameStartingWith(
                eq(userId),
                eq("Google"),
                any(Pageable.class)
        )).thenReturn(emptyPage);

        // Act
        applicationService.searchByCompany(
                userIdString,
                "Google",
                -5,
                500
        );

        // Assert
        verify(repository).findByUserIdAndCompanyNameStartingWith(
                eq(userId),
                eq("Google"),
                argThat(pageable ->
                        pageable.getPageNumber() == 0
                                && pageable.getPageSize() == 100
                )
        );
    }

    @Test
    void shouldReturnEmptyResultsWhenNoCompanyMatches() {

        // Arrange
        UUID userId = UUID.randomUUID();
        String userIdString = userId.toString();

        String versionKey = "user:apps:version:" + userIdString;

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(1L);

        when(cacheService.getCache(
                anyString(),
                any(TypeReference.class)
        )).thenReturn(null);

        Page<JobApplications> emptyPage = new PageImpl<>(
                List.of(),
                PageRequest.of(0, 10),
                0
        );

        when(repository.findByUserIdAndCompanyNameStartingWith(
                eq(userId),
                eq("Amazon"),
                any(Pageable.class)
        )).thenReturn(emptyPage);

        // Act
        PagedResponse<ApplicationResponse> result =
                applicationService.searchByCompany(
                        userIdString,
                        "Amazon",
                        0,
                        10
                );

        // Assert
        assertNotNull(result);
        assertTrue(result.content().isEmpty());

        assertEquals(0, result.totalElements());
        assertEquals(0, result.totalPages());

        verify(repository).findByUserIdAndCompanyNameStartingWith(
                eq(userId),
                eq("Amazon"),
                any(Pageable.class)
        );

        verify(cacheService).addCache(
                anyString(),
                same(result),
                any(Duration.class)
        );
    }

}
