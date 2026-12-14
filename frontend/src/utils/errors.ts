import { isAxiosError } from 'axios';
import type { ApiError, RiskCheck } from '../api/types';

/** The API's error body, or null for network failures and anything else. */
export function apiError(error: unknown): ApiError | null {
  if (isAxiosError<ApiError>(error) && error.response?.data && typeof error.response.data === 'object') {
    return error.response.data;
  }
  return null;
}

/** A sentence to show the user for any failed request. */
export function errorMessage(error: unknown): string {
  const body = apiError(error);
  if (body?.message) {
    return body.message;
  }
  if (isAxiosError(error) && !error.response) {
    return 'Cannot reach the server. Check that the backend is running.';
  }
  return 'Something went wrong. Please try again.';
}

/** The failed checks attached to a 422 "blocked by risk checks" response. */
export function blockingRiskChecks(error: unknown): RiskCheck[] {
  const details = apiError(error)?.details;
  return Array.isArray(details) ? (details as RiskCheck[]) : [];
}
