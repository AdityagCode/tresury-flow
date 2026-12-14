package com.treasuryflow.repository;

import com.treasuryflow.entity.Vendor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VendorRepository extends JpaRepository<Vendor, Long> {

    List<Vendor> findAllByOrderByNameAsc();

    boolean existsByAccountNumberAndIfscCode(String accountNumber, String ifscCode);
}
