package com.treasuryflow.service;

import com.treasuryflow.dto.response.AccountResponse;
import com.treasuryflow.security.AuthenticatedUser;

import java.util.List;

public interface AccountService {

    /** Active accounts. Balances are included only for Admin and Finance Manager. */
    List<AccountResponse> listActiveAccounts(AuthenticatedUser viewer);
}
