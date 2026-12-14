package com.treasuryflow.service;

import com.treasuryflow.dto.response.VendorResponse;

import java.util.List;

public interface VendorService {

    List<VendorResponse> listVendors();
}
