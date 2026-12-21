export const GATEWAY_URL =
  'https://ogqvphevsfqquevqzvga.supabase.co/functions/v1/swift-processor';

const FUNCTIONS_BASE = 'https://ogqvphevsfqquevqzvga.supabase.co/functions/v1';

export const EDGE_FUNCTIONS = {
  createDynamicAccount: '/functions/v1/Create-Dynamic-Account',
  createPermanentAccount: '/functions/v1/Create-Permanent-Account',
  deleteUserAccount: '/functions/v1/delete-user-account',
  flutterwaveWebhook: '/functions/v1/Flutterwave--webhook',
  generateApiKey: '/functions/v1/Generate-api-key',
  gsubzVtuServices: '/functions/v1/Gsubz-VTU-Services',
} as const;

export const EDGE_FUNCTION_URLS = {
  createDynamicAccount: `${FUNCTIONS_BASE}/Create-Dynamic-Account`,
  createPermanentAccount: `${FUNCTIONS_BASE}/Create-Permanent-Account`,
  deleteUserAccount: `${FUNCTIONS_BASE}/delete-user-account`,
  flutterwaveWebhook: `${FUNCTIONS_BASE}/Flutterwave--webhook`,
  generateApiKey: `${FUNCTIONS_BASE}/Generate-api-key`,
  gsubzVtuServices: `${FUNCTIONS_BASE}/Gsubz-VTU-Services`,
} as const;

export const OFFLINE_MESSAGE =
  'No internet connection. Please check your network connection and try again.';

export function isOffline(): boolean {
  return typeof navigator !== 'undefined' && navigator.onLine === false;
}

export interface GwOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  query?: Record<string, string | number | boolean | undefined>;
  prefer?: string;
  /** Pass '' to explicitly send NO Authorization header (e.g., pre-login calls). */
  accessToken?: string;
  rawBody?: BodyInit;
  contentType?: string;
  skipRefresh?: boolean;
  /** Skip the offline network banner check (used exclusively for Delete Account). */
  skipOfflineCheck?: boolean;
}

export interface GwResponse<T = unknown> {
  ok: boolean;
  status: number;
  data: T | null;
  rawText: string;
  error: string | null;
}

// Keep session tokens strictly in JS memory (never localStorage / sessionStorage).
let memAccessToken: string | null = null;
let memRefreshToken: string | null = null;
let refreshPromise: Promise<boolean> | null = null;

export function getAccessToken(): string | null {
  return memAccessToken;
}

export function getRefreshToken(): string | null {
  return memRefreshToken;
}

export function setSessionTokens(accessToken: string | null, refreshToken?: string | null): void {
  memAccessToken = accessToken && accessToken.length > 0 ? accessToken : null;
  if (refreshToken !== undefined) {
    memRefreshToken = refreshToken && refreshToken.length > 0 ? refreshToken : null;
  }
}

export function clearSessionTokens(): void {
  memAccessToken = null;
  memRefreshToken = null;
}

function extractError(rawText: string, status: number, isOtp = false): string {
  let msg = '';
  try {
    const parsed = JSON.parse(rawText) as Record<string, unknown>;
    const candidate = parsed.error_description ?? parsed.msg ?? parsed.message ?? parsed.error;
    if (typeof candidate === 'string' && candidate.trim()) {
      msg = candidate.trim();
    }
  } catch {
    // Non-JSON error body
  }

  const lower = msg.toLowerCase();
  if (isOtp) {
    if (lower.includes('expired') || lower.includes('otp_expired')) {
      return 'That code has expired. Tap Resend code to get a new one.';
    }
    if (lower.includes('invalid') || lower.includes('token') || [400, 401, 403, 422].includes(status)) {
      return 'That code is incorrect or expired. Please check it and try again.';
    }
  }
  if (status === 429 || lower.includes('rate')) {
    return 'Too many attempts. Please wait a moment and try again.';
  }
  if (
    status === 403 ||
    lower.includes('row-level security') ||
    lower.includes('permission denied') ||
    lower.includes('42501')
  ) {
    console.warn(`[RLS/permission] HTTP ${status}:`, msg || rawText.slice(0, 200));
    return 'Access denied by security policy. Please verify your session or contact support.';
  }
  if (msg) {
    return msg.replace(/supabase/gi, 'server');
  }
  if (status === 401) return 'Your session expired. Please sign in again.';
  if (status >= 500) return 'Server is temporarily unavailable. Please try again shortly.';
  return 'Request failed. Please try again.';
}

async function refreshSession(): Promise<boolean> {
  if (!memRefreshToken) return false;
  if (refreshPromise) return refreshPromise;

  const refreshToUse = memRefreshToken;
  refreshPromise = (async () => {
    try {
      const res = await gw<{ access_token?: string; refresh_token?: string }>('/auth/v1/token', {
        method: 'POST',
        query: { grant_type: 'refresh_token' },
        body: { refresh_token: refreshToUse },
        accessToken: '',
        skipRefresh: true,
      });
      if (res.ok && res.data?.access_token) {
        setSessionTokens(res.data.access_token, res.data.refresh_token ?? refreshToUse);
        return true;
      }
      return false;
    } catch {
      return false;
    } finally {
      refreshPromise = null;
    }
  })();

  return refreshPromise;
}

/**
 * Single gateway helper for every backend call.
 * Sends requests exclusively to GATEWAY_URL with the real path in `x-target-path`.
 * Never sends `apikey`. Sends `Authorization: Bearer <token>` only when logged in.
 */
export async function gw<T = unknown>(
  path: string,
  options: GwOptions = {},
  _isRetry = false,
): Promise<GwResponse<T>> {
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  const method = options.method ?? 'GET';

  const url = new URL(GATEWAY_URL);
  if (options.query) {
    for (const [k, v] of Object.entries(options.query)) {
      if (v !== undefined && v !== '') {
        url.searchParams.set(k, String(v));
      }
    }
  }

  const headers: Record<string, string> = {
    'x-target-path': normalizedPath,
  };

  const tokenToUse = options.accessToken !== undefined ? options.accessToken : memAccessToken;
  if (tokenToUse) {
    headers['Authorization'] = `Bearer ${tokenToUse}`;
  }

  if (options.prefer) {
    headers['Prefer'] = options.prefer;
  }

  let fetchBody: BodyInit | undefined;
  if (options.rawBody !== undefined) {
    fetchBody = options.rawBody;
    if (options.contentType) {
      headers['Content-Type'] = options.contentType;
    }
  } else if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
    fetchBody = JSON.stringify(options.body);
  }

  if (!options.skipOfflineCheck && isOffline()) {
    return {
      ok: false,
      status: 0,
      data: null,
      rawText: '',
      error: OFFLINE_MESSAGE,
    };
  }

  let response: Response;
  try {
    response = await fetch(url.toString(), {
      method,
      headers,
      body: method === 'GET' || method === 'DELETE' ? undefined : fetchBody,
    });
  } catch (err) {
    return {
      ok: false,
      status: 0,
      data: null,
      rawText: '',
      error: options.skipOfflineCheck
        ? (err instanceof Error ? err.message : 'Request failed.')
        : OFFLINE_MESSAGE,
    };
  }

  const isAuthTokenEndpoint = normalizedPath.startsWith('/auth/v1/token');
  if (
    response.status === 401 &&
    !options.skipRefresh &&
    !_isRetry &&
    options.accessToken === undefined &&
    !isAuthTokenEndpoint &&
    memRefreshToken
  ) {
    const refreshed = await refreshSession();
    if (refreshed) {
      return gw<T>(path, { ...options, skipRefresh: true }, true);
    }
  }

  const rawText = await response.text();
  let data: T | null = null;
  if (rawText) {
    try {
      data = JSON.parse(rawText) as T;
    } catch {
      data = null;
    }
  }

  const isOtpEndpoint = normalizedPath === '/auth/v1/verify';
  return {
    ok: response.ok,
    status: response.status,
    data,
    rawText,
    error: response.ok ? null : extractError(rawText, response.status, isOtpEndpoint),
  };
}

export interface GatewayUser {
  id?: string;
  email?: string;
  new_email?: string;
  user_metadata?: {
    fullname?: string;
    full_name?: string;
    phone?: string;
  };
  msg?: string;
  message?: string;
}

export interface GatewayAuthResponse {
  access_token?: string;
  refresh_token?: string;
  user?: GatewayUser;
  id?: string;
  email?: string;
  msg?: string;
  message?: string;
}

export interface VirtualAccountResult {
  bankName: string;
  accountNumber: string;
  accountName: string;
  expiresAt?: string;
  errorMessage?: string;
}

export function parseVirtualAccountResponse(
  rawData: unknown,
  fallbackName: string,
  isDynamic: boolean,
): VirtualAccountResult {
  if (!rawData || typeof rawData !== 'object') {
    return {
      bankName: '',
      accountNumber: '',
      accountName: fallbackName,
      errorMessage: 'Empty or invalid response from server.',
    };
  }
  const root = Array.isArray(rawData) ? (rawData[0] as Record<string, unknown> | undefined) : (rawData as Record<string, unknown>);
  if (!root || typeof root !== 'object') {
    return {
      bankName: '',
      accountNumber: '',
      accountName: fallbackName,
      errorMessage: 'Empty or invalid response from server.',
    };
  }

  const statusVal = typeof root.status === 'string' ? root.status.toLowerCase() : '';
  const explicitErr =
    typeof root.error === 'string' && root.error.trim()
      ? root.error.trim()
      : statusVal === 'error' || statusVal === 'failed' || root.success === false
        ? (typeof root.message === 'string' && root.message.trim() ? root.message.trim() : 'Account creation failed.')
        : undefined;
  if (explicitErr) {
    return { bankName: '', accountNumber: '', accountName: fallbackName, errorMessage: explicitErr };
  }

  const candidates: Record<string, unknown>[] = [root];
  for (const key of ['data', 'account', 'virtual_account', 'result']) {
    const nested = root[key];
    if (nested && typeof nested === 'object' && !Array.isArray(nested)) {
      const obj = nested as Record<string, unknown>;
      candidates.push(obj);
      for (const inner of ['account', 'virtual_account', 'meta']) {
        const sub = obj[inner];
        if (sub && typeof sub === 'object' && !Array.isArray(sub)) {
          candidates.push(sub as Record<string, unknown>);
        }
      }
    }
  }

  const pick = (...keys: string[]): string | undefined => {
    for (const obj of candidates) {
      for (const k of keys) {
        const v = obj[k];
        if (typeof v === 'string' && v.trim() && v.trim().toLowerCase() !== 'null') {
          return v.trim();
        }
        if (typeof v === 'number' && Number.isFinite(v)) {
          return String(v);
        }
      }
    }
    return undefined;
  };

  const accountNumber = pick('account_number', 'accountNumber', 'nuban', 'virtual_account_number', 'virtualAccountNumber') ?? '';
  const bankName = isDynamic
    ? 'Flutterwave MFB'
    : (pick('bank_name', 'bankName', 'account_bank_name', 'bank') ?? 'Dedicated Virtual Account');
  const accountName = isDynamic
    ? 'Wallet topup'
    : (pick('account_name', 'accountName', 'account_holder_name', 'customer_name') ?? fallbackName);
  const expiresAt = pick('expires_at', 'expiresAt', 'account_expiration_datetime', 'expiry_date', 'expiryDate', 'expiration');
  const errorMessage = accountNumber
    ? undefined
    : pick('message', 'msg', 'detail', 'response_message') ?? 'The server did not return an account number.';

  return { bankName, accountNumber, accountName, expiresAt, errorMessage };
}

export function parseApiKeyResponse(rawData: unknown, rawText = ''): string | null {
  if (rawData && typeof rawData === 'object' && !Array.isArray(rawData)) {
    const root = rawData as Record<string, unknown>;
    const candidates: Record<string, unknown>[] = [root];
    for (const k of ['data', 'result']) {
      const nested = root[k];
      if (nested && typeof nested === 'object' && !Array.isArray(nested)) {
        candidates.push(nested as Record<string, unknown>);
      }
    }
    for (const obj of candidates) {
      for (const field of ['api_key', 'apiKey', 'key', 'token', 'secret', 'value']) {
        const v = obj[field];
        if (typeof v === 'string' && v.trim() && v.trim().toLowerCase() !== 'null') {
          return v.trim();
        }
      }
    }
  }
  const match = rawText.match(/(drd|sk|pk)_[a-zA-Z0-9_-]{8,}/);
  return match ? match[0] : null;
}
