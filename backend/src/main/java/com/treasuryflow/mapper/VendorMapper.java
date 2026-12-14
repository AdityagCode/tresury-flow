package com.treasuryflow.mapper;

import com.treasuryflow.dto.response.VendorResponse;
import com.treasuryflow.entity.Vendor;
import org.springframework.stereotype.Component;

@Component
public class VendorMapper {

    public VendorResponse toResponse(Vendor vendor) {
        return new VendorResponse(vendor.getId(), vendor.getName(), vendor.isBlocklisted());
    }
}
