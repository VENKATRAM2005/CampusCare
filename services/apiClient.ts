export const API_BASE_URL =
  ((import.meta.env.VITE_API_BASE_URL as string | undefined) || 'http://localhost:8080').replace(/\/+$/, '');

export const TOKEN_STORAGE_KEY = 'jwt';
export const SESSION_STORAGE_KEY = 'campuscare_session';

export interface BackendErrorPayload {
  status?: number;
  error?: string;
  message?: string;
  code?: string;
  validationErrors?: Record<string, string>;
}

export class ApiError extends Error {
  status: number;
  code?: string;
  validationErrors?: Record<string, string>;

  constructor(
    status: number,
    message: string,
    code?: string,
    validationErrors?: Record<string, string>
  ) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.validationErrors = validationErrors;
  }
}

interface AuthHandlers {
  onUnauthorized?: (message: string) => void;
  onPasswordChangeRequired?: () => void;
}

let authHandlers: AuthHandlers = {};
let unauthorizedDispatchInFlight = false;

export const registerAuthHandlers = (handlers: AuthHandlers) => {
  authHandlers = handlers;
};

export const getAuthToken = (): string | null => {
  return localStorage.getItem(TOKEN_STORAGE_KEY);
};

export const setAuthToken = (token: string) => {
  localStorage.setItem(TOKEN_STORAGE_KEY, token);
};

export const clearAuthStorage = () => {
  localStorage.removeItem(TOKEN_STORAGE_KEY);
  localStorage.removeItem(SESSION_STORAGE_KEY);
};

export const isTokenExpired = (token: string): boolean => {
  try {
    const parts = token.split('.');
    if (parts.length !== 3) {
      return true;
    }
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    const payload = JSON.parse(atob(padded)) as { exp?: number };
    if (typeof payload.exp !== 'number') {
      return true;
    }
    return payload.exp * 1000 <= Date.now();
  } catch {
    return true;
  }
};

const notifyUnauthorized = (message: string) => {
  if (unauthorizedDispatchInFlight) {
    return;
  }
  const hadAuthState =
    Boolean(localStorage.getItem(TOKEN_STORAGE_KEY)) ||
    Boolean(localStorage.getItem(SESSION_STORAGE_KEY));
  clearAuthStorage();
  if (hadAuthState && authHandlers.onUnauthorized) {
    unauthorizedDispatchInFlight = true;
    try {
      authHandlers.onUnauthorized(message);
    } finally {
      unauthorizedDispatchInFlight = false;
    }
  }
};

const extractErrorMessage = (
  status: number,
  payload: BackendErrorPayload | null,
  fallback: string
): string => {
  if (payload?.validationErrors) {
    const firstValidationMessage = Object.values(payload.validationErrors)[0];
    if (firstValidationMessage) {
      return firstValidationMessage;
    }
  }
  if (payload?.message && payload.message.trim().length > 0) {
    return payload.message;
  }
  if (status === 401) {
    return 'Authentication required. Please sign in.';
  }
  if (status === 403) {
    return 'You do not have permission to perform this action.';
  }
  return fallback;
};

export interface ApiFetchOptions extends RequestInit {
  requiresAuth?: boolean;
}

export async function apiFetch<T>(path: string, options: ApiFetchOptions = {}): Promise<T> {
  const { requiresAuth = true, headers: customHeaders, ...restOptions } = options;
  const headers = new Headers(customHeaders);

  if (restOptions.body !== undefined && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  if (requiresAuth) {
    const token = getAuthToken();
    if (!token || isTokenExpired(token)) {
      const message = 'Your session has expired. Please sign in again.';
      notifyUnauthorized(message);
      throw new ApiError(401, message, 'UNAUTHORIZED');
    }
    headers.set('Authorization', `Bearer ${token}`);
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...restOptions,
      headers,
    });
  } catch {
    throw new ApiError(
      0,
      'Unable to reach the server. Please verify the backend is running and try again.',
      'NETWORK_ERROR'
    );
  }

  const contentType = response.headers.get('content-type') || '';
  let parsedBody: unknown = null;
  if (contentType.includes('application/json')) {
    try {
      parsedBody = await response.json();
    } catch {
      parsedBody = null;
    }
  } else {
    const text = await response.text().catch(() => '');
    parsedBody = text ? { message: text } : null;
  }

  if (!response.ok) {
    const payload =
      parsedBody && typeof parsedBody === 'object' ? (parsedBody as BackendErrorPayload) : null;

    if (requiresAuth && response.status === 401) {
      const msg = extractErrorMessage(
        401,
        payload,
        'Your session has expired or is invalid. Please sign in again.'
      );
      notifyUnauthorized(msg);
      throw new ApiError(401, msg, payload?.code || 'UNAUTHORIZED', payload?.validationErrors);
    }

    if (requiresAuth && response.status === 403 && payload?.code === 'PASSWORD_CHANGE_REQUIRED') {
      authHandlers.onPasswordChangeRequired?.();
    }

    const message = extractErrorMessage(
      response.status,
      payload,
      `Request failed with status ${response.status}.`
    );
    throw new ApiError(response.status, message, payload?.code, payload?.validationErrors);
  }

  return parsedBody as T;
}
