import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios';
import type { AuthResponse } from './types';

/**
 * The access token lives only in memory, never in localStorage, so a script injected into the
 * page cannot read it from storage. The refresh token is an httpOnly cookie the browser sends
 * to /api/auth by itself, so a page reload restores the session with one refresh call.
 */
let accessToken: string | null = null;
let onSessionExpired: () => void = () => {};

export function setAccessToken(token: string | null) {
  accessToken = token;
}

/** Called once by the auth provider, so an expired session sends the user back to the login page. */
export function setSessionExpiredHandler(handler: () => void) {
  onSessionExpired = handler;
}

export const api = axios.create({ baseURL: '/api', withCredentials: true });

api.interceptors.request.use((config) => {
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`;
  }
  return config;
});

/** Several requests may hit a 401 at once; they all wait for the same refresh. */
let refreshInFlight: Promise<AuthResponse> | null = null;

export function refreshSession(): Promise<AuthResponse> {
  refreshInFlight ??= axios
    .post<AuthResponse>('/api/auth/refresh', null, { withCredentials: true })
    .then((response) => {
      setAccessToken(response.data.accessToken);
      return response.data;
    })
    .finally(() => {
      refreshInFlight = null;
    });
  return refreshInFlight;
}

type RetriableConfig = InternalAxiosRequestConfig & { retried?: boolean };

api.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const config = error.config as RetriableConfig | undefined;
    const isAuthCall = config?.url?.startsWith('/auth/');
    if (error.response?.status !== 401 || !config || config.retried || isAuthCall) {
      throw error;
    }
    config.retried = true;
    try {
      await refreshSession();
    } catch {
      setAccessToken(null);
      onSessionExpired();
      throw error;
    }
    return api(config);
  },
);
