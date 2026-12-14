package com.treasuryflow.controller;

import com.treasuryflow.dto.response.VendorResponse;
import com.treasuryflow.service.VendorService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Read-only vendor list for every logged-in user (the payment form's dropdown). */
@RestController
@RequestMapping("/api/vendors")
@RequiredArgsConstructor
public class VendorController {

    private final VendorService vendorService;

    @GetMapping
    public List<VendorResponse> list() {
        return vendorService.listVendors();
    }
}
