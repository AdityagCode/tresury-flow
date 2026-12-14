package com.treasuryflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "vendors")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Vendor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter
    @Column(nullable = false, length = 150)
    private String name;

    @Setter
    @Column(name = "account_number", nullable = false, length = 30)
    private String accountNumber;

    @Setter
    @Column(name = "ifsc_code", nullable = false, columnDefinition = "char(11)")
    private String ifscCode;

    @Setter
    @Column(nullable = false)
    private boolean blocklisted;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public static Vendor create(String name, String accountNumber, String ifscCode) {
        Vendor vendor = new Vendor();
        vendor.name = name;
        vendor.accountNumber = accountNumber;
        vendor.ifscCode = ifscCode;
        return vendor;
    }
}
