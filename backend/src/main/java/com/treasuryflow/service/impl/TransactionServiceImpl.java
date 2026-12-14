package com.treasuryflow.service.impl;

import com.treasuryflow.dto.request.TransactionFilter;
import com.treasuryflow.dto.response.PageResponse;
import com.treasuryflow.dto.response.TransactionResponse;
import com.treasuryflow.mapper.TransactionMapper;
import com.treasuryflow.repository.PaymentTransactionRepository;
import com.treasuryflow.repository.specification.TransactionSpecifications;
import com.treasuryflow.service.TransactionService;
import com.treasuryflow.util.BusinessCalendar;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TransactionServiceImpl implements TransactionService {

    private final PaymentTransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final BusinessCalendar calendar;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> search(TransactionFilter filter, Pageable pageable) {
        return PageResponse.from(
                transactionRepository.findAll(TransactionSpecifications.matching(
                        filter, calendar.between(filter.from(), filter.to())), pageable),
                transactionMapper::toResponse);
    }
}
