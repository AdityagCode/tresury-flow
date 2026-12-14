package com.treasuryflow.controller;

import com.treasuryflow.dto.response.AccountResponse;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.service.AccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Company accounts for every logged-in user; balances only for Admin and Finance Manager. */
@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @GetMapping
    public List<AccountResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return accountService.listActiveAccounts(user);
    }
}
