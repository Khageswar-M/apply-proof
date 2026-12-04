package com.applyproof.applicationservice.controller;

import com.applyproof.applicationservice.dto.request.ApplicationCreateRequest;
import com.applyproof.applicationservice.dto.request.ApplicationUpdateRequest;
import com.applyproof.applicationservice.dto.request.SearchCompanyByNameRequest;
import com.applyproof.applicationservice.dto.response.ApiResponse;
import com.applyproof.applicationservice.dto.response.ApplicationResponse;
import com.applyproof.applicationservice.dto.response.PagedResponse;
import com.applyproof.applicationservice.service.ApplicationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/applications")
public class ApplicationController {

    private final ApplicationService service;

    public ApplicationController(
            ApplicationService service
    ){
        this.service = service;
    }


    @GetMapping
    public ResponseEntity<ApiResponse<List<ApplicationResponse>>> getAllApplications(
            @RequestHeader("X-User-Id") UUID authenticatedUserId) {
        List<ApplicationResponse> applications = service.getAllApplications(authenticatedUserId.toString());

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Applications retrieved successfully",
                        applications
                )
        );
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<PagedResponse<ApplicationResponse>>> getApplicationByUserId(
            @PathVariable String userId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ){
        if (!isAuthenticatedUser(userId, authenticatedUserId)) {
            return forbidden();
        }

        PagedResponse<ApplicationResponse> applications  =
                service.getAllApplicationsByUserId(authenticatedUserId.toString(), page, size);

        return ResponseEntity.ok(
                ApiResponse.success(
                        applications.content().isEmpty()
                        ? "No application found for this user id"
                                : "Applications retrieved successfully by user id",
                        applications
                )
        );
    }

    @PutMapping("/{applicationId}")
    public ResponseEntity<ApiResponse<ApplicationResponse>> updateApplication(
            @PathVariable String applicationId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @Valid @RequestBody ApplicationUpdateRequest request
            ){
        ApplicationResponse response = service.updateApplication(
                applicationId,
                authenticatedUserId.toString(),
                request);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Application updated successfully",
                        response
                )
        );
    }

    @PostMapping()
    public ResponseEntity<ApiResponse<ApplicationResponse>> createApplication(
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @Valid @RequestBody ApplicationCreateRequest request
            ){
        if (!isAuthenticatedUser(request.userId(), authenticatedUserId)) {
            return forbidden();
        }

        ApplicationResponse response = service.createApplication(authenticatedUserId.toString(), request);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Application created successfully",
                        response
                )
        );
    }

    @DeleteMapping("/{applicationId}")
    public ResponseEntity<ApiResponse<Void>> deleteApplication(
            @PathVariable String applicationId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId
    ){
        service.deleteApplication(applicationId, authenticatedUserId.toString());

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Application deleted successfully",
                        null
                )
        );
    }

    @PostMapping("/search")
    public ResponseEntity<ApiResponse<PagedResponse<ApplicationResponse>>>
    searchByCompanyName(
            @RequestBody SearchCompanyByNameRequest request,
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        if (!isAuthenticatedUser(request.userId(), authenticatedUserId)) {
            return forbidden();
        }

        PagedResponse<ApplicationResponse> companies =
                service.searchByCompany(
                        authenticatedUserId.toString(),
                        request.companyName(),
                        page,
                        size
                );

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Applications retrieved successfully by userId and company name",
                        companies
                )
        );
    }

    private boolean isAuthenticatedUser(String requestedUserId, UUID authenticatedUserId) {
        if (requestedUserId == null) {
            return false;
        }
        try {
            return UUID.fromString(requestedUserId).equals(authenticatedUserId);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private <T> ResponseEntity<ApiResponse<T>> forbidden() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.failure("You are not authorized to access this user's data", null));
    }
}
