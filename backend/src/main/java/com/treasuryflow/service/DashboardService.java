package com.treasuryflow.service;

import com.treasuryflow.dto.response.DashboardSummaryResponse;
import com.treasuryflow.security.AuthenticatedUser;

public interface DashboardService {

    /** Totals by status, today's activity and, for Admin and Finance Manager, account positions. */
    DashboardSummaryResponse summary(AuthenticatedUser viewer);
}
