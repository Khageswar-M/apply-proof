
package com.applyproof.unit.applicationService;

import com.applyproof.applicationservice.cache.CacheService;
import com.applyproof.applicationservice.dto.response.ApplicationResponse;
import com.applyproof.applicationservice.dto.response.PagedResponse;
import com.applyproof.applicationservice.model.JobApplications;
import com.applyproof.applicationservice.repository.ApplicationRepository;
import com.applyproof.applicationservice.service.ApplicationFilterServiceImpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import tools.jackson.core.type.TypeReference;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApplicationFilterServiceTest {

    @Mock
    private ApplicationRepository repository;

    @Mock
    private CacheService cacheService;

    @InjectMocks
    private ApplicationFilterServiceImpl filterService;

    private UUID userId;
    private String userIdString;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        userIdString = userId.toString();
    }

    // --------------------------------------------------
    // 1. LATEST APPLICATIONS
    // --------------------------------------------------

    @Test
    void shouldReturnLatestApplicationsWhenCacheMiss() {

        // Arrange
        LocalDateTime startOfDay =
                LocalDateTime.now().toLocalDate().atStartOfDay();

        String versionKey = "user:apps:version:" + userIdString;

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(1L);

        when(cacheService.getCache(
                anyString(),
                any(TypeReference.class)
        )).thenReturn(null);

        JobApplications application = createApplication("Google");

        Page<JobApplications> applicationPage =
                new PageImpl<>(
                        List.of(application),
                        PageRequest.of(0, 10),
                        1
                );

        when(repository.findByUserIdSince(
                eq(userId),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(applicationPage);

        // Act
        PagedResponse<ApplicationResponse> result =
                filterService.latestApplications(userIdString, 0, 10);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.content().size());
        assertEquals(
                "Google",
                result.content().get(0).companyName()
        );

        verify(repository).findByUserIdSince(
                eq(userId),
                eq(startOfDay),
                any(Pageable.class)
        );

        verify(cacheService).addCache(
                contains("latest"),
                same(result),
                eq(Duration.ofMinutes(10))
        );
    }

    // --------------------------------------------------
    // 2. LAST WEEK APPLICATIONS
    // --------------------------------------------------

    @Test
    void shouldReturnLastWeekApplicationsWhenCacheMiss() {

        // Arrange
        LocalDateTime expectedFrom =
                LocalDateTime.now().minusWeeks(1);

        mockCacheMiss();

        when(repository.findByUserIdSince(
                eq(userId),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(createApplicationPage("Microsoft"));

        // Act
        PagedResponse<ApplicationResponse> result =
                filterService.lastWeekApplications(userIdString, 0, 10);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.content().size());

        verify(repository).findByUserIdSince(
                eq(userId),
                argThat(from ->
                        !from.isBefore(expectedFrom.minusSeconds(2))
                                && !from.isAfter(expectedFrom.plusSeconds(2))
                ),
                any(Pageable.class)
        );

        verify(cacheService).addCache(
                contains("last-week"),
                same(result),
                any(Duration.class)
        );
    }

    // --------------------------------------------------
    // 3. LAST MONTH APPLICATIONS
    // --------------------------------------------------

    @Test
    void shouldReturnLastMonthApplicationsWhenCacheMiss() {

        // Arrange
        LocalDateTime expectedFrom =
                LocalDateTime.now().minusMonths(1);

        mockCacheMiss();

        when(repository.findByUserIdSince(
                eq(userId),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(createApplicationPage("Amazon"));

        // Act
        PagedResponse<ApplicationResponse> result =
                filterService.lastMonthApplications(userIdString, 0, 10);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.content().size());

        verify(repository).findByUserIdSince(
                eq(userId),
                argThat(from ->
                        !from.isBefore(expectedFrom.minusSeconds(2))
                                && !from.isAfter(expectedFrom.plusSeconds(2))
                ),
                any(Pageable.class)
        );

        verify(cacheService).addCache(
                contains("last-month"),
                same(result),
                any(Duration.class)
        );
    }

    // --------------------------------------------------
    // 4. LAST SIX MONTH APPLICATIONS
    // --------------------------------------------------

    @Test
    void shouldReturnLastSixMonthApplicationsWhenCacheMiss() {

        // Arrange
        LocalDateTime expectedFrom =
                LocalDateTime.now().minusMonths(6);

        mockCacheMiss();

        when(repository.findByUserIdSince(
                eq(userId),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(createApplicationPage("Infosys"));

        // Act
        PagedResponse<ApplicationResponse> result =
                filterService.lastSixMonthApplications(
                        userIdString, 0, 10
                );

        // Assert
        assertNotNull(result);
        assertEquals(1, result.content().size());

        verify(repository).findByUserIdSince(
                eq(userId),
                argThat(from ->
                        !from.isBefore(expectedFrom.minusSeconds(2))
                                && !from.isAfter(expectedFrom.plusSeconds(2))
                ),
                any(Pageable.class)
        );

        verify(cacheService).addCache(
                contains("last-six-months"),
                same(result),
                any(Duration.class)
        );
    }

    // --------------------------------------------------
    // 5. LAST YEAR APPLICATIONS
    // --------------------------------------------------

    @Test
    void shouldReturnLastYearApplicationsWhenCacheMiss() {

        // Arrange
        LocalDateTime expectedFrom =
                LocalDateTime.now().minusYears(1);

        mockCacheMiss();

        when(repository.findByUserIdSince(
                eq(userId),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(createApplicationPage("TCS"));

        // Act
        PagedResponse<ApplicationResponse> result =
                filterService.lastYearApplications(userIdString, 0, 10);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.content().size());

        verify(repository).findByUserIdSince(
                eq(userId),
                argThat(from ->
                        !from.isBefore(expectedFrom.minusSeconds(2))
                                && !from.isAfter(expectedFrom.plusSeconds(2))
                ),
                any(Pageable.class)
        );

        verify(cacheService).addCache(
                contains("last-year"),
                same(result),
                any(Duration.class)
        );
    }

    // --------------------------------------------------
    // 6. REDIS CACHE HIT
    // --------------------------------------------------

    @Test
    void shouldReturnCachedApplicationsWhenCacheHit() {

        // Arrange
        String versionKey = "user:apps:version:" + userIdString;

        @SuppressWarnings("unchecked")
        PagedResponse<ApplicationResponse> cachedResponse =
                mock(PagedResponse.class);

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(2L);

        when(cacheService.getCache(
                anyString(),
                any(TypeReference.class)
        )).thenReturn(cachedResponse);

        // Act
        PagedResponse<ApplicationResponse> result =
                filterService.latestApplications(userIdString, 0, 10);

        // Assert
        assertSame(cachedResponse, result);

        verifyNoInteractions(repository);

        verify(cacheService, never()).addCache(
                anyString(),
                any(),
                any(Duration.class)
        );
    }

    // --------------------------------------------------
    // 7. EMPTY DATABASE RESULTS
    // --------------------------------------------------

    @Test
    void shouldReturnEmptyApplicationsWhenNoRecordsExist() {

        // Arrange
        mockCacheMiss();

        Page<JobApplications> emptyPage =
                new PageImpl<>(
                        List.of(),
                        PageRequest.of(0, 10),
                        0
                );

        when(repository.findByUserIdSince(
                eq(userId),
                any(LocalDateTime.class),
                any(Pageable.class)
        )).thenReturn(emptyPage);

        // Act
        PagedResponse<ApplicationResponse> result =
                filterService.lastMonthApplications(
                        userIdString, 0, 10
                );

        // Assert
        assertNotNull(result);
        assertTrue(result.content().isEmpty());
        assertEquals(0, result.totalElements());
        assertEquals(0, result.totalPages());

        verify(cacheService).addCache(
                contains("last-month"),
                same(result),
                any(Duration.class)
        );
    }

    // --------------------------------------------------
    // 8. INVALID USER UUID
    // --------------------------------------------------

    @Test
    void shouldThrowExceptionWhenUserIdIsInvalid() {

        // Arrange
        String invalidUserId = "invalid-uuid";

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> filterService.latestApplications(
                        invalidUserId, 0, 10
                )
        );

        verifyNoInteractions(repository);
        verifyNoInteractions(cacheService);
    }

    // --------------------------------------------------
    // HELPER METHODS
    // --------------------------------------------------

    private void mockCacheMiss() {

        String versionKey = "user:apps:version:" + userIdString;

        when(cacheService.getCacheVersion(versionKey))
                .thenReturn(1L);

        when(cacheService.getCache(
                anyString(),
                any(TypeReference.class)
        )).thenReturn(null);
    }

    private JobApplications createApplication(String companyName) {

        return JobApplications.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .companyName(companyName)
                .jobBoard("LinkedIn")
                .jobRole("Java Developer")
                .appliedResumeName("Java_Resume.pdf")
                .note("Applied through LinkedIn")
                .appliedDateTime(LocalDateTime.now())
                .build();
    }

    private Page<JobApplications> createApplicationPage(
            String companyName
    ) {

        JobApplications application =
                createApplication(companyName);

        return new PageImpl<>(
                List.of(application),
                PageRequest.of(0, 10),
                1
        );
    }
}
