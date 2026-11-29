package com.applyproof.analyticservice.controller;

import com.applyproof.analyticservice.service.DailyApplicationStatsService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class ApplicationStatsControllerAuthorizationTest {

    @Test
    void rejectsStatsReadsForAnotherUser() {
        DailyApplicationStatsService service = mock(DailyApplicationStatsService.class);
        ApplicationStatsController controller = new ApplicationStatsController(service);
        UUID authenticatedUserId = UUID.fromString("f31f4847-e6e3-48be-8d0d-b18a07993243");
        UUID requestedUserId = UUID.fromString("aa1f4847-e6e3-48be-8d0d-b18a07993243");

        var response = controller.getAllStats(requestedUserId, authenticatedUserId);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verifyNoInteractions(service);
    }
}
