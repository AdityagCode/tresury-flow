package com.treasuryflow.service.impl;

import com.treasuryflow.dto.response.VendorResponse;
import com.treasuryflow.mapper.VendorMapper;
import com.treasuryflow.repository.VendorRepository;
import com.treasuryflow.service.VendorService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class VendorServiceImpl implements VendorService {

    private final VendorRepository vendorRepository;
    private final VendorMapper vendorMapper;

    @Override
    @Transactional(readOnly = true)
    public List<VendorResponse> listVendors() {
        return vendorRepository.findAllByOrderByNameAsc().stream()
                .map(vendorMapper::toResponse)
                .toList();
    }
}
