import { Role } from '../types';
import { apiFetch } from './apiClient';

export interface LoginRequest {
  loginId: string;
  password: string;
}

export interface LoginResponse {
  token: string;
  loginId: string;
  name: string;
  role: Role;
  department: string | null;
  year: number | null;
  firstLogin: boolean;
}

export interface ChangePasswordRequest {
  oldPassword: string;
  newPassword: string;
}

export interface ChangePasswordResponse {
  message: string;
  firstLogin: boolean;
}

export async function login(request: LoginRequest): Promise<LoginResponse> {
  return apiFetch<LoginResponse>('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify(request),
    requiresAuth: false,
  });
}

export async function changePassword(
  request: ChangePasswordRequest
): Promise<ChangePasswordResponse> {
  return apiFetch<ChangePasswordResponse>('/api/auth/change-password', {
    method: 'PUT',
    body: JSON.stringify(request),
    requiresAuth: true,
  });
}
