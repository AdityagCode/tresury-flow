package com.treasuryflow.service.impl;

import com.treasuryflow.dto.response.AccountResponse;
import com.treasuryflow.enums.Role;
import com.treasuryflow.mapper.AccountMapper;
import com.treasuryflow.repository.BankAccountRepository;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.service.AccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {

    private static final Set<Role> ROLES_SEEING_BALANCES = EnumSet.of(Role.ADMIN, Role.FINANCE_MANAGER);

    private final BankAccountRepository bankAccountRepository;
    private final AccountMapper accountMapper;

    @Override
    @Transactional(readOnly = true)
    public List<AccountResponse> listActiveAccounts(AuthenticatedUser viewer) {
        boolean includeBalances = ROLES_SEEING_BALANCES.contains(viewer.role());
        return bankAccountRepository.findByActiveTrueOrderByAccountNameAsc().stream()
                .map(account -> accountMapper.toResponse(account, includeBalances))
                .toList();
    }
}
