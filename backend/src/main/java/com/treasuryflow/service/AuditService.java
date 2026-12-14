package com.treasuryflow.service;

import com.treasuryflow.dto.AuditEvent;

public interface AuditService {

    /** Records the event in the caller's transaction, so it is kept only if the action is. */
    void record(AuditEvent event);
}
