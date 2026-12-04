package com.applyproof.analyticservice.controller;

import com.applyproof.analyticservice.dto.response.ApiResponse;
import com.applyproof.analyticservice.dto.response.StatsResponse;
import com.applyproof.analyticservice.service.DailyApplicationStatsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/analytics")
public class ApplicationStatsController {

    private final DailyApplicationStatsService statsService;

    public ApplicationStatsController(
            DailyApplicationStatsService statsService
    ){
        this.statsService = statsService;
    }

    @GetMapping()
    public ResponseEntity<ApiResponse<List<StatsResponse>>> getAllStats(
            @RequestHeader("X-User-Id") UUID authenticatedUserId) {
        List<StatsResponse> allStats = statsService.getAllStatsFrom(authenticatedUserId);
        return ResponseEntity.ok(
                ApiResponse.success(
                        "Fetched stats successfully for user",
                        allStats
                )
        );
    }

    @PostMapping("/{userId}")
    public ResponseEntity<ApiResponse<Integer>> recordApplication(
            @PathVariable UUID userId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
            ){
        if (!userId.equals(authenticatedUserId)) return forbidden();
        LocalDate applyDate = (date != null) ? date : LocalDate.now();

        statsService.recordApplication(userId, applyDate);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Application recorded successfully",
                        statsService.getCountForDate(userId, applyDate)
                )
        );
    }


    // GET /analytics -> full daily history for the user
    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<List<StatsResponse>>> getAllStats(
            @PathVariable UUID userId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId
    ){
        if (!userId.equals(authenticatedUserId)) return forbidden();
        List<StatsResponse> userStats = statsService.getAllStatsFrom(authenticatedUserId);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Fetched all stats successfully for user",
                        userStats
                )
        );
    }

    // GET /analytics/userId/range?from=2026-10-01&to=2026-10-31
    @GetMapping("/{userId}/range")
    public ResponseEntity<ApiResponse<List<StatsResponse>>> getStatsBetween(
            @PathVariable UUID userId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ){
        if (!userId.equals(authenticatedUserId)) return forbidden();
        if(from.isAfter(to)){
            return ResponseEntity.badRequest().body(ApiResponse.failure(
                    "'from' date must not be after 'to' date",
                    null
            ));
        }

        List<StatsResponse> stats = statsService.getStatsForUserBetween(authenticatedUserId, from, to)
                .stream()
                .map(stat -> StatsResponse.builder()
                        .date(stat.date())
                        .count(stat.count())
                        .build())
                .toList();

        return ResponseEntity.ok(
                ApiResponse.success("Fetched stats for range successfully", stats)
        );
    }

    // GET /analytics/date/2026-10-31 -> count for one day
    @GetMapping("/date/{userId}")
    public ResponseEntity<ApiResponse<Integer>> getCountForDate(
            @PathVariable UUID userId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ){
        if (!userId.equals(authenticatedUserId)) return forbidden();
        LocalDate applyDate = date != null ? date : LocalDate.now();
        int count = statsService.getCountForDate(authenticatedUserId, applyDate);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Fetched count for date successfully",
                        count
                )
        );
    }


    // GET /analytics/total/user-id
    @GetMapping("/total/{userId}")
    public ResponseEntity<ApiResponse<Integer>> getTotalCount(
            @PathVariable UUID userId,
            @RequestHeader("X-User-Id") UUID authenticatedUserId
    ){
        if (!userId.equals(authenticatedUserId)) return forbidden();
        int count = statsService.getTotalApplications(authenticatedUserId);

        return ResponseEntity.ok(
                ApiResponse.success(
                        "Fetched total applications successfully",
                        count
                )
        );
    }

    private <T> ResponseEntity<ApiResponse<T>> forbidden() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.failure("You are not authorized to access this user's data", null));
    }
}
