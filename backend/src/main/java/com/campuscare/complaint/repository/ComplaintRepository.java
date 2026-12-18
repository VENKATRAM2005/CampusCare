package com.campuscare.complaint.repository;

import com.campuscare.complaint.entity.Complaint;
import com.campuscare.complaint.entity.EscalationLevel;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    List<Complaint> findByStudentIdOrderByCreatedAtDesc(String studentId);

    List<Complaint> findByDepartmentAndEscalationLevelAndCategoryNotOrderByCreatedAtDesc(
            String department,
            EscalationLevel escalationLevel,
            String category);

    List<Complaint> findByDepartmentAndEscalationLevelOrderByCreatedAtDesc(
            String department,
            EscalationLevel escalationLevel);

    List<Complaint> findAllByOrderByCreatedAtDesc();

    List<Complaint> findByEscalationLevelIsNullOrStatus(String status);
}
