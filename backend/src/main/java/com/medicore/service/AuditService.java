package com.medicore.service;

import com.medicore.dto.audit.AuditLogResponse;
import com.medicore.dto.common.PageResponse;
import com.medicore.entity.AuditLog;
import com.medicore.repository.AuditLogRepository;
import com.medicore.security.CurrentUserService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records important actions. Runs inside the caller's transaction, so if the business
 * change rolls back, the audit entry rolls back too (no "phantom" audit records).
 */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final CurrentUserService currentUserService;

    public AuditService(AuditLogRepository auditLogRepository, CurrentUserService currentUserService) {
        this.auditLogRepository = auditLogRepository;
        this.currentUserService = currentUserService;
    }

    /**
     * @param details short, non-sensitive description – never clinical notes or personal data
     */
    @Transactional
    public void record(String action, String entityType, Long entityId, String details) {
        String actor = currentUserService.currentEmailOrAnonymous();
        auditLogRepository.save(new AuditLog(actor, action, entityType, entityId, details));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> recent(int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        return PageResponse.from(
                auditLogRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(page, 0), safeSize)),
                log -> new AuditLogResponse(log.getId(), log.getActorEmail(), log.getAction(), log.getEntityType(),
                        log.getEntityId(), log.getDetails(), log.getCreatedAt()));
    }
}
