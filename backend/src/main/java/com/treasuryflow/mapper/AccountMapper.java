package com.treasuryflow.mapper;

import com.treasuryflow.dto.response.AccountResponse;
import com.treasuryflow.entity.BankAccount;
import org.springframework.stereotype.Component;

@Component
public class AccountMapper {

    private static final int VISIBLE_DIGITS = 4;
    private static final String MASK = "XXXX";

    public AccountResponse toResponse(BankAccount account, boolean includeBalances) {
        return new AccountResponse(
                account.getId(),
                account.getAccountName(),
                account.getBankName(),
                mask(account.getAccountNumber()),
                account.getCurrency(),
                includeBalances ? account.getBalance() : null,
                includeBalances ? account.getReservedAmount() : null,
                includeBalances ? account.getAvailableBalance() : null,
                includeBalances ? account.getDailyLimit() : null);
    }

    /** Shows only the last four digits, e.g. XXXX5678. */
    private static String mask(String accountNumber) {
        if (accountNumber.length() <= VISIBLE_DIGITS) {
            return accountNumber;
        }
        return MASK + accountNumber.substring(accountNumber.length() - VISIBLE_DIGITS);
    }
}
