package com.school.service;

import com.school.tenancy.CurrentSchool;
import com.school.entity.AuditLog;
import com.school.repository.AuditLogRepository;
import com.school.security.CurrentUserService;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Writes audit trail entries in their own transaction so that an audit record is kept even when it is
 * written from a read-only flow, and an audit failure never breaks the business operation.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditLogRepository repository;
    private final CurrentUserService currentUserService;
    private final CurrentSchool currentSchool;

    public AuditService(AuditLogRepository repository, CurrentUserService currentUserService,
                        CurrentSchool currentSchool) {
        this.currentSchool = currentSchool;
        this.repository = repository;
        this.currentUserService = currentUserService;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(String action, String entityName, Long entityId, String details) {
        if (currentSchool.idOrNull() == null) {
            log.info("{} {} {}: {} (no school chosen)", action, entityName, entityId, details);
            return;
        }
        try {
            AuditLog entry = new AuditLog();
            entry.setUsername(currentUserService.username());
            entry.setAction(action);
            entry.setEntityName(entityName);
            entry.setEntityId(entityId);
            entry.setDetails(details != null && details.length() > 1000 ? details.substring(0, 1000) : details);
            entry.setIpAddress(clientIp());
            repository.save(entry);
        } catch (RuntimeException e) {
            log.error("Failed to write audit log {} {} {}", action, entityName, entityId, e);
        }
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> search(String q, Pageable pageable) {
        return repository.search(q, pageable);
    }

    private String clientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest request = attrs.getRequest();
            return request.getRemoteAddr();
        }
        return null;
    }
}
