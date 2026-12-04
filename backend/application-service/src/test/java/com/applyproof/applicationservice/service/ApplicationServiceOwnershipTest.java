package com.applyproof.applicationservice.service;

import com.applyproof.applicationservice.dto.request.ApplicationUpdateRequest;
import com.applyproof.applicationservice.exception.ApplicationNotFoundException;
import com.applyproof.applicationservice.grpc.AnalyticsServiceGrpcClient;
import com.applyproof.applicationservice.kafka.ApplicationEventProducer;
import com.applyproof.applicationservice.model.JobApplications;
import com.applyproof.applicationservice.repository.ApplicationRepository;
import com.applyproof.applicationservice.cache.CacheService;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ApplicationServiceOwnershipTest {

    @Test
    void updateAndDeleteOnlyFindApplicationsOwnedByTheAuthenticatedUser() {

        ApplicationRepository repository = mock(ApplicationRepository.class);
        AnalyticsServiceGrpcClient analyticsClient = mock(AnalyticsServiceGrpcClient.class);
        ApplicationEventProducer eventProducer = mock(ApplicationEventProducer.class);
        CacheService cacheService = mock(CacheService.class);

        ApplicationServiceImpl service = new ApplicationServiceImpl(
                repository,
                analyticsClient,
                eventProducer,
                cacheService
        );

        UUID applicationId = UUID.fromString(
                "11111111-2222-4333-8444-555555555555"
        );

        UUID authenticatedUserId = UUID.fromString(
                "f31f4847-e6e3-48be-8d0d-b18a07993243"
        );

        ApplicationUpdateRequest update = new ApplicationUpdateRequest(
                "Example Co",
                null,
                null,
                null,
                null,
                null
        );

        when(repository.findByIdAndUserId(applicationId, authenticatedUserId))
                .thenReturn(Optional.empty());

        assertThrows(
                ApplicationNotFoundException.class,
                () -> service.updateApplication(
                        applicationId.toString(),
                        authenticatedUserId.toString(),
                        update
                )
        );

        assertThrows(
                ApplicationNotFoundException.class,
                () -> service.deleteApplication(
                        applicationId.toString(),
                        authenticatedUserId.toString()
                )
        );

        verify(repository, times(2))
                .findByIdAndUserId(applicationId, authenticatedUserId);

        verify(repository, never())
                .delete(any(JobApplications.class));
    }
}