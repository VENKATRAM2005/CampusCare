package com.campuscare.complaint.config;

import com.campuscare.complaint.entity.Complaint;
import com.campuscare.complaint.entity.ComplaintStatus;
import com.campuscare.complaint.entity.EscalationLevel;
import com.campuscare.complaint.repository.ComplaintRepository;
import com.campuscare.complaint.service.ComplaintService;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(2)
@RequiredArgsConstructor
@Slf4j
public class ComplaintDataMigrationRunner implements CommandLineRunner {

    private final ComplaintRepository complaintRepository;

    @Override
    @Transactional
    public void run(String... args) {
        List<Complaint> candidates = complaintRepository.findByEscalationLevelIsNullOrStatus("ESCALATED");
        if (candidates.isEmpty()) {
            log.info("Complaint migration check: no legacy records require updates");
            return;
        }

        List<Complaint> updated = new ArrayList<>();
        for (Complaint complaint : candidates) {
            boolean modified = false;

            if ("ESCALATED".equalsIgnoreCase(complaint.getStatus())) {
                complaint.setStatus(ComplaintStatus.IN_PROGRESS.name());
                modified = true;
            }

            if (complaint.getEscalationLevel() == null) {
                EscalationLevel inferred = ComplaintService.inferEscalationLevel(complaint);
                complaint.setEscalationLevel(inferred);
                modified = true;
            }

            if (modified) {
                updated.add(complaint);
            }
        }

        if (!updated.isEmpty()) {
            complaintRepository.saveAll(updated);
            log.info("Migrated {} existing complaint record(s) with escalation_level/status normalization",
                    updated.size());
        }
    }
}
