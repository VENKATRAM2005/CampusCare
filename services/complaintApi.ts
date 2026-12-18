import { Complaint, ComplaintCategory, ComplaintStatus, Department, Priority, StudentDept } from '../types';
import { apiFetch } from './apiClient';

const COMPLAINTS_PATH = '/api/complaints';

const normalizeComplaint = (complaint: Partial<Complaint>): Complaint => ({
  id: String(complaint.id ?? ''),
  studentId: complaint.studentId ?? '',
  studentName: complaint.studentName ?? '',
  studentDept: complaint.studentDept ?? StudentDept.CSE,
  title: complaint.title ?? '',
  description: complaint.description ?? '',
  category: complaint.category ?? ComplaintCategory.OTHERS,
  priority: complaint.priority ?? Priority.MEDIUM,
  status: complaint.status ?? ComplaintStatus.PENDING,
  department: complaint.department ?? Department.ADMINISTRATION,
  createdAt: complaint.createdAt ?? new Date().toISOString(),
  updatedAt: complaint.updatedAt ?? complaint.createdAt ?? new Date().toISOString(),
  escalatedToAdmin: complaint.escalatedToAdmin ?? false,
  escalatedToHOD: complaint.escalatedToHOD ?? false,
  resolvedByRole: complaint.resolvedByRole,
  feedback: complaint.feedback,
  adminRemarks: complaint.adminRemarks,
  mentorRemarks: complaint.mentorRemarks,
  imageUrl: complaint.imageUrl,
  statusHistory: complaint.statusHistory ?? []
});

export const fetchComplaints = async (): Promise<Complaint[]> => {
  const data = await apiFetch<Partial<Complaint>[]>(COMPLAINTS_PATH, {
    method: 'GET',
  });
  return data.map(normalizeComplaint);
};

export const createComplaint = async (complaint: Complaint): Promise<Complaint> => {
  const { id: _id, ...complaintWithoutId } = complaint;

  const data = await apiFetch<Partial<Complaint>>(COMPLAINTS_PATH, {
    method: 'POST',
    body: JSON.stringify(complaintWithoutId),
  });

  return normalizeComplaint(data);
};

export const updateComplaint = async (complaint: Complaint): Promise<Complaint> => {
  const data = await apiFetch<Partial<Complaint>>(`${COMPLAINTS_PATH}/${complaint.id}`, {
    method: 'PUT',
    body: JSON.stringify(complaint),
  });

  return normalizeComplaint(data);
};

export const deleteComplaint = async (complaintId: string): Promise<void> => {
  await apiFetch<void>(`${COMPLAINTS_PATH}/${complaintId}`, {
    method: 'DELETE',
  });
};
