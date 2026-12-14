package com.treasuryflow.repository;

import com.treasuryflow.entity.BankAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BankAccountRepository extends JpaRepository<BankAccount, Long> {

    List<BankAccount> findByActiveTrueOrderByAccountNameAsc();

    boolean existsByAccountNumber(String accountNumber);
}
