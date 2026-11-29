
package com.applyproof.applicationservice.controller;

import com.applyproof.applicationservice.dto.response.ApiResponse;
import com.applyproof.applicationservice.dto.response.ApplicationResponse;
import com.applyproof.applicationservice.dto.response.PagedResponse;
import com.applyproof.applicationservice.service.ApplicationFilterService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@Validated
@RequestMapping("/api/v1/applications/filter")
public class ApplicationFilterController {

    private final ApplicationFilterService applicationFilterService;

    public ApplicationFilterController(
            ApplicationFilterService applicationFilterService
    ) {
        this.applicationFilterService = applicationFilterService;
    }

    @GetMapping("/latest/{userId}")
    public ResponseEntity<ApiResponse<PagedResponse<ApplicationResponse>>> latest(
            @PathVariable String userId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        if (!isAuthenticatedUser(userId, authenticatedUserId)) return forbidden();
        return ResponseEntity.ok(
                ApiResponse.success(
                        "Latest applications",
                        applicationFilterService.latestApplications(authenticatedUserId.toString(), page, size)
                )
        );
    }

    @GetMapping("/last-week/{userId}")
    public ResponseEntity<ApiResponse<PagedResponse<ApplicationResponse>>> lastWeek(
            @PathVariable String userId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        if (!isAuthenticatedUser(userId, authenticatedUserId)) return forbidden();
        return ResponseEntity.ok(
                ApiResponse.success(
                        "Last week applications",
                        applicationFilterService.lastWeekApplications(authenticatedUserId.toString(), page, size)
                )
        );
    }

    @GetMapping("/last-month/{userId}")
    public ResponseEntity<ApiResponse<PagedResponse<ApplicationResponse>>> lastMonth(
            @PathVariable String userId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        if (!isAuthenticatedUser(userId, authenticatedUserId)) return forbidden();
        return ResponseEntity.ok(
                ApiResponse.success(
                        "Last month applications",
                        applicationFilterService.lastMonthApplications(authenticatedUserId.toString(), page, size)
                )
        );
    }

    @GetMapping("/last-six-month/{userId}")
    public ResponseEntity<ApiResponse<PagedResponse<ApplicationResponse>>> lastSixMonth(
            @PathVariable String userId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        if (!isAuthenticatedUser(userId, authenticatedUserId)) return forbidden();
        return ResponseEntity.ok(
                ApiResponse.success(
                        "Last six months applications",
                        applicationFilterService.lastSixMonthApplications(authenticatedUserId.toString(), page, size)
                )
        );
    }

    @GetMapping("/last-year/{userId}")
    public ResponseEntity<ApiResponse<PagedResponse<ApplicationResponse>>> lastYear(
            @PathVariable String userId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {
        if (!isAuthenticatedUser(userId, authenticatedUserId)) return forbidden();
        return ResponseEntity.ok(
                ApiResponse.success(
                        "Last year applications",
                        applicationFilterService.lastYearApplications(authenticatedUserId.toString(), page, size)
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
