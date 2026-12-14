package com.treasuryflow.service;

import com.treasuryflow.dto.request.TransactionFilter;
import com.treasuryflow.dto.response.PageResponse;
import com.treasuryflow.dto.response.TransactionResponse;
import org.springframework.data.domain.Pageable;

/** The history of what the bank actually did. */
public interface TransactionService {

    PageResponse<TransactionResponse> search(TransactionFilter filter, Pageable pageable);
}
