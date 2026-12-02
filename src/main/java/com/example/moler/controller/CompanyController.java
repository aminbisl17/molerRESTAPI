package com.example.moler.controller;

import com.example.moler.dto.CompanyDTO.ChangeCompanyPasswordRequest;
import com.example.moler.dto.CompanyDTO.CompanyResponse;
import com.example.moler.dto.CompanyDTO.UpdateCompanyRequest;
import com.example.moler.service.CompanyService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * The logged-in company account. Company token only (hasRole("COMPANY") in
 * SecurityConfig); JwtAuthFilter puts the companyauth id in the auth details
 * after checking the token's tenant.
 */
@RestController
@RequestMapping("/company")
public class CompanyController {

    private final CompanyService companyService;

    public CompanyController(CompanyService companyService) {
        this.companyService = companyService;
    }

    @GetMapping("/me")
    public ResponseEntity<CompanyResponse> getCompany(Authentication authentication) {
        return ResponseEntity.ok(
                companyService.getCompany(companyId(authentication))
        );
    }

    @PatchMapping("/me")
    public ResponseEntity<CompanyResponse> updateCompany(
            Authentication authentication,
            @RequestBody UpdateCompanyRequest request
    ) {
        return ResponseEntity.ok(
                companyService.updateCompany(companyId(authentication), request)
        );
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(
            Authentication authentication,
            @RequestBody ChangeCompanyPasswordRequest request
    ) {
        companyService.changePassword(companyId(authentication), request);
        return ResponseEntity.noContent().build();
    }

    private Long companyId(Authentication authentication) {
        if (authentication == null
                || !(authentication.getDetails() instanceof Long id)) {
            throw new AccessDeniedException("Vetem llogaria e kompanise ka qasje.");
        }
        return id;
    }
}
