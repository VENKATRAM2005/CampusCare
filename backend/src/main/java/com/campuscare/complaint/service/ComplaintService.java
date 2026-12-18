package com.campuscare.complaint.service;

import com.campuscare.complaint.dto.ComplaintCreateRequest;
import com.campuscare.complaint.dto.ComplaintFeedbackRequest;
import com.campuscare.complaint.dto.ComplaintResponse;
import com.campuscare.complaint.dto.ComplaintStatusUpdateRequest;
import com.campuscare.complaint.entity.Complaint;
import com.campuscare.complaint.entity.ComplaintCategory;
import com.campuscare.complaint.entity.ComplaintPriority;
import com.campuscare.complaint.entity.ComplaintStatus;
import com.campuscare.complaint.entity.EscalationLevel;
import com.campuscare.complaint.repository.ComplaintRepository;
import com.campuscare.entity.Role;
import com.campuscare.entity.User;
import com.campuscare.exception.BadRequestException;
import com.campuscare.exception.ResourceNotFoundException;
import com.campuscare.exception.UnauthorizedException;
import com.campuscare.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ComplaintService {

    private static final String DEPT_MAINTENANCE = "MAINTENANCE";
    private static final String DEPT_ANTI_RAGGING = "ANTI_RAGGING";
    private static final String DEPT_ADMINISTRATION = "ADMINISTRATION";

    private final ComplaintRepository complaintRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getComplaints() {
        User caller = resolveAuthenticatedUser();

        List<Complaint> complaints = switch (caller.getRole()) {
            case STUDENT -> complaintRepository.findByStudentIdOrderByCreatedAtDesc(caller.getLoginId());
            case MENTOR -> complaintRepository
                    .findByDepartmentAndEscalationLevelAndCategoryNotOrderByCreatedAtDesc(
                            caller.getDepartment(),
                            EscalationLevel.MENTOR,
                            ComplaintCategory.MENTOR_RELATED.name());
            case HOD -> complaintRepository.findByDepartmentAndEscalationLevelOrderByCreatedAtDesc(
                    caller.getDepartment(),
                    EscalationLevel.HOD);
            case ADMIN -> complaintRepository.findAllByOrderByCreatedAtDesc();
        };

        return complaints.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ComplaintResponse getComplaintById(Long id) {
        User caller = resolveAuthenticatedUser();
        Complaint complaint = findComplaintOrThrow(id);

        if (!canViewComplaint(caller, complaint)) {
            throw new AccessDeniedException("You do not have permission to view this complaint");
        }

        return toResponse(complaint);
    }

    @Transactional
    public ComplaintResponse createComplaint(ComplaintCreateRequest request) {
        User caller = resolveAuthenticatedUser();
        if (caller.getRole() != Role.STUDENT) {
            throw new AccessDeniedException("Only students can file complaints");
        }

        String studentDept = caller.getDepartment();
        if (studentDept == null || studentDept.isBlank()) {
            throw new BadRequestException("Student account does not have an assigned department");
        }

        RoutingDecision routing = resolveRouting(request.getCategory(), studentDept.trim());
        ComplaintPriority priority = resolvePriority(request.getCategory(), request.getPriority());
        LocalDateTime now = LocalDateTime.now();

        List<Map<String, Object>> history = new ArrayList<>();
        history.add(buildHistoryEntry(
                ComplaintStatus.PENDING.name(),
                now,
                caller.getName(),
                "Grievance filed successfully."));

        Complaint complaint = Complaint.builder()
                .studentId(caller.getLoginId())
                .studentName(caller.getName())
                .studentDept(studentDept.trim())
                .title(request.getTitle().trim())
                .description(request.getDescription().trim())
                .category(request.getCategory().name())
                .priority(priority.name())
                .status(ComplaintStatus.PENDING.name())
                .department(routing.department())
                .escalationLevel(routing.escalationLevel())
                .escalatedToHOD(routing.escalatedToHOD())
                .escalatedToAdmin(routing.escalatedToAdmin())
                .imageUrl(request.getImageUrl())
                .statusHistory(history)
                .createdAt(now)
                .updatedAt(now)
                .build();

        return toResponse(complaintRepository.save(complaint));
    }

    @Transactional
    public ComplaintResponse updateComplaintStatus(Long id, ComplaintStatusUpdateRequest request) {
        User caller = resolveAuthenticatedUser();
        Complaint complaint = findComplaintOrThrow(id);

        if (!canModifyComplaintStatus(caller, complaint)) {
            throw new AccessDeniedException("You do not have permission to update this complaint");
        }

        ComplaintStatus currentStatus = parseCurrentStatus(complaint.getStatus());
        ComplaintStatus targetStatus = request.getStatus();
        validateStatusTransition(currentStatus, targetStatus);

        LocalDateTime now = LocalDateTime.now();
        String trimmedRemarks = request.getRemarks() != null && !request.getRemarks().isBlank()
                ? request.getRemarks().trim()
                : null;

        complaint.setStatus(targetStatus.name());
        complaint.setUpdatedAt(now);

        if (trimmedRemarks != null) {
            switch (caller.getRole()) {
                case MENTOR -> complaint.setMentorRemarks(trimmedRemarks);
                case HOD -> complaint.setHodRemarks(trimmedRemarks);
                case ADMIN -> complaint.setAdminRemarks(trimmedRemarks);
                case STUDENT -> throw new AccessDeniedException("Students cannot update complaint status");
            }
        }

        if (targetStatus == ComplaintStatus.RESOLVED) {
            complaint.setResolvedByRole(caller.getRole().name());
        }

        List<Map<String, Object>> history = complaint.getStatusHistory() != null
                ? new ArrayList<>(complaint.getStatusHistory())
                : new ArrayList<>();
        history.add(buildHistoryEntry(
                targetStatus.name(),
                now,
                caller.getRole().name() + ": " + caller.getName(),
                trimmedRemarks));
        complaint.setStatusHistory(history);

        return toResponse(complaintRepository.save(complaint));
    }

    @Transactional
    public ComplaintResponse submitFeedback(Long id, ComplaintFeedbackRequest request) {
        User caller = resolveAuthenticatedUser();
        Complaint complaint = findComplaintOrThrow(id);

        if (caller.getRole() != Role.STUDENT || !Objects.equals(complaint.getStudentId(), caller.getLoginId())) {
            throw new AccessDeniedException("Only the complaint owner can submit feedback");
        }

        if (!ComplaintStatus.RESOLVED.name().equals(complaint.getStatus())) {
            throw new BadRequestException("Feedback can only be submitted on resolved complaints");
        }

        Map<String, Object> feedbackMap = new LinkedHashMap<>();
        feedbackMap.put("rating", request.getRating());
        feedbackMap.put("comment", request.getComment() != null ? request.getComment().trim() : "");

        complaint.setFeedback(feedbackMap);
        complaint.setUpdatedAt(LocalDateTime.now());

        return toResponse(complaintRepository.save(complaint));
    }

    @Transactional
    public void deleteComplaint(Long id) {
        User caller = resolveAuthenticatedUser();
        Complaint complaint = findComplaintOrThrow(id);

        if (caller.getRole() != Role.STUDENT || !Objects.equals(complaint.getStudentId(), caller.getLoginId())) {
            throw new AccessDeniedException("Only the complaint owner can delete this complaint");
        }

        if (!ComplaintStatus.PENDING.name().equals(complaint.getStatus())) {
            throw new BadRequestException("Only pending complaints can be withdrawn");
        }

        complaintRepository.delete(complaint);
    }

    private User resolveAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new UnauthorizedException("Authentication required");
        }

        return userRepository.findByLoginId(authentication.getName())
                .orElseThrow(() -> new UnauthorizedException("Authentication required"));
    }

    private Complaint findComplaintOrThrow(Long id) {
        return complaintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found"));
    }

    private boolean canViewComplaint(User caller, Complaint complaint) {
        return switch (caller.getRole()) {
            case ADMIN -> true;
            case STUDENT -> Objects.equals(complaint.getStudentId(), caller.getLoginId());
            case MENTOR -> Objects.equals(complaint.getDepartment(), caller.getDepartment())
                    && resolveEscalationLevel(complaint) == EscalationLevel.MENTOR
                    && !ComplaintCategory.MENTOR_RELATED.name().equals(complaint.getCategory());
            case HOD -> Objects.equals(complaint.getDepartment(), caller.getDepartment())
                    && resolveEscalationLevel(complaint) == EscalationLevel.HOD;
        };
    }

    private boolean canModifyComplaintStatus(User caller, Complaint complaint) {
        EscalationLevel level = resolveEscalationLevel(complaint);
        return switch (caller.getRole()) {
            case STUDENT -> false;
            case MENTOR -> Objects.equals(complaint.getDepartment(), caller.getDepartment())
                    && level == EscalationLevel.MENTOR
                    && !ComplaintCategory.MENTOR_RELATED.name().equals(complaint.getCategory());
            case HOD -> Objects.equals(complaint.getDepartment(), caller.getDepartment())
                    && level == EscalationLevel.HOD;
            case ADMIN -> level == EscalationLevel.ADMIN;
        };
    }

    private EscalationLevel resolveEscalationLevel(Complaint complaint) {
        if (complaint.getEscalationLevel() != null) {
            return complaint.getEscalationLevel();
        }
        return inferEscalationLevel(complaint);
    }

    public static EscalationLevel inferEscalationLevel(Complaint complaint) {
        if (Boolean.TRUE.equals(complaint.getEscalatedToAdmin())) {
            return EscalationLevel.ADMIN;
        }
        String category = complaint.getCategory();
        if (ComplaintCategory.INFRASTRUCTURE.name().equals(category)
                || ComplaintCategory.RAGGING.name().equals(category)
                || ComplaintCategory.OTHERS.name().equals(category)) {
            return EscalationLevel.ADMIN;
        }
        if (Boolean.TRUE.equals(complaint.getEscalatedToHOD())
                || ComplaintCategory.MENTOR_RELATED.name().equals(category)) {
            return EscalationLevel.HOD;
        }
        return EscalationLevel.MENTOR;
    }

    private RoutingDecision resolveRouting(ComplaintCategory category, String studentDept) {
        return switch (category) {
            case ACADEMICS -> new RoutingDecision(studentDept, EscalationLevel.MENTOR, false, false);
            case MENTOR_RELATED -> new RoutingDecision(studentDept, EscalationLevel.HOD, true, false);
            case INFRASTRUCTURE -> new RoutingDecision(DEPT_MAINTENANCE, EscalationLevel.ADMIN, false, true);
            case RAGGING -> new RoutingDecision(DEPT_ANTI_RAGGING, EscalationLevel.ADMIN, false, true);
            case OTHERS -> new RoutingDecision(DEPT_ADMINISTRATION, EscalationLevel.ADMIN, false, true);
        };
    }

    private ComplaintPriority resolvePriority(ComplaintCategory category, ComplaintPriority requestedPriority) {
        if (category == ComplaintCategory.RAGGING) {
            return ComplaintPriority.HIGH;
        }
        return requestedPriority != null ? requestedPriority : ComplaintPriority.MEDIUM;
    }

    private ComplaintStatus parseCurrentStatus(String rawStatus) {
        if ("ESCALATED".equalsIgnoreCase(rawStatus)) {
            return ComplaintStatus.IN_PROGRESS;
        }
        try {
            return ComplaintStatus.valueOf(rawStatus);
        } catch (Exception ex) {
            throw new BadRequestException("Unsupported complaint status: " + rawStatus);
        }
    }

    private void validateStatusTransition(ComplaintStatus current, ComplaintStatus target) {
        if (current == ComplaintStatus.RESOLVED) {
            throw new BadRequestException("Resolved complaints cannot change status");
        }
        if (current == ComplaintStatus.IN_PROGRESS && target == ComplaintStatus.PENDING) {
            throw new BadRequestException("Cannot revert complaint from IN_PROGRESS to PENDING");
        }
    }

    private Map<String, Object> buildHistoryEntry(
            String status,
            LocalDateTime timestamp,
            String updatedBy,
            String remarks) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("status", status);
        entry.put("timestamp", timestamp.toString());
        entry.put("updatedBy", updatedBy);
        if (remarks != null) {
            entry.put("remarks", remarks);
        }
        return entry;
    }

    private ComplaintResponse toResponse(Complaint complaint) {
        String status = "ESCALATED".equalsIgnoreCase(complaint.getStatus())
                ? ComplaintStatus.IN_PROGRESS.name()
                : complaint.getStatus();

        return ComplaintResponse.builder()
                .id(complaint.getId())
                .studentId(complaint.getStudentId())
                .studentName(complaint.getStudentName())
                .studentDept(complaint.getStudentDept())
                .title(complaint.getTitle())
                .description(complaint.getDescription())
                .category(complaint.getCategory())
                .priority(complaint.getPriority())
                .status(status)
                .department(complaint.getDepartment())
                .escalationLevel(resolveEscalationLevel(complaint))
                .escalatedToAdmin(complaint.getEscalatedToAdmin())
                .escalatedToHOD(complaint.getEscalatedToHOD())
                .adminRemarks(complaint.getAdminRemarks())
                .hodRemarks(complaint.getHodRemarks())
                .mentorRemarks(complaint.getMentorRemarks())
                .feedback(complaint.getFeedback())
                .imageUrl(complaint.getImageUrl())
                .resolvedByRole(complaint.getResolvedByRole())
                .statusHistory(complaint.getStatusHistory())
                .createdAt(complaint.getCreatedAt())
                .updatedAt(complaint.getUpdatedAt())
                .build();
    }

    private record RoutingDecision(
            String department,
            EscalationLevel escalationLevel,
            boolean escalatedToHOD,
            boolean escalatedToAdmin) {
    }
}
