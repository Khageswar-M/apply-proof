package com.applyproof.applicationservice.controller;

import com.applyproof.applicationservice.dto.request.ApplicationCreateRequest;
import com.applyproof.applicationservice.service.ApplicationService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class ApplicationControllerAuthorizationTest {

    private static final UUID AUTHENTICATED_USER_ID =
            UUID.fromString("f31f4847-e6e3-48be-8d0d-b18a07993243");
    private static final UUID OTHER_USER_ID =
            UUID.fromString("aa1f4847-e6e3-48be-8d0d-b18a07993243");

    @Test
    void rejectsReadsForAnotherUser() {
        ApplicationService service = mock(ApplicationService.class);
        ApplicationController controller = new ApplicationController(service);

        var response = controller.getApplicationByUserId(
                OTHER_USER_ID.toString(),
                AUTHENTICATED_USER_ID,
                0,
                10);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verifyNoInteractions(service);
    }

    @Test
    void rejectsCreatingApplicationsForAnotherUser() {
        ApplicationService service = mock(ApplicationService.class);
        ApplicationController controller = new ApplicationController(service);
        ApplicationCreateRequest request = new ApplicationCreateRequest(
                OTHER_USER_ID.toString(),
                "Example Co",
                null,
                null,
                null,
                null,
                null,
                null);

        var response = controller.createApplication(AUTHENTICATED_USER_ID, request);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verifyNoInteractions(service);
    }
}
