import type { TransactionExtraField, TransactionRecord } from './catalog';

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
  vtuApi: '/functions/v1/vtu-api',
} as const;

export const EDGE_FUNCTION_URLS = {
  createDynamicAccount: `${FUNCTIONS_BASE}/Create-Dynamic-Account`,
  createPermanentAccount: `${FUNCTIONS_BASE}/Create-Permanent-Account`,
  deleteUserAccount: `${FUNCTIONS_BASE}/delete-user-account`,
  flutterwaveWebhook: `${FUNCTIONS_BASE}/Flutterwave--webhook`,
  generateApiKey: `${FUNCTIONS_BASE}/Generate-api-key`,
  gsubzVtuServices: `${FUNCTIONS_BASE}/Gsubz-VTU-Services`,
  vtuApi: `${FUNCTIONS_BASE}/vtu-api`,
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
  extraHeaders?: Record<string, string>;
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

const PROVIDER_BALANCE_KEYWORDS = [
  'insufficient',
  'low balance',
  'balance too low',
  'not enough',
  'empty balance',
  'merchant balance',
  'provider balance',
  'api balance',
  'vendor balance',
  'reseller balance',
  'admin wallet',
  'wallet balance',
  'gsubz',
  'fund your',
  'please fund',
  'top up',
  'top-up',
  'no fund',
  'out of fund',
];

const FAILURE_STATUS_TOKENS = new Set([
  'failed',
  'fail',
  'error',
  'declined',
  'rejected',
  'cancelled',
  'canceled',
  'reversed',
  'refunded',
  'unsuccessful',
  'insufficient',
  'transaction_failed',
  'order_failed',
  'low_balance',
  'api_error',
]);

function stripUndefined(raw?: string | null): string {
  return (raw ?? '')
    .replace(/\bundefined\b/gi, '')
    .replace(/\s+/g, ' ')
    .trim();
}

function formatPurchaseFailure(rawReason?: string | null): string {
  const cleaned = stripUndefined((rawReason ?? '').replace(/supabase/gi, 'server'));
  const lower = cleaned.toLowerCase();
  if (
    !cleaned ||
    lower === 'null' ||
    PROVIDER_BALANCE_KEYWORDS.some((kw) => lower.includes(kw)) ||
    lower.includes('gsubz') ||
    lower.includes('provider') ||
    lower.includes('upstream') ||
    lower.includes('insufficient')
  ) {
    return 'Purchase failed. Please try again later.';
  }
  return lower.startsWith('purchase failed') ? cleaned : `Purchase failed: ${cleaned}`;
}

function extractCleanVtuError(obj: Record<string, unknown>, depth = 0): string | null {
  if (depth > 4) return null;
  for (const k of ['error', 'message', 'msg', 'description', 'response_description', 'reason', 'detail', 'details']) {
    const val = obj[k];
    if (typeof val === 'string') {
      const cleaned = stripUndefined(val);
      if (cleaned && !['null', 'false', 'none'].includes(cleaned.toLowerCase())) return cleaned;
    } else if (val && typeof val === 'object' && !Array.isArray(val) && k === 'error') {
      const nested = extractCleanVtuError(val as Record<string, unknown>, depth + 1);
      if (nested) return nested;
    }
  }
  for (const k of ['data', 'response', 'result']) {
    const nested = obj[k];
    if (nested && typeof nested === 'object' && !Array.isArray(nested)) {
      const found = extractCleanVtuError(nested as Record<string, unknown>, depth + 1);
      if (found) return found;
    }
  }
  return null;
}

function inspectVtuObject(obj: Record<string, unknown>, depth = 0): string | null {
  if (depth > 4) return null;

  if (obj.success === false || obj.ok === false) {
    return extractCleanVtuError(obj) ?? 'failed';
  }

  if (typeof obj.status === 'string') {
    const statusLower = obj.status.trim().toLowerCase();
    if (
      FAILURE_STATUS_TOKENS.has(statusLower) ||
      statusLower.includes('failed') ||
      statusLower.includes('insufficient') ||
      statusLower.includes('unsuccessful') ||
      statusLower.includes('error')
    ) {
      return extractCleanVtuError(obj) ?? statusLower;
    }
  }

  if (obj.code !== undefined && obj.code !== null) {
    const codeStr = String(obj.code).trim().toLowerCase();
    const numCode = Number(codeStr);
    if ((Number.isFinite(numCode) && numCode >= 400) || FAILURE_STATUS_TOKENS.has(codeStr)) {
      return extractCleanVtuError(obj) ?? codeStr;
    }
  }

  const errVal = obj.error;
  if (errVal === true) return 'error';
  if (typeof errVal === 'string') {
    const lower = errVal.trim().toLowerCase();
    if (lower && !['null', 'false', 'none', '0', 'undefined'].includes(lower)) return stripUndefined(errVal);
  } else if (errVal && typeof errVal === 'object' && !Array.isArray(errVal) && Object.keys(errVal).length > 0) {
    return extractCleanVtuError(errVal as Record<string, unknown>) ?? 'error';
  }

  const textKeys = [
    'description',
    'response_description',
    'message',
    'msg',
    'reason',
    'detail',
    'details',
    'error_description',
    'error_message',
    'api_response',
  ];
  for (const k of textKeys) {
    const val = obj[k];
    if (typeof val !== 'string' || !val.trim()) continue;
    const lower = val.toLowerCase();
    if (
      PROVIDER_BALANCE_KEYWORDS.some((kw) => lower.includes(kw)) ||
      lower.includes('purchase failed') ||
      lower.includes('transaction failed') ||
      lower.includes('order failed') ||
      lower.includes('unable to process') ||
      lower.includes('unable to complete')
    ) {
      return stripUndefined(val);
    }
  }

  for (const k of ['data', 'response', 'result', 'gsubz', 'provider_response', 'upstream']) {
    const nested = obj[k];
    if (nested && typeof nested === 'object' && !Array.isArray(nested)) {
      const found = inspectVtuObject(nested as Record<string, unknown>, depth + 1);
      if (found) return found;
    }
  }
  return null;
}

export function detectVtuPurchaseFailure(res: GwResponse): string | null {
  const lowerRaw = (res.rawText ?? '').toLowerCase();
  if (!res.ok) {
    if (res.status === 0) {
      return res.error ?? OFFLINE_MESSAGE;
    }
    const objReason =
      res.data && typeof res.data === 'object' && !Array.isArray(res.data)
        ? extractCleanVtuError(res.data as Record<string, unknown>) ??
          inspectVtuObject(res.data as Record<string, unknown>, 0)
        : null;
    const reason =
      objReason ??
      stripUndefined(res.error) ??
      (PROVIDER_BALANCE_KEYWORDS.some((kw) => lowerRaw.includes(kw)) ? 'insufficient' : null);
    return formatPurchaseFailure(reason);
  }
  if (!res.data || typeof res.data !== 'object' || Array.isArray(res.data)) {
    return 'Purchase failed. Please try again later.';
  }
  const obj = res.data as Record<string, unknown>;
  const detected = inspectVtuObject(obj, 0);
  if (detected) return formatPurchaseFailure(detected);
  if (obj.success !== true) {
    return formatPurchaseFailure(extractCleanVtuError(obj));
  }
  return null;
}

export async function verifyVtuCustomer(
  service: 'electricity_verify' | 'cable_verify',
  serviceId: string,
  customerId: string,
): Promise<{ ok: boolean; customerName?: string; error?: string }> {
  const cleanService = service.trim();
  if (!cleanService) {
    return { ok: false, error: 'Something went wrong, please try again' };
  }
  const res = await gw<Record<string, unknown>>(EDGE_FUNCTIONS.gsubzVtuServices, {
    method: 'POST',
    body: {
      service: cleanService,
      service_id: serviceId.trim().toLowerCase(),
      customer_id: customerId.trim(),
    },
  });
  const failure = detectVtuPurchaseFailure(res);
  if (failure) {
    return { ok: false, error: failure };
  }
  const data = (res.data ?? {}) as Record<string, unknown>;
  const pickName = (obj: unknown): string | undefined => {
    if (!obj || typeof obj !== 'object' || Array.isArray(obj)) return undefined;
    const rec = obj as Record<string, unknown>;
    for (const k of ['customer_name', 'customerName', 'Customer_Name', 'name', 'account_name', 'accountName', 'subscriber_name']) {
      const v = rec[k];
      if (typeof v === 'string') {
        const cleaned = stripUndefined(v);
        if (cleaned && cleaned.toLowerCase() !== 'null') return cleaned;
      }
    }
    return undefined;
  };
  const customerName = pickName(data) ?? pickName(data.data) ?? pickName(data.response) ?? 'Verified Customer';
  return { ok: true, customerName };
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
  if (options.extraHeaders) {
    for (const [k, v] of Object.entries(options.extraHeaders)) {
      if (k && v) headers[k] = v;
    }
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
  identities?: unknown[];
  msg?: string;
  message?: string;
}

export interface GatewayAuthResponse {
  access_token?: string;
  refresh_token?: string;
  user?: GatewayUser;
  id?: string;
  email?: string;
  identities?: unknown[];
  msg?: string;
  message?: string;
}

export interface VirtualAccountResult {
  bankName: string;
  accountNumber: string;
  accountName: string;
  hasExplicitAccountName?: boolean;
  expiresAt?: string;
  errorMessage?: string;
}

export const VA_BANK_NAME_KEYS = [
  'permanent_account_bank',
  'permanentAccountBank',
  'permanent_bank_name',
  'permanentBankName',
  'va_bank_name',
  'vaBankName',
  'virtual_account_bank',
  'virtualAccountBank',
  'bank_name',
  'bankName',
  'account_bank_name',
  'accountBankName',
  'account_bank',
  'accountBank',
  'flw_bank_name',
  'flwBankName',
  'bank',
];

export const VA_ACCOUNT_NAME_KEYS = [
  'permanent_account_name',
  'permanentAccountName',
  'permanent_bank_account_name',
  'permanentBankAccountName',
  'va_account_name',
  'vaAccountName',
  'virtual_account_name',
  'virtualAccountName',
  'bank_account_name',
  'bankAccountName',
  'account_name',
  'accountName',
  'account_holder_name',
  'accountHolderName',
  'permanent_account_holder',
  'permanentAccountHolder',
  'va_account_holder',
  'vaAccountHolder',
  'va_holder_name',
  'vaHolderName',
  'holder_name',
  'holderName',
  'account_title',
  'accountTitle',
  'beneficiary_name',
  'beneficiaryName',
  'flw_account_name',
  'flwAccountName',
  'acct_name',
  'acctName',
  'nuban_name',
  'nubanName',
  'account_owner',
  'accountOwner',
  'owner_name',
  'ownerName',
  'customer_name',
  'customerName',
  'va_name',
  'vaName',
];

const VA_NESTED_CONTAINER_KEYS = [
  'data',
  'account',
  'virtual_account',
  'virtualAccount',
  'permanent_account',
  'permanentAccount',
  'va_details',
  'vaDetails',
  'va_data',
  'vaData',
  'va_meta',
  'vaMeta',
  'account_meta',
  'accountMeta',
  'meta',
  'metadata',
  'raw_response',
  'rawResponse',
  'provider_response',
  'providerResponse',
  'flw_response',
  'flwResponse',
  'flw_data',
  'flwData',
  'payload',
  'result',
  'response',
];

export function extractNestedVaField(
  root: Record<string, unknown>,
  keys: string[],
  depth = 0,
): string | undefined {
  if (depth > 3) return undefined;
  const lowerEntries = new Map<string, unknown>();
  for (const [k, v] of Object.entries(root)) {
    lowerEntries.set(k.toLowerCase(), v);
  }
  for (const key of keys) {
    const raw = Object.prototype.hasOwnProperty.call(root, key)
      ? root[key]
      : lowerEntries.get(key.toLowerCase());
    if (typeof raw === 'string') {
      const trimmed = raw.trim();
      if (trimmed && trimmed.toLowerCase() !== 'null' && !trimmed.startsWith('{') && !trimmed.startsWith('[')) {
        return trimmed;
      }
    } else if (typeof raw === 'number' && Number.isFinite(raw)) {
      return String(raw);
    }
  }
  for (const containerKey of VA_NESTED_CONTAINER_KEYS) {
    const raw = Object.prototype.hasOwnProperty.call(root, containerKey)
      ? root[containerKey]
      : lowerEntries.get(containerKey.toLowerCase());
    let obj: Record<string, unknown> | undefined;
    if (raw && typeof raw === 'object' && !Array.isArray(raw)) {
      obj = raw as Record<string, unknown>;
    } else if (typeof raw === 'string' && raw.trim().startsWith('{')) {
      try {
        const parsed = JSON.parse(raw);
        if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
          obj = parsed as Record<string, unknown>;
        }
      } catch {
        obj = undefined;
      }
    }
    if (obj) {
      const found = extractNestedVaField(obj, keys, depth + 1);
      if (found) return found;
    }
  }
  return undefined;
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
      hasExplicitAccountName: false,
      errorMessage: 'Empty or invalid response from server.',
    };
  }
  const root = Array.isArray(rawData) ? (rawData[0] as Record<string, unknown> | undefined) : (rawData as Record<string, unknown>);
  if (!root || typeof root !== 'object') {
    return {
      bankName: '',
      accountNumber: '',
      accountName: fallbackName,
      hasExplicitAccountName: false,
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
    return {
      bankName: '',
      accountNumber: '',
      accountName: fallbackName,
      hasExplicitAccountName: false,
      errorMessage: explicitErr,
    };
  }

  const candidates: Record<string, unknown>[] = [root];
  for (const key of VA_NESTED_CONTAINER_KEYS) {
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

  const accountNumber =
    extractNestedVaField(root, ['account_number', 'accountNumber', 'nuban', 'virtual_account_number', 'virtualAccountNumber']) ?? '';
  const bankName = isDynamic
    ? 'Flutterwave MFB'
    : (extractNestedVaField(root, VA_BANK_NAME_KEYS) ?? 'Dedicated Virtual Account');
  const explicitAccountName = isDynamic
    ? undefined
    : extractNestedVaField(root, VA_ACCOUNT_NAME_KEYS);
  const accountName = isDynamic ? 'Wallet topup' : (explicitAccountName ?? fallbackName);
  const expiresAt = pick('expires_at', 'expiresAt', 'account_expiration_datetime', 'expiry_date', 'expiryDate', 'expiration');
  const errorMessage = accountNumber
    ? undefined
    : pick('message', 'msg', 'detail', 'response_message') ?? 'The server did not return an account number.';

  return {
    bankName,
    accountNumber,
    accountName,
    hasExplicitAccountName: Boolean(explicitAccountName),
    expiresAt,
    errorMessage,
  };
}

export interface ApiKeyInfo {
  keyPrefix: string;
  last4: string;
  isActive: boolean;
  lastUsedAt: string | null;
  lastRotatedAt: string | null;
}

export type RevealApiKeyResult =
  | { status: 'success'; apiKey: string }
  | { status: 'unavailable'; message: string }
  | { status: 'none' };

export async function getMyApiKeyInfo(): Promise<{
  ok: boolean;
  info: ApiKeyInfo | null;
  error: string | null;
}> {
  const res = await gw<unknown>('/rest/v1/rpc/get_my_api_key_info', {
    method: 'POST',
    body: {},
  });
  if (!res.ok) {
    return {
      ok: false,
      info: null,
      error: res.error ?? 'Could not load API key status.',
    };
  }
  const row = Array.isArray(res.data)
    ? (res.data[0] as Record<string, unknown> | undefined)
    : res.data && typeof res.data === 'object'
      ? (res.data as Record<string, unknown>)
      : undefined;
  if (!row) return { ok: true, info: null, error: null };
  const keyPrefix = typeof row.key_prefix === 'string' ? row.key_prefix.trim() : '';
  const last4 = typeof row.last4 === 'string' ? row.last4.trim() : '';
  if (!keyPrefix && !last4) return { ok: true, info: null, error: null };
  const isActive = typeof row.is_active === 'boolean' ? row.is_active : true;
  const pickDate = (...keys: string[]): string | null => {
    for (const k of keys) {
      const v = row[k];
      if (typeof v === 'string' && v.trim() && v.trim().toLowerCase() !== 'null') {
        return v.trim();
      }
    }
    return null;
  };
  return {
    ok: true,
    info: {
      keyPrefix,
      last4,
      isActive,
      lastUsedAt: pickDate('last_used_at', 'last_used'),
      lastRotatedAt: pickDate('last_rotated_at', 'rotated_at', 'updated_at', 'created_at'),
    },
    error: null,
  };
}

export async function revealApiKey(): Promise<{
  ok: boolean;
  result: RevealApiKeyResult | null;
  error: string | null;
}> {
  const res = await gw<unknown>(EDGE_FUNCTIONS.generateApiKey, {
    method: 'POST',
    body: { action: 'reveal' },
  });
  if (!res.ok) {
    return {
      ok: false,
      result: null,
      error: res.error ?? 'Could not load API key.',
    };
  }
  const obj =
    res.data && typeof res.data === 'object' && !Array.isArray(res.data)
      ? (res.data as Record<string, unknown>)
      : null;
  const status = typeof obj?.status === 'string' ? obj.status.trim().toLowerCase() : '';
  if (status === 'success') {
    const key =
      (typeof obj?.api_key === 'string' && obj.api_key.trim()) ||
      parseApiKeyResponse(res.data, res.rawText);
    if (!key) {
      return {
        ok: false,
        result: null,
        error: 'Server did not return an API key. Please try again.',
      };
    }
    return { ok: true, result: { status: 'success', apiKey: key }, error: null };
  }
  if (status === 'unavailable') {
    const message =
      typeof obj?.message === 'string' && obj.message.trim()
        ? obj.message.trim()
        : 'Tap Regenerate Key once to enable viewing your full key.';
    return { ok: true, result: { status: 'unavailable', message }, error: null };
  }
  if (status === 'none') {
    return { ok: true, result: { status: 'none' }, error: null };
  }
  const fallbackKey = parseApiKeyResponse(res.data, res.rawText);
  if (fallbackKey) {
    return { ok: true, result: { status: 'success', apiKey: fallbackKey }, error: null };
  }
  return {
    ok: true,
    result: {
      status: 'unavailable',
      message: 'Tap Regenerate Key once to enable viewing your full key.',
    },
    error: null,
  };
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
  const match = rawText.match(/(DrData|drd|sk|pk)_[a-zA-Z0-9_-]{8,}/);
  return match ? match[0] : null;
}

export const AVATARS_BUCKET = 'avatars';
export const AVATAR_MAX_BYTES = 20 * 1024 * 1024; // 20 MB (20,971,520 bytes)
const AVATAR_MAX_EDGE_PX = 1024;
const AVATAR_COMPRESS_QUALITY = 0.85;
const PUBLIC_STORAGE_BASE = 'https://ogqvphevsfqquevqzvga.supabase.co/storage/v1/object/public';

export interface AvatarUploadSpec {
  ext: 'jpg' | 'png' | 'webp';
  contentType: 'image/jpeg' | 'image/png' | 'image/webp';
}

function detectImageTypeFromMagic(bytes: Uint8Array): AvatarUploadSpec | null {
  if (bytes.length >= 3 && bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff) {
    return { ext: 'jpg', contentType: 'image/jpeg' };
  }
  if (
    bytes.length >= 8 &&
    bytes[0] === 0x89 &&
    bytes[1] === 0x50 &&
    bytes[2] === 0x4e &&
    bytes[3] === 0x47 &&
    bytes[4] === 0x0d &&
    bytes[5] === 0x0a &&
    bytes[6] === 0x1a &&
    bytes[7] === 0x0a
  ) {
    return { ext: 'png', contentType: 'image/png' };
  }
  if (
    bytes.length >= 12 &&
    bytes[0] === 0x52 && // R
    bytes[1] === 0x49 && // I
    bytes[2] === 0x46 && // F
    bytes[3] === 0x46 && // F
    bytes[8] === 0x57 && // W
    bytes[9] === 0x45 && // E
    bytes[10] === 0x42 && // B
    bytes[11] === 0x50 // P
  ) {
    return { ext: 'webp', contentType: 'image/webp' };
  }
  return null;
}

export async function validateAvatarFile(
  file: File,
): Promise<{ ok: true; spec: AvatarUploadSpec; bytes: Uint8Array } | { ok: false; error: string }> {
  const mime = (file.type || '').trim().toLowerCase();
  if (mime && !['image/jpeg', 'image/jpg', 'image/png', 'image/webp'].includes(mime)) {
    return { ok: false, error: 'Please choose a JPG, PNG, or WEBP image.' };
  }
  if (file.size <= 0) {
    return { ok: false, error: 'Could not read the selected image. Please try another file.' };
  }
  if (file.size > AVATAR_MAX_BYTES) {
    return { ok: false, error: 'Please choose a photo under 20 MB.' };
  }
  const bytes = new Uint8Array(await file.arrayBuffer());
  const spec = detectImageTypeFromMagic(bytes);
  if (!spec) {
    return { ok: false, error: 'Please choose a JPG, PNG, or WEBP image.' };
  }
  return { ok: true, spec, bytes };
}

export async function saveAvatarUrl(
  userId: string,
  url: string | null,
): Promise<{ ok: boolean; error: string | null }> {
  if (!userId) return { ok: false, error: 'Please sign in to update your profile picture.' };
  const res = await gw<Array<{ id?: string; avatar_url?: string | null }>>('/rest/v1/profiles', {
    method: 'PATCH',
    query: { id: `eq.${userId}` },
    prefer: 'return=representation',
    body: { avatar_url: url },
  });
  if (!res.ok) {
    return { ok: false, error: res.error ?? 'Could not save profile picture.' };
  }
  if (Array.isArray(res.data) && res.data.length === 0) {
    return { ok: false, error: 'Profile record could not be updated. Please contact support.' };
  }
  return { ok: true, error: null };
}

async function resizeAvatarIfNeeded(bytes: Uint8Array, spec: AvatarUploadSpec): Promise<Blob> {
  const originalBlob = new Blob([bytes as BlobPart], { type: spec.contentType });
  if (typeof document === 'undefined') {
    return originalBlob;
  }

  let bitmap: ImageBitmap | null = null;
  let objectUrl: string | null = null;
  let img: HTMLImageElement | null = null;

  try {
    let width = 0;
    let height = 0;
    if (typeof createImageBitmap === 'function') {
      bitmap = await createImageBitmap(originalBlob);
      width = bitmap.width;
      height = bitmap.height;
    } else {
      objectUrl = URL.createObjectURL(originalBlob);
      img = await new Promise<HTMLImageElement>((resolve, reject) => {
        const el = new Image();
        el.onload = () => resolve(el);
        el.onerror = () => reject(new Error('Could not decode image.'));
        el.src = objectUrl!;
      });
      width = img.naturalWidth || img.width;
      height = img.naturalHeight || img.height;
    }

    const maxDim = Math.max(width, height);
    if (maxDim <= 0 || maxDim <= AVATAR_MAX_EDGE_PX) {
      return originalBlob;
    }

    const scale = AVATAR_MAX_EDGE_PX / maxDim;
    const targetW = Math.max(1, Math.round(width * scale));
    const targetH = Math.max(1, Math.round(height * scale));
    const canvas = document.createElement('canvas');
    canvas.width = targetW;
    canvas.height = targetH;
    const ctx = canvas.getContext('2d');
    if (!ctx) return originalBlob;

    ctx.imageSmoothingEnabled = true;
    ctx.imageSmoothingQuality = 'high';
    if (bitmap) {
      ctx.drawImage(bitmap, 0, 0, targetW, targetH);
    } else if (img) {
      ctx.drawImage(img, 0, 0, targetW, targetH);
    }

    const quality = spec.ext === 'png' ? undefined : AVATAR_COMPRESS_QUALITY;
    const encoded = await new Promise<Blob | null>((resolve) => {
      canvas.toBlob((blob) => resolve(blob), spec.contentType, quality);
    });
    if (!encoded || encoded.size <= 0 || encoded.type !== spec.contentType) {
      return originalBlob;
    }
    return encoded;
  } catch {
    return originalBlob;
  } finally {
    bitmap?.close();
    if (objectUrl) URL.revokeObjectURL(objectUrl);
  }
}

export async function uploadAvatar(
  userId: string,
  file: File,
): Promise<{ ok: true; url: string } | { ok: false; error: string }> {
  if (!userId) return { ok: false, error: 'Please sign in to upload a profile picture.' };
  if (isOffline()) return { ok: false, error: OFFLINE_MESSAGE };

  const validation = await validateAvatarFile(file);
  if (!validation.ok) return validation;

  const { spec, bytes } = validation;
  const uploadBlob = await resizeAvatarIfNeeded(bytes, spec);
  if (uploadBlob.size > AVATAR_MAX_BYTES) {
    return { ok: false, error: 'Please choose a photo under 20 MB.' };
  }
  const objectPath = `${userId}/avatar.${spec.ext}`;
  const uploadRes = await gw(`/storage/v1/object/${AVATARS_BUCKET}/${objectPath}`, {
    method: 'POST',
    rawBody: uploadBlob,
    contentType: spec.contentType,
    extraHeaders: { 'x-upsert': 'true' },
  });
  if (!uploadRes.ok) {
    return {
      ok: false,
      error: uploadRes.error ?? 'Could not upload your profile picture. Please try again.',
    };
  }

  const versionedUrl = `${PUBLIC_STORAGE_BASE}/${AVATARS_BUCKET}/${objectPath}?v=${Date.now()}`;
  const saveRes = await saveAvatarUrl(userId, versionedUrl);
  if (!saveRes.ok) {
    return { ok: false, error: saveRes.error ?? 'Could not save your profile picture.' };
  }
  return { ok: true, url: versionedUrl };
}

export async function removeAvatar(userId: string): Promise<{ ok: boolean; error: string | null }> {
  if (!userId) return { ok: false, error: 'Please sign in to remove your profile picture.' };
  if (isOffline()) return { ok: false, error: OFFLINE_MESSAGE };

  const saveRes = await saveAvatarUrl(userId, null);
  if (!saveRes.ok) return saveRes;

  // Best-effort cleanup of stored files across allowed extensions.
  await Promise.allSettled(
    (['jpg', 'png', 'webp'] as const).map((ext) =>
      gw(`/storage/v1/object/${AVATARS_BUCKET}/${userId}/avatar.${ext}`, { method: 'DELETE' }),
    ),
  );
  return { ok: true, error: null };
}

export const EMAIL_ALREADY_REGISTERED_MSG = 'Email address is already registered';
export const EMAIL_NOT_REGISTERED_MSG = 'Email address is not registered';

export function isAlreadyRegisteredError(rawText: string): boolean {
  const lower = rawText.toLowerCase();
  return (
    lower.includes('already registered') ||
    lower.includes('already been registered') ||
    lower.includes('already exists') ||
    lower.includes('email_exists') ||
    lower.includes('user_already_exists') ||
    lower.includes('duplicate')
  );
}

export function isNotRegisteredError(rawText: string): boolean {
  const lower = rawText.toLowerCase();
  return (
    lower.includes('not registered') ||
    lower.includes('user not found') ||
    lower.includes('user_not_found') ||
    lower.includes('does not exist') ||
    lower.includes('no user') ||
    lower.includes('email not found')
  );
}

/**
 * Checks whether an email already exists via optional public.check_email_registered RPC.
 * Returns true/false when the RPC is available, or null if unavailable.
 */
export async function checkEmailRegistered(email: string): Promise<boolean | null> {
  const cleanEmail = email.trim().toLowerCase();
  if (!cleanEmail) return null;
  const res = await gw<boolean>('/rest/v1/rpc/check_email_registered', {
    method: 'POST',
    body: { email_input: cleanEmail },
    accessToken: '',
    skipRefresh: true,
  });
  if (!res.ok) return null;
  return typeof res.data === 'boolean' ? res.data : null;
}

// --- Cross-platform salted Transaction PIN hashing (matches Android PinHasher) ---
// Format: sha256$<32-hex-salt>$<64-hex-sha256(salt:pin)>

async function sha256Hex(input: string): Promise<string> {
  const data = new TextEncoder().encode(input);
  const hashBuffer = await crypto.subtle.digest('SHA-256', data);
  const bytes = new Uint8Array(hashBuffer);
  return Array.from(bytes)
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

function constantTimeEquals(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

export async function hashTransactionPin(pin: string): Promise<string> {
  const saltBytes = new Uint8Array(16);
  crypto.getRandomValues(saltBytes);
  const saltHex = Array.from(saltBytes)
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
  const digestHex = await sha256Hex(`${saltHex}:${pin}`);
  return `sha256$${saltHex}$${digestHex}`;
}

export async function verifyTransactionPinHash(
  pin: string,
  storedHash: string | null | undefined,
): Promise<boolean> {
  if (!/^\d{4}$/.test(pin)) return false;
  const trimmed = (storedHash ?? '').trim();
  if (!trimmed) return false;

  if (trimmed.startsWith('sha256$')) {
    const parts = trimmed.split('$');
    if (parts.length !== 3 || !parts[1] || !parts[2]) return false;
    const actual = (await sha256Hex(`${parts[1]}:${pin}`)).toLowerCase();
    return constantTimeEquals(actual, parts[2].toLowerCase());
  }
  // Support legacy "<salt>:<64-hex-sha256>" format if already present in DB
  const colonIdx = trimmed.indexOf(':');
  if (colonIdx > 0 && trimmed.length - colonIdx - 1 === 64) {
    const salt = trimmed.slice(0, colonIdx);
    const expected = trimmed.slice(colonIdx + 1).toLowerCase();
    const actual = (await sha256Hex(`${salt}:${pin}`)).toLowerCase();
    return constantTimeEquals(actual, expected);
  }
  return false;
}

export async function saveTransactionPinHash(
  userId: string,
  hashedPin: string,
): Promise<{ ok: boolean; error: string | null }> {
  if (!userId) return { ok: false, error: 'Please sign in to save your transaction PIN.' };
  const res = await gw<Array<{ id?: string; transaction_pin?: string | null }>>('/rest/v1/users', {
    method: 'PATCH',
    query: { id: `eq.${userId}` },
    prefer: 'return=representation',
    body: { transaction_pin: hashedPin },
  });
  if (!res.ok) {
    return { ok: false, error: res.error ?? 'Could not save transaction PIN. Please try again.' };
  }
  if (!Array.isArray(res.data) || res.data.length === 0 || !res.data[0]?.transaction_pin?.trim()) {
    return {
      ok: false,
      error: 'Transaction PIN was not saved by the server. Please verify your session and try again.',
    };
  }
  return { ok: true, error: null };
}

// --- Read-only defensive parser for public.users.transaction_history (max 200) ---

const KNOWN_TX_KEYS = new Set([
  'id',
  'order_id',
  'orderid',
  'reference',
  'ref',
  'request_id',
  'service_type',
  'servicetype',
  'type',
  'category',
  'provider',
  'network',
  'service_id',
  'serviceid',
  'service',
  'recipient',
  'phone',
  'meter_number',
  'smartcard',
  'target',
  'account_number',
  'amount',
  'price',
  'value',
  'total',
  'cashback',
  'discount',
  'discount_or_cashback',
  'cashback_amount',
  'status',
  'state',
  'token',
  'pin',
  'details',
  'token_or_details',
  'message',
  'description',
  'customer_name',
  'customername',
  'title',
  'plan',
  'plan_name',
  'created_at',
  'createdat',
  'date',
  'timestamp',
]);

function readTxString(obj: Record<string, unknown>, ...keys: string[]): string {
  for (const k of keys) {
    const v = obj[k];
    if (typeof v === 'string' && v.trim() && v.trim().toLowerCase() !== 'null') {
      return v.trim();
    }
    if (typeof v === 'number' && Number.isFinite(v)) {
      return String(v);
    }
  }
  return '';
}

function readTxNumber(obj: Record<string, unknown>, ...keys: string[]): number {
  for (const k of keys) {
    const v = obj[k];
    if (typeof v === 'number' && Number.isFinite(v)) return v;
    if (typeof v === 'string' && v.trim()) {
      const cleaned = v.replace(/[₦,\s]/g, '');
      const parsed = Number(cleaned);
      if (Number.isFinite(parsed)) return parsed;
    }
  }
  return 0;
}

function formatExtraLabel(key: string): string {
  return key
    .replace(/[_-]+/g, ' ')
    .trim()
    .replace(/\b\w/g, (c) => c.toUpperCase());
}

export function normalizeTxServiceType(raw: string): string {
  const v = raw.trim().toUpperCase().replace(/[\s-]+/g, '_');
  if (!v) return '';
  if (v.includes('AIRTIME')) return 'AIRTIME';
  if (v.includes('DATA')) return 'DATA';
  if (v.includes('ELECTRIC') || v.includes('POWER') || v.includes('METER')) return 'ELECTRICITY';
  if (v.includes('CABLE') || v.includes('TV') || v.includes('DSTV') || v.includes('GOTV')) return 'CABLE_TV';
  if (v.includes('EDU') || v.includes('EXAM') || v.includes('WAEC') || v.includes('NECO') || v.includes('JAMB')) {
    return 'EDUCATION';
  }
  if (v.includes('FUND') || v.includes('DEPOSIT') || v.includes('CREDIT') || v.includes('TOPUP') || v.includes('TOP_UP')) {
    return 'WALLET_FUNDING';
  }
  return v;
}

export function parseTransactionHistory(raw: unknown): TransactionRecord[] {
  let arr: unknown = raw;
  if (typeof raw === 'string' && raw.trim()) {
    try {
      arr = JSON.parse(raw);
    } catch {
      return [];
    }
  }
  if (!Array.isArray(arr)) return [];

  const seenKeys = new Set<string>();
  const results: TransactionRecord[] = [];

  for (let i = 0; i < arr.length && results.length < 200; i++) {
    const entry = arr[i];
    if (!entry || typeof entry !== 'object' || Array.isArray(entry)) continue;
    const obj = entry as Record<string, unknown>;

    const orderId = readTxString(obj, 'order_id', 'orderId');
    const reference = readTxString(obj, 'reference', 'ref', 'request_id');
    const rawId = readTxString(obj, 'id');
    const baseKey = orderId || reference || rawId || `tx_${i}`;
    let listKey = baseKey;
    if (seenKeys.has(listKey)) {
      listKey = `${baseKey}_${i}`;
    }
    seenKeys.add(listKey);

    const rawType = readTxString(obj, 'service_type', 'serviceType', 'type', 'category', 'service');
    const serviceType = normalizeTxServiceType(rawType);
    const provider = readTxString(obj, 'provider', 'network', 'service_id', 'serviceId');
    const recipient = readTxString(obj, 'recipient', 'phone', 'meter_number', 'smartcard', 'target', 'account_number');
    const amount = readTxNumber(obj, 'amount', 'price', 'value', 'total');
    const discountOrCashback = readTxNumber(obj, 'discount_or_cashback', 'cashback_amount', 'cashback', 'discount');
    const rawStatus = readTxString(obj, 'status', 'state');
    const status = rawStatus ? rawStatus.toUpperCase() : 'SUCCESS';
    const tokenOrDetails =
      readTxString(obj, 'token_or_details', 'token', 'pin', 'details', 'message', 'description') || undefined;
    const customerName = readTxString(obj, 'customer_name', 'customerName') || undefined;
    const planLabel = readTxString(obj, 'plan_name', 'plan', 'plan_id', 'planId', 'bundle', 'package', 'bouquet', 'product_name');
    const title =
      readTxString(obj, 'title') ||
      [provider, rawType].filter(Boolean).join(' ').trim() ||
      'Transaction';
    const createdAt = readTxString(obj, 'created_at', 'createdAt', 'date', 'timestamp');

    const extraFields: TransactionExtraField[] = [];
    if (planLabel) {
      extraFields.push({ label: 'Plan', value: planLabel });
    }
    for (const [k, v] of Object.entries(obj)) {
      if (KNOWN_TX_KEYS.has(k.toLowerCase())) continue;
      if (planLabel && ['plan_id', 'planid', 'bundle', 'package', 'bouquet', 'product_name'].includes(k.toLowerCase())) continue;
      if (v === null || v === undefined) continue;
      if (typeof v === 'string' && v.trim() && v.trim().toLowerCase() !== 'null') {
        extraFields.push({ label: formatExtraLabel(k), value: v.trim() });
      } else if (typeof v === 'number' || typeof v === 'boolean') {
        extraFields.push({ label: formatExtraLabel(k), value: String(v) });
      }
    }

    results.push({
      id: rawId || listKey,
      orderId: orderId || undefined,
      reference,
      listKey,
      serviceType,
      provider,
      recipient,
      amount,
      discountOrCashback,
      status,
      tokenOrDetails,
      customerName,
      title,
      createdAt,
      extraFields: extraFields.length > 0 ? extraFields : undefined,
    });
  }

  return results;
}



