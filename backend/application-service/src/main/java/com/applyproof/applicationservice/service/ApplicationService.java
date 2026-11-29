package com.applyproof.applicationservice.service;

import com.applyproof.applicationservice.dto.request.ApplicationCreateRequest;
import com.applyproof.applicationservice.dto.request.ApplicationUpdateRequest;
import com.applyproof.applicationservice.dto.response.ApplicationResponse;
import com.applyproof.applicationservice.dto.response.PagedResponse;

import java.util.List;

public interface ApplicationService {
    List<ApplicationResponse> getAllApplications(String userId);

    PagedResponse<ApplicationResponse> getAllApplicationsByUserId(String userId, int page, int size);

    ApplicationResponse updateApplication(String applicationId, String userId, ApplicationUpdateRequest request);

    ApplicationResponse createApplication(String userId, ApplicationCreateRequest request);

    void deleteApplication(String applicationId, String userId);

    PagedResponse<ApplicationResponse> searchByCompany(String userId, String companyName, int page, int size);


}
