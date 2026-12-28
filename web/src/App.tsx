import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Bell,
  Building2,
  Camera,
  CheckCircle2,
  Code2,
  Copy,
  Eye,
  EyeOff,
  GraduationCap,
  History,
  Home,
  Lock,
  LogOut,
  Menu,
  Moon,
  Plus,
  Receipt,
  RotateCw,
  Shield,
  Smartphone,
  Sun,
  Trash2,
  Tv,
  Wifi,
  X,
  Zap,
} from 'lucide-react';
import {
  calculateCashbackFloor,
  EMPTY_VTU_CATALOG,
  enrichTransactionWithCatalog,
  enrichTransactionsWithCatalog,
  findAirtimeRate,
  parseVtuPricesRows,
  type LiveVtuCatalog,
  type TransactionRecord,
} from './lib/catalog';
import {
  detectNetworkFromPhone,
  formatNaira,
  isValidNigerianPhone,
  normalizeNigerianPhone,
  SUPPORT_INFO,
} from './lib/phone';
import {
  type ApiKeyInfo,
  checkEmailRegistered,
  clearSessionTokens,
  detectVtuPurchaseFailure,
  EDGE_FUNCTIONS,
  EMAIL_ALREADY_REGISTERED_MSG,
  EMAIL_NOT_REGISTERED_MSG,
  extractNestedVaField,
  getMyApiKeyInfo,
  gw,
  hashTransactionPin,
  isAlreadyRegisteredError,
  isNotRegisteredError,
  revealApiKey,
  OFFLINE_MESSAGE,
  parseApiKeyResponse,
  parseTransactionHistory,
  parseVirtualAccountResponse,
  removeAvatar,
  saveTransactionPinHash,
  setSessionTokens,
  uploadAvatar,
  VA_ACCOUNT_NAME_KEYS,
  VA_BANK_NAME_KEYS,
  verifyTransactionPinHash,
  type GatewayAuthResponse,
  type GatewayUser,
} from './lib/gateway';
import { DrDataLogo, NetworkPill, ProviderBadge } from './components/Badges';
import { CustomerSupportCard, ReceiptModal } from './components/Modals';
import {
  APP_LOCK_BACKGROUND_TIMEOUT_MS,
  APP_LOCK_LOCKOUT_MS,
  APP_LOCK_MAX_ATTEMPTS,
  clearAppLockData,
  clearAppLockLockout,
  readAppLockLockout,
  readAppLockMode,
  WebAppLockScreen,
  writeAppLockLockout,
  writeAppLockMode,
  type WebAppLockMode,
} from './components/AppLockControls';
import {
  ForgotPinContext,
  ForgotPinModal,
  type ForgotPinSecurityState,
} from './components/ForgotPinModal';
import { OtpCodeForm } from './components/OtpCodeForm';
import {
  AirtimeView,
  BillsView,
  DataView,
  DevForumView,
  DynamicAccountView,
  HistoryView,
  SecurityView,
} from './components/ServiceViews';

type Page =
  | 'home'
  | 'airtime'
  | 'data'
  | 'bills'
  | 'dynamic'
  | 'history'
  | 'forum'
  | 'security';

interface UserState {
  id?: string;
  fullName: string;
  email: string;
  phone: string;
  avatarUrl?: string;
  walletBalance: number;
  cashbackBalance: number;
  permAccountNumber: string;
  permBankName: string;
  permAccountName?: string;
  vaStatus?: string;
  ninVerified?: boolean;
  permanentAccountLoaded?: boolean;
}

const hasActivePermanentAccount = (u: UserState | null | undefined): boolean =>
  Boolean(
    u?.permAccountNumber &&
      u.permAccountNumber.trim() !== '' &&
      u.permAccountNumber.trim() !== '—',
  );

const SESSION_MAX_AGE_MS = 30 * 60 * 1000; // 30 minutes
const SESSION_EXPIRED_MSG = 'Your session expired after 30 minutes. Please sign in again.';

export function App() {
  const [darkMode, setDarkMode] = useState(false);
  const [stage, setStage] = useState<'auth' | 'create_pin' | 'enter_pin' | 'app'>('auth');
  const [sessionSignedInAt, setSessionSignedInAt] = useState<number | null>(null);
  const [authMode, setAuthMode] = useState<
    | 'login'
    | 'signin_otp'
    | 'signup'
    | 'signup_otp'
    | 'forgot'
    | 'forgot_otp'
    | 'reset_password'
    | 'change_email'
    | 'change_email_otp'
  >('login');
  const [page, setPage] = useState<Page>('home');
  const [billsTab, setBillsTab] = useState<'electricity' | 'cable' | 'education'>('electricity');
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [balanceHidden, setBalanceHidden] = useState(false);
  const [locked, setLocked] = useState(false);
  const [appLockMode, setAppLockMode] = useState<WebAppLockMode>('off');
  const [appLockFailedAttempts, setAppLockFailedAttempts] = useState(0);
  const [appLockLockedUntilMs, setAppLockLockedUntilMs] = useState(0);
  const [appLockError, setAppLockError] = useState<string | null>(null);
  const [appLockInfo, setAppLockInfo] = useState<string | null>(null);
  const hiddenAtRef = React.useRef<number>(0);

  // Auth & OTP form fields
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [newResetPassword, setNewResetPassword] = useState('');
  const [confirmResetPassword, setConfirmResetPassword] = useState('');
  const [otpEmail, setOtpEmail] = useState('');
  const [otpNonce, setOtpNonce] = useState(0);
  const [otpLoading, setOtpLoading] = useState(false);
  const [otpError, setOtpError] = useState<string | null>(null);
  const [authEmailError, setAuthEmailError] = useState<string | null>(null);
  const [otpInfo, setOtpInfo] = useState<string | null>(null);
  const [recoveryAccessToken, setRecoveryAccessToken] = useState<string | null>(null);
  const [recoveryRefreshToken, setRecoveryRefreshToken] = useState<string | null>(null);
  const [newChangeEmail, setNewChangeEmail] = useState('');
  const [changeEmailToken, setChangeEmailToken] = useState<string | null>(null);
  const [changeEmailOldVerified, setChangeEmailOldVerified] = useState(false);
  const [changeEmailNewVerified, setChangeEmailNewVerified] = useState(false);
  const [changeEmailOldCode, setChangeEmailOldCode] = useState('');
  const [changeEmailNewCode, setChangeEmailNewCode] = useState('');
  const [changeEmailCountdown, setChangeEmailCountdown] = useState(0);
  const [pendingSignIn, setPendingSignIn] = useState<{
    accessToken: string;
    refreshToken: string | null;
    user?: GatewayUser;
    email: string;
    name?: string;
    phone?: string;
  } | null>(null);
  const [authLoading, setAuthLoading] = useState(false);
  const [transactionPinHash, setTransactionPinHash] = useState('');
  const [pinBusy, setPinBusy] = useState(false);
  const [pinError, setPinError] = useState<string | null>(null);
  const [entryPin, setEntryPin] = useState('');
  const [newPin, setNewPin] = useState('');
  const [confirmPin, setConfirmPin] = useState('');

  const [user, setUser] = useState<UserState | null>(null);
  const [transactions, setTransactions] = useState<TransactionRecord[]>([]);
  const [isLoadingHistory, setIsLoadingHistory] = useState(false);
  const [historyError, setHistoryError] = useState<string | null>(null);
  const [isRefreshingWallet, setIsRefreshingWallet] = useState(false);
  const [walletToast, setWalletToast] = useState<string | null>(null);
  const walletToastTimerRef = React.useRef<number | null>(null);
  const [vtuCatalog, setVtuCatalog] = useState<LiveVtuCatalog>(EMPTY_VTU_CATALOG);
  const [isLoadingPrices, setIsLoadingPrices] = useState(false);
  const [priceError, setPriceError] = useState<string | null>(null);
  const [dynamicAccount, setDynamicAccount] = useState<{
    bank: string;
    number: string;
    name: string;
    expires: string;
  } | null>(null);
  const [isCreatingPermanent, setIsCreatingPermanent] = useState(false);
  const [permanentError, setPermanentError] = useState<string | null>(null);
  const [isCreatingDynamic, setIsCreatingDynamic] = useState(false);
  const [dynamicError, setDynamicError] = useState<string | null>(null);
  const [isUploadingAvatar, setIsUploadingAvatar] = useState(false);
  const [avatarError, setAvatarError] = useState<string | null>(null);
  const [apiKeyInfo, setApiKeyInfo] = useState<ApiKeyInfo | null>(null);
  const [isLoadingApiKeyInfo, setIsLoadingApiKeyInfo] = useState(false);
  const [isGeneratingApiKey, setIsGeneratingApiKey] = useState(false);
  const [apiKeyError, setApiKeyError] = useState<string | null>(null);
  const [webhookUrl, setWebhookUrl] = useState('');
  const [dailyCalls, setDailyCalls] = useState(0);
  const [activeReceipt, setActiveReceipt] = useState<TransactionRecord | null>(null);
  const [isPurchasingVtu, setIsPurchasingVtu] = useState(false);
  const [headerAvatarFailed, setHeaderAvatarFailed] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  useEffect(() => {
    document.documentElement.classList.toggle('dark', darkMode);
  }, [darkMode]);

  useEffect(() => {
    setHeaderAvatarFailed(false);
  }, [user?.avatarUrl]);

  useEffect(() => {
    if (changeEmailCountdown <= 0) return;
    const id = window.setTimeout(() => setChangeEmailCountdown((s) => Math.max(0, s - 1)), 1000);
    return () => window.clearTimeout(id);
  }, [changeEmailCountdown]);

  const signOutTempEmailChangeToken = useCallback((token: string | null) => {
    if (!token) return;
    void gw('/auth/v1/logout', {
      method: 'POST',
      query: { scope: 'local' },
      accessToken: token,
      skipRefresh: true,
    }).catch(() => undefined);
  }, []);

  useEffect(() => {
    if (stage === 'auth' || sessionSignedInAt === null) return;

    const expireToSignIn = () => {
      void gw('/auth/v1/logout', { method: 'POST', skipRefresh: true }).catch(() => undefined);
      clearSessionTokens();
      setSessionSignedInAt(null);
      setRecoveryAccessToken(null);
      setRecoveryRefreshToken(null);
      setPendingSignIn(null);
      setChangeEmailToken((prev) => {
        if (prev) {
          void gw('/auth/v1/logout', {
            method: 'POST',
            query: { scope: 'local' },
            accessToken: prev,
            skipRefresh: true,
          }).catch(() => undefined);
        }
        return null;
      });
      setChangeEmailOldVerified(false);
      setChangeEmailNewVerified(false);
      setChangeEmailOldCode('');
      setChangeEmailNewCode('');
      setChangeEmailCountdown(0);
      setTransactionPinHash('');
      setTransactions([]);
      setHistoryError(null);
      setPinError(null);
      setLocked(false);
      setAppLockError(null);
      setAppLockInfo(null);
      hiddenAtRef.current = 0;
      setDrawerOpen(false);
      setActiveReceipt(null);
      setUser(null);
      setAuthMode('login');
      setStage('auth');
      setToast(SESSION_EXPIRED_MSG);
    };

    const elapsed = Math.max(0, Date.now() - sessionSignedInAt);
    const remaining = SESSION_MAX_AGE_MS - elapsed;
    if (remaining <= 0) {
      expireToSignIn();
      return;
    }

    const timer = window.setTimeout(expireToSignIn, remaining);
    const checkNow = () => {
      if (Date.now() - sessionSignedInAt >= SESSION_MAX_AGE_MS) {
        expireToSignIn();
      }
    };
    window.addEventListener('focus', checkNow);
    document.addEventListener('visibilitychange', checkNow);
    return () => {
      window.clearTimeout(timer);
      window.removeEventListener('focus', checkNow);
      document.removeEventListener('visibilitychange', checkNow);
    };
  }, [stage, sessionSignedInAt]);

  // Lock web app after 30 seconds in a background/hidden tab when App Lock is set to PIN.
  useEffect(() => {
    if (stage !== 'app' || appLockMode !== 'pin' || !transactionPinHash) {
      hiddenAtRef.current = 0;
      return;
    }
    const onVisibilityChange = () => {
      if (document.hidden) {
        if (!locked) hiddenAtRef.current = Date.now();
      } else {
        const hiddenAt = hiddenAtRef.current;
        hiddenAtRef.current = 0;
        if (!locked && hiddenAt > 0 && Date.now() - hiddenAt >= APP_LOCK_BACKGROUND_TIMEOUT_MS) {
          setAppLockError(null);
          setAppLockInfo(null);
          setLocked(true);
        }
      }
    };
    document.addEventListener('visibilitychange', onVisibilityChange);
    return () => document.removeEventListener('visibilitychange', onVisibilityChange);
  }, [stage, appLockMode, transactionPinHash, locked]);

  const verifyAppLockPin = useCallback(
    async (pin: string): Promise<boolean> => {
      const uid = user?.id;
      const now = Date.now();
      let attempts = appLockFailedAttempts;
      let lockedUntil = appLockLockedUntilMs;
      if (lockedUntil > 0 && now >= lockedUntil) {
        attempts = 0;
        lockedUntil = 0;
        clearAppLockLockout(uid);
        setAppLockFailedAttempts(0);
        setAppLockLockedUntilMs(0);
      }
      if (lockedUntil > now) {
        setAppLockError(null);
        return false;
      }
      const ok = await verifyTransactionPinHash(pin, transactionPinHash);
      if (ok) {
        clearAppLockLockout(uid);
        setAppLockFailedAttempts(0);
        setAppLockLockedUntilMs(0);
        setAppLockError(null);
        return true;
      }
      const nextAttempts = attempts + 1;
      if (nextAttempts >= APP_LOCK_MAX_ATTEMPTS) {
        const nextLockedUntil = now + APP_LOCK_LOCKOUT_MS;
        writeAppLockLockout(uid, { failedAttempts: nextAttempts, lockedUntilMs: nextLockedUntil });
        setAppLockFailedAttempts(nextAttempts);
        setAppLockLockedUntilMs(nextLockedUntil);
        setAppLockError(null);
        setAppLockInfo(null);
      } else {
        const remaining = APP_LOCK_MAX_ATTEMPTS - nextAttempts;
        writeAppLockLockout(uid, { failedAttempts: nextAttempts, lockedUntilMs: 0 });
        setAppLockFailedAttempts(nextAttempts);
        setAppLockLockedUntilMs(0);
        setAppLockError(`Incorrect PIN. ${remaining} attempt${remaining === 1 ? '' : 's'} remaining.`);
        setAppLockInfo(null);
      }
      return false;
    },
    [user?.id, appLockFailedAttempts, appLockLockedUntilMs, transactionPinHash],
  );

  const handleLockAppNow = useCallback(() => {
    if (appLockMode === 'off') {
      setToast('Turn on App Lock first');
      return;
    }
    if (!transactionPinHash) {
      setToast('Create a 4-digit PIN first to lock the app.');
      return;
    }
    hiddenAtRef.current = 0;
    setAppLockError(null);
    setAppLockInfo(null);
    setLocked(true);
  }, [appLockMode, transactionPinHash]);

  const refreshHistoryFromDatabase = useCallback(async (userId: string) => {
    setIsLoadingHistory(true);
    setHistoryError(null);
    const res = await gw<Array<{ transaction_history?: unknown }>>('/rest/v1/users', {
      query: { select: 'transaction_history', id: `eq.${userId}` },
    });
    if (!res.ok) {
      setIsLoadingHistory(false);
      setHistoryError(res.error ?? 'Could not load transaction history. Please retry.');
      return;
    }
    const row = Array.isArray(res.data) && res.data.length > 0 ? res.data[0] : undefined;
    setTransactions(row ? parseTransactionHistory(row.transaction_history) : []);
    setIsLoadingHistory(false);
    setHistoryError(null);
  }, []);

  const refreshUserFromDatabase = useCallback(async (userId: string): Promise<{ ok: boolean; pinHash: string }> => {
    const [authUserRes, profileRes, userRes] = await Promise.all([
      gw<GatewayUser>('/auth/v1/user', { method: 'GET' }),
      gw<Array<Record<string, unknown>>>('/rest/v1/profiles', {
        query: { select: '*', id: `eq.${userId}` },
      }),
      gw<Array<Record<string, unknown>>>('/rest/v1/users', {
        query: { select: '*', id: `eq.${userId}` },
      }),
    ]);

    const authEmail =
      authUserRes.ok && typeof authUserRes.data?.email === 'string' && authUserRes.data.email.trim()
        ? authUserRes.data.email.trim()
        : undefined;

    const strField = (row: Record<string, unknown>, ...keys: string[]): string | undefined => {
      for (const k of keys) {
        const v = row[k];
        if (typeof v === 'string' && v.trim().length > 0) return v.trim();
      }
      return undefined;
    };

    const pRow =
      profileRes.ok && Array.isArray(profileRes.data) && profileRes.data.length > 0
        ? profileRes.data[0]
        : undefined;
    const avatarUrl = pRow ? strField(pRow, 'avatar_url') : undefined;
    const profileBank = pRow ? extractNestedVaField(pRow, VA_BANK_NAME_KEYS) : undefined;
    const profileAcctName = pRow ? extractNestedVaField(pRow, VA_ACCOUNT_NAME_KEYS) : undefined;

    const uRow =
      userRes.ok && Array.isArray(userRes.data) && userRes.data.length > 0
        ? userRes.data[0]
        : undefined;

    const cachedPermNameKey = (acctNum: string) => `drdata_perm_acct_name_${userId}_${acctNum}`;
    const readCachedPermName = (acctNum: string): string | undefined => {
      try {
        const v = localStorage.getItem(cachedPermNameKey(acctNum))?.trim();
        return v && v.toLowerCase() !== 'null' ? v : undefined;
      } catch {
        return undefined;
      }
    };
    const saveCachedPermName = (acctNum: string, acctName: string) => {
      try {
        if (acctNum.trim() && acctName.trim()) {
          localStorage.setItem(cachedPermNameKey(acctNum.trim()), acctName.trim());
        }
      } catch {
        // Ignore storage quota/privacy mode failures
      }
    };

    const remotePinHash = uRow ? strField(uRow, 'transaction_pin') ?? '' : '';
    if (userRes.ok) {
      setTransactionPinHash(remotePinHash);
      setTransactions(uRow ? parseTransactionHistory(uRow.transaction_history) : []);
      setHistoryError(null);
    }

    setUser((prev) => {
      if (!prev || prev.id !== userId) return prev;
      const next: UserState = {
        ...prev,
        email: authEmail || prev.email,
        avatarUrl: profileRes.ok ? avatarUrl : prev.avatarUrl,
        permanentAccountLoaded: userRes.ok ? true : prev.permanentAccountLoaded,
      };
      if (uRow) {
        const acct = strField(uRow, 'permanent_account_number');
        const cleanAcct = acct && acct !== '—' ? acct : '';
        const bank = extractNestedVaField(uRow, VA_BANK_NAME_KEYS) || profileBank || '';
        const acctName =
          extractNestedVaField(uRow, VA_ACCOUNT_NAME_KEYS) ||
          profileAcctName ||
          (cleanAcct ? readCachedPermName(cleanAcct) : undefined);
        if (cleanAcct && acctName) saveCachedPermName(cleanAcct, acctName);
        const vaStatus = strField(uRow, 'va_status');
        const wb = Number(uRow.wallet_balance);
        const cb = Number(uRow.cashback_balance);
        next.permAccountNumber = cleanAcct;
        next.permBankName = bank;
        next.permAccountName = acctName;
        next.vaStatus = vaStatus;
        next.ninVerified =
          uRow.nin_verified === true || String(uRow.nin_verified ?? '').toLowerCase() === 'true';
        if (Number.isFinite(wb)) next.walletBalance = wb;
        if (Number.isFinite(cb)) next.cashbackBalance = cb;
      } else if (userRes.ok) {
        next.permAccountNumber = '';
        next.permBankName = '';
        next.permAccountName = undefined;
        next.vaStatus = undefined;
        next.ninVerified = false;
      }
      return next;
    });

    if (uRow) {
      const acct = strField(uRow, 'permanent_account_number');
      if (acct && acct !== '—') {
        const vaRes = await gw<Array<Record<string, unknown>>>(
          '/rest/v1/virtual_accounts',
          { query: { select: '*', user_id: `eq.${userId}` } },
        );
        let rows = vaRes.ok && Array.isArray(vaRes.data) ? vaRes.data : [];
        if (rows.length === 0) {
          const byAcctRes = await gw<Array<Record<string, unknown>>>(
            '/rest/v1/virtual_accounts',
            { query: { select: '*', account_number: `eq.${acct}` } },
          );
          rows = byAcctRes.ok && Array.isArray(byAcctRes.data) ? byAcctRes.data : [];
        }
        const acctNumKeys = [
          'account_number',
          'accountNumber',
          'permanent_account_number',
          'permanentAccountNumber',
          'virtual_account_number',
          'virtualAccountNumber',
          'nuban',
        ];
        const permRow =
          rows.find((a) => extractNestedVaField(a, acctNumKeys) === acct) ??
          rows.find((a) => (extractNestedVaField(a, ['account_type', 'accountType', 'type']) ?? '').toLowerCase() === 'permanent') ??
          rows.find((a) => Boolean(extractNestedVaField(a, VA_ACCOUNT_NAME_KEYS))) ??
          rows[0];
        if (permRow) {
          const vaBank = extractNestedVaField(permRow, VA_BANK_NAME_KEYS);
          const vaAcctName = extractNestedVaField(permRow, VA_ACCOUNT_NAME_KEYS);
          if (vaAcctName) saveCachedPermName(acct, vaAcctName);
          setUser((prev) =>
            prev && prev.id === userId && hasActivePermanentAccount(prev)
              ? {
                  ...prev,
                  permBankName: prev.permBankName || vaBank || '',
                  permAccountName: prev.permAccountName || vaAcctName || readCachedPermName(acct) || undefined,
                }
              : prev,
          );
        }
      }
    }

    return { ok: userRes.ok, pinHash: remotePinHash };
  }, []);

  useEffect(() => {
    if (stage !== 'app' || !user?.id) return;
    void refreshUserFromDatabase(user.id);
  }, [stage, user?.id, refreshUserFromDatabase]);

  const showWalletToast = useCallback((msg: string) => {
    setWalletToast(msg);
    if (walletToastTimerRef.current !== null) {
      window.clearTimeout(walletToastTimerRef.current);
    }
    walletToastTimerRef.current = window.setTimeout(() => {
      setWalletToast(null);
      walletToastTimerRef.current = null;
    }, 2800);
  }, []);

  const handleRefreshWallet = useCallback(async () => {
    if (!user?.id || isRefreshingWallet) return;
    const userId = user.id;
    setIsRefreshingWallet(true);
    const startedAt = Date.now();
    let result: { kind: 'ok'; balance: number } | { kind: 'offline' } | { kind: 'fail' } = {
      kind: 'fail',
    };
    try {
      if (typeof navigator !== 'undefined' && navigator.onLine === false) {
        result = { kind: 'offline' };
      } else {
        const userRes = await gw<Array<Record<string, unknown>>>('/rest/v1/users', {
          query: { select: '*', id: `eq.${userId}` },
        });
        const row =
          userRes.ok && Array.isArray(userRes.data) && userRes.data.length > 0
            ? userRes.data[0]
            : undefined;
        if (userRes.ok && row) {
          const wb = Number(row.wallet_balance);
          const cb = Number(row.cashback_balance);
          const nextBalance = Number.isFinite(wb) ? wb : user.walletBalance;
          setTransactions(parseTransactionHistory(row.transaction_history));
          setHistoryError(null);
          setUser((prev) => {
            if (!prev || prev.id !== userId) return prev;
            return {
              ...prev,
              walletBalance: Number.isFinite(wb) ? wb : prev.walletBalance,
              cashbackBalance: Number.isFinite(cb) ? cb : prev.cashbackBalance,
            };
          });
          result = { kind: 'ok', balance: nextBalance };
        } else if (userRes.status === 0) {
          result = { kind: 'offline' };
        }
      }
    } catch {
      result =
        typeof navigator !== 'undefined' && navigator.onLine === false
          ? { kind: 'offline' }
          : { kind: 'fail' };
    } finally {
      const remaining = Math.max(0, 600 - (Date.now() - startedAt));
      if (remaining > 0) {
        await new Promise((resolve) => window.setTimeout(resolve, remaining));
      }
      setIsRefreshingWallet(false);
      if (result.kind === 'ok') {
        showWalletToast(`Balance refreshed: ${formatNaira(result.balance)}`);
      } else if (result.kind === 'offline') {
        showWalletToast('No network connection. Please turn your data on and try again.');
      } else {
        showWalletToast("Couldn't refresh. Check your connection and try again.");
      }
    }
  }, [user?.id, user?.walletBalance, isRefreshingWallet, showWalletToast]);

  useEffect(() => {
    if (stage === 'app' && page === 'history' && user?.id) {
      void refreshHistoryFromDatabase(user.id);
    }
  }, [stage, page, user?.id, refreshHistoryFromDatabase]);

  const showToast = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast((prev) => (prev === msg ? null : prev)), 3200);
  };

  const detectedAuthNet = detectNetworkFromPhone(phone);

  const enterSignedInUser = async (
    u: GatewayUser | undefined,
    fallbackEmail: string,
    fallbackName = '',
    fallbackPhone = '',
  ) => {
    const resolvedEmail = u?.email || fallbackEmail;
    const resolvedName =
      u?.user_metadata?.full_name ||
      u?.user_metadata?.fullname ||
      fallbackName ||
      resolvedEmail.split('@')[0] ||
      'Dr Data User';
    const resolvedPhone = u?.user_metadata?.phone || fallbackPhone;
    const uid = u?.id;
    setUser({
      id: uid,
      fullName: resolvedName,
      email: resolvedEmail,
      phone: resolvedPhone,
      avatarUrl: undefined,
      walletBalance: 0,
      cashbackBalance: 0,
      permAccountNumber: '',
      permBankName: '',
      vaStatus: undefined,
      ninVerified: false,
      permanentAccountLoaded: false,
    });
    setPinError(null);
    setEntryPin('');
    setNewPin('');
    setConfirmPin('');

    if (!uid) {
      showToast('Could not verify your account record. Please sign in again.');
      clearSessionTokens();
      setUser(null);
      setStage('auth');
      return;
    }

    const result = await refreshUserFromDatabase(uid);
    if (!result.ok) {
      showToast('Could not load your account settings from server. Please try again.');
      clearSessionTokens();
      setUser(null);
      setStage('auth');
      return;
    }
    const savedMode = readAppLockMode(uid);
    const savedLockout = readAppLockLockout(uid);
    setAppLockMode(savedMode);
    setAppLockFailedAttempts(savedLockout.failedAttempts);
    setAppLockLockedUntilMs(savedLockout.lockedUntilMs);
    setAppLockError(null);
    setAppLockInfo(null);
    setLocked(false);
    hiddenAtRef.current = 0;
    setSessionSignedInAt(Date.now());
    setStage(result.pinHash ? 'app' : 'create_pin');
  };

  const handleAuthSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setOtpError(null);
    setAuthEmailError(null);
    setOtpInfo(null);

    if (authMode === 'forgot') {
      const cleanEmail = email.trim().toLowerCase();
      if (!cleanEmail.includes('@')) return showToast('Enter a valid email address.');
      setAuthLoading(true);
      const exists = await checkEmailRegistered(cleanEmail);
      if (exists === false) {
        setAuthLoading(false);
        setAuthEmailError(EMAIL_NOT_REGISTERED_MSG);
        setOtpError(EMAIL_NOT_REGISTERED_MSG);
        return showToast(EMAIL_NOT_REGISTERED_MSG);
      }
      const res = await gw('/auth/v1/recover', {
        method: 'POST',
        body: { email: cleanEmail },
        accessToken: '',
      });
      setAuthLoading(false);
      if (!res.ok) {
        const msg = isNotRegisteredError(res.rawText)
          ? EMAIL_NOT_REGISTERED_MSG
          : res.error ?? 'Could not send password reset code. Please try again.';
        if (msg === EMAIL_NOT_REGISTERED_MSG) {
          setAuthEmailError(msg);
        }
        setOtpError(msg);
        return showToast(msg);
      }
      setOtpEmail(cleanEmail);
      setOtpNonce((n) => n + 1);
      setOtpInfo('If that email exists, we sent a code');
      setAuthMode('forgot_otp');
      showToast('If that email exists, we sent a code');
      return;
    }

    if (authMode === 'reset_password') {
      if (newResetPassword.length < 6) {
        return showToast('Password must be at least 6 characters.');
      }
      if (newResetPassword !== confirmResetPassword) {
        return showToast('Passwords do not match.');
      }
      if (!recoveryAccessToken) {
        setAuthMode('forgot');
        return showToast('Reset session expired. Request a new code.');
      }
      setAuthLoading(true);
      const res = await gw<GatewayUser>('/auth/v1/user', {
        method: 'PUT',
        body: { password: newResetPassword },
        accessToken: recoveryAccessToken,
      });
      setAuthLoading(false);
      if (!res.ok) return showToast(res.error ?? 'Could not update password.');
      setSessionTokens(recoveryAccessToken, recoveryRefreshToken);
      const userObj = res.data ?? (await gw<GatewayUser>('/auth/v1/user', { method: 'GET' })).data ?? undefined;
      setRecoveryAccessToken(null);
      setRecoveryRefreshToken(null);
      setNewResetPassword('');
      setConfirmResetPassword('');
      await enterSignedInUser(userObj, otpEmail);
      return;
    }

    if (authMode === 'change_email') {
      const cleanOld = email.trim().toLowerCase();
      const cleanNew = newChangeEmail.trim().toLowerCase();
      setOtpError(null);
      setAuthEmailError(null);
      if (!cleanOld.includes('@')) {
        setAuthEmailError('Enter your current email address.');
        setOtpError('Enter your current email address.');
        return showToast('Enter your current email address.');
      }
      if (password.length < 6) {
        const msg = 'Enter your password (min 6 characters) to confirm it is you.';
        setOtpError(msg);
        return showToast(msg);
      }
      if (!cleanNew.includes('@')) {
        const msg = 'Enter a valid new email address.';
        setOtpError(msg);
        return showToast(msg);
      }
      if (cleanNew === cleanOld) {
        const msg = 'New email address must be different from your current email.';
        setOtpError(msg);
        return showToast(msg);
      }
      setAuthLoading(true);
      const exists = await checkEmailRegistered(cleanOld);
      if (exists === false) {
        setAuthLoading(false);
        setAuthEmailError(EMAIL_NOT_REGISTERED_MSG);
        return showToast(EMAIL_NOT_REGISTERED_MSG);
      }
      const loginRes = await gw<GatewayAuthResponse>('/auth/v1/token', {
        method: 'POST',
        query: { grant_type: 'password' },
        body: { email: cleanOld, password },
        accessToken: '',
      });
      if (!loginRes.ok || !loginRes.data?.access_token) {
        setAuthLoading(false);
        const lowerErr = String(loginRes.error ?? '').toLowerCase();
        const msg =
          loginRes.status === 429 || lowerErr.includes('rate')
            ? 'Too many attempts. Please wait a moment and try again.'
            : loginRes.status === 400 ||
                loginRes.status === 401 ||
                lowerErr.includes('invalid') ||
                lowerErr.includes('credential') ||
                lowerErr.includes('password')
              ? 'Current email or password is incorrect.'
              : loginRes.error ?? 'Current email or password is incorrect.';
        setOtpError(msg);
        return showToast(msg);
      }
      const tempToken = loginRes.data.access_token;
      const reqRes = await gw<GatewayUser>('/auth/v1/user', {
        method: 'PUT',
        body: { email: cleanNew },
        accessToken: tempToken,
      });
      setAuthLoading(false);
      if (!reqRes.ok) {
        signOutTempEmailChangeToken(tempToken);
        const lowerRaw = `${reqRes.rawText} ${reqRes.error ?? ''}`.toLowerCase();
        const alreadyInUse =
          reqRes.status === 409 ||
          isAlreadyRegisteredError(reqRes.rawText) ||
          lowerRaw.includes('in use') ||
          lowerRaw.includes('duplicate') ||
          lowerRaw.includes('taken');
        const msg = alreadyInUse
          ? 'That email address is already in use. Please enter a different email.'
          : reqRes.error ?? 'Could not start email change.';
        setOtpError(msg);
        return showToast(msg);
      }
      if (changeEmailToken && changeEmailToken !== tempToken) {
        signOutTempEmailChangeToken(changeEmailToken);
      }
      setChangeEmailToken(tempToken);
      setChangeEmailOldVerified(false);
      setChangeEmailNewVerified(false);
      setChangeEmailOldCode('');
      setChangeEmailNewCode('');
      setChangeEmailCountdown(60);
      setOtpEmail(cleanOld);
      setOtpNonce((n) => n + 1);
      setOtpError(null);
      setOtpInfo(`Enter the verification codes sent to both ${cleanOld} and ${cleanNew}.`);
      setAuthMode('change_email_otp');
      return;
    }

    if (authMode === 'change_email_otp') {
      const cleanOld = otpEmail;
      const cleanNew = newChangeEmail.trim().toLowerCase();
      const oldDigits = changeEmailOldCode.replace(/\D/g, '');
      const newDigits = changeEmailNewCode.replace(/\D/g, '');
      if (!changeEmailOldVerified && (oldDigits.length < 6 || oldDigits.length > 10)) {
        return setOtpError(`Enter the 6–10 digit code sent to ${cleanOld}.`);
      }
      if (!changeEmailNewVerified && (newDigits.length < 6 || newDigits.length > 10)) {
        return setOtpError(`Enter the 6–10 digit code sent to ${cleanNew}.`);
      }
      setOtpLoading(true);
      setOtpError(null);
      let oldDone = changeEmailOldVerified;
      let newDone = changeEmailNewVerified;
      if (!oldDone) {
        const rOld = await gw('/auth/v1/verify', {
          method: 'POST',
          body: { type: 'email_change', email: cleanOld, token: oldDigits },
          accessToken: '',
        });
        if (!rOld.ok) {
          setOtpLoading(false);
          return setOtpError(`Code for ${cleanOld}: ${rOld.error ?? 'That code is incorrect or expired.'}`);
        }
        oldDone = true;
        setChangeEmailOldVerified(true);
      }
      if (!newDone) {
        const rNew = await gw('/auth/v1/verify', {
          method: 'POST',
          body: { type: 'email_change', email: cleanNew, token: newDigits },
          accessToken: '',
        });
        if (!rNew.ok) {
          setOtpLoading(false);
          return setOtpError(`Code for ${cleanNew}: ${rNew.error ?? 'That code is incorrect or expired.'}`);
        }
        newDone = true;
        setChangeEmailNewVerified(true);
      }
      const refreshed = changeEmailToken
        ? await gw<GatewayUser>('/auth/v1/user', { method: 'GET', accessToken: changeEmailToken })
        : null;
      const refreshedEmail =
        refreshed?.ok && typeof refreshed.data?.email === 'string' && refreshed.data.email.trim()
          ? refreshed.data.email.trim()
          : '';
      if (!refreshedEmail || refreshedEmail.toLowerCase() !== cleanNew) {
        setOtpLoading(false);
        return setOtpError(
          refreshedEmail
            ? `Email change is not confirmed yet (account still shows ${refreshedEmail}). Make sure both codes are verified or resend the codes.`
            : 'Could not confirm your updated email yet. Please check your connection and try again.',
        );
      }
      const tokenToSignOut = changeEmailToken;
      setOtpLoading(false);
      setChangeEmailToken(null);
      setChangeEmailOldVerified(false);
      setChangeEmailNewVerified(false);
      setChangeEmailOldCode('');
      setChangeEmailNewCode('');
      setChangeEmailCountdown(0);
      setNewChangeEmail('');
      setPassword('');
      setEmail(refreshedEmail);
      setOtpError(null);
      setOtpInfo(`Email updated to ${refreshedEmail}. Sign in with your new email.`);
      setAuthMode('login');
      signOutTempEmailChangeToken(tokenToSignOut);
      showToast(`Email updated to ${refreshedEmail}`);
      return;
    }

    if (!email.includes('@') || password.length < 6) {
      return showToast('Enter a valid email and password (min 6 chars).');
    }
    if (authMode === 'signup' && (!name.trim() || !isValidNigerianPhone(phone))) {
      return showToast('Enter your full name and a valid Nigerian phone number.');
    }
    if (authMode === 'signup' && password !== confirmPassword) {
      return showToast('Passwords do not match.');
    }

    const cleanEmail = email.trim();
    const normPhone = normalizeNigerianPhone(phone || '08031234567');
    setAuthLoading(true);

    if (authMode === 'signup') {
      const cleanSignupEmail = cleanEmail.toLowerCase();
      const exists = await checkEmailRegistered(cleanSignupEmail);
      if (exists === true) {
        setAuthLoading(false);
        setAuthEmailError(EMAIL_ALREADY_REGISTERED_MSG);
        return showToast(EMAIL_ALREADY_REGISTERED_MSG);
      }
      const res = await gw<GatewayAuthResponse>('/auth/v1/signup', {
        method: 'POST',
        body: {
          email: cleanSignupEmail,
          password,
          data: { fullname: name.trim(), full_name: name.trim(), phone: normPhone },
        },
        accessToken: '',
      });
      setAuthLoading(false);
      if (!res.ok) {
        const msg = isAlreadyRegisteredError(res.rawText)
          ? EMAIL_ALREADY_REGISTERED_MSG
          : res.error ?? 'Sign up failed.';
        if (msg === EMAIL_ALREADY_REGISTERED_MSG) {
          setAuthEmailError(msg);
        }
        return showToast(msg);
      }
      const identities = res.data?.user?.identities ?? res.data?.identities;
      if (Array.isArray(identities) && identities.length === 0) {
        setAuthEmailError(EMAIL_ALREADY_REGISTERED_MSG);
        return showToast(EMAIL_ALREADY_REGISTERED_MSG);
      }

      if (res.data?.access_token) {
        const otpRes = await gw('/auth/v1/otp', {
          method: 'POST',
          body: { email: cleanEmail, create_user: false },
          accessToken: '',
        });
        if (!otpRes.ok) {
          return showToast(otpRes.error ?? 'Account created, but could not send verification code.');
        }
        setPendingSignIn({
          accessToken: res.data.access_token,
          refreshToken: res.data.refresh_token ?? null,
          user: res.data.user,
          email: cleanEmail,
          name: name.trim(),
          phone: normPhone,
        });
        setOtpEmail(cleanEmail);
        setOtpNonce((n) => n + 1);
        setOtpInfo(`We sent a verification code to ${cleanEmail}.`);
        setAuthMode('signin_otp');
      } else {
        // Project requires email confirmation via OTP code
        setOtpEmail(cleanEmail);
        setOtpNonce((n) => n + 1);
        setOtpInfo(`We sent a verification code to ${cleanEmail}.`);
        setAuthMode('signup_otp');
      }
      return;
    }

    // Sign in -> verify password, then require email OTP verification code
    const res = await gw<GatewayAuthResponse>('/auth/v1/token', {
      method: 'POST',
      query: { grant_type: 'password' },
      body: { email: cleanEmail, password },
      accessToken: '',
    });
    if (!res.ok || !res.data?.access_token) {
      setAuthLoading(false);
      return showToast(res.error ?? 'Invalid email or password.');
    }
    const otpRes = await gw('/auth/v1/otp', {
      method: 'POST',
      body: { email: cleanEmail, create_user: false },
      accessToken: '',
    });
    setAuthLoading(false);
    if (!otpRes.ok) {
      return showToast(otpRes.error ?? 'Could not send sign-in verification code.');
    }
    setPendingSignIn({
      accessToken: res.data.access_token,
      refreshToken: res.data.refresh_token ?? null,
      user: res.data.user,
      email: cleanEmail,
    });
    setOtpEmail(cleanEmail);
    setOtpNonce((n) => n + 1);
    setOtpInfo(`We sent a verification code to ${cleanEmail}.`);
    setAuthMode('signin_otp');
  };

  const handleVerifySignInOtp = async (code: string) => {
    const targetEmail = otpEmail || pendingSignIn?.email || '';
    if (!targetEmail) {
      setAuthMode('login');
      return showToast('Sign-in session expired. Please sign in again.');
    }
    setOtpLoading(true);
    setOtpError(null);
    const res = await gw<GatewayAuthResponse>('/auth/v1/verify', {
      method: 'POST',
      body: { type: 'email', email: targetEmail, token: code },
      accessToken: '',
    });
    setOtpLoading(false);
    if (!res.ok) return setOtpError(res.error ?? 'That code is incorrect or expired.');
    const access = res.data?.access_token || pendingSignIn?.accessToken || '';
    if (!access) {
      setPendingSignIn(null);
      setAuthMode('login');
      return showToast('Verification succeeded, but no session was returned. Please sign in again.');
    }
    const refresh = res.data?.refresh_token ?? pendingSignIn?.refreshToken ?? null;
    const userObj = res.data?.user ?? pendingSignIn?.user;
    const fallbackName = pendingSignIn?.name ?? '';
    const fallbackPhone = pendingSignIn?.phone ?? '';
    setPendingSignIn(null);
    setSessionTokens(access, refresh);
    await enterSignedInUser(userObj, targetEmail, fallbackName, fallbackPhone);
  };

  const handleResendSignInOtp = async () => {
    const targetEmail = otpEmail || pendingSignIn?.email || '';
    if (!targetEmail) return;
    setOtpLoading(true);
    setOtpError(null);
    const res = await gw('/auth/v1/otp', {
      method: 'POST',
      body: { email: targetEmail, create_user: false },
      accessToken: '',
    });
    setOtpLoading(false);
    if (!res.ok) return setOtpError(res.error ?? 'Could not resend code.');
    setOtpNonce((n) => n + 1);
    setOtpInfo(`A new code was sent to ${targetEmail}.`);
  };

  const handleVerifySignUpOtp = async (code: string) => {
    setOtpLoading(true);
    setOtpError(null);
    const res = await gw<GatewayAuthResponse>('/auth/v1/verify', {
      method: 'POST',
      body: { type: 'signup', email: otpEmail, token: code },
      accessToken: '',
    });
    setOtpLoading(false);
    if (!res.ok) return setOtpError(res.error ?? 'That code is incorrect or expired.');
    if (res.data?.access_token) {
      setSessionTokens(res.data.access_token, res.data.refresh_token ?? null);
      await enterSignedInUser(res.data.user, otpEmail, name.trim(), normalizeNigerianPhone(phone));
    } else {
      setAuthMode('login');
      showToast('Email verified! Please sign in.');
    }
  };

  const handleResendSignUpOtp = async () => {
    setOtpLoading(true);
    setOtpError(null);
    const res = await gw('/auth/v1/resend', {
      method: 'POST',
      body: { type: 'signup', email: otpEmail },
      accessToken: '',
    });
    setOtpLoading(false);
    if (!res.ok) return setOtpError(res.error ?? 'Could not resend code.');
    setOtpNonce((n) => n + 1);
    setOtpInfo(`A new code was sent to ${otpEmail}.`);
  };

  const handleVerifyRecoveryOtp = async (code: string) => {
    setOtpLoading(true);
    setOtpError(null);
    const res = await gw<GatewayAuthResponse>('/auth/v1/verify', {
      method: 'POST',
      body: { type: 'recovery', email: otpEmail, token: code },
      accessToken: '',
    });
    setOtpLoading(false);
    if (!res.ok || !res.data?.access_token) {
      return setOtpError(res.error ?? 'That code is incorrect or expired.');
    }
    setRecoveryAccessToken(res.data.access_token);
    setRecoveryRefreshToken(res.data.refresh_token ?? null);
    setOtpInfo(null);
    setAuthMode('reset_password');
  };

  const handleResendRecoveryOtp = async () => {
    setOtpLoading(true);
    setOtpError(null);
    const res = await gw('/auth/v1/recover', {
      method: 'POST',
      body: { email: otpEmail.trim().toLowerCase() },
      accessToken: '',
    });
    setOtpLoading(false);
    if (!res.ok) {
      return setOtpError(res.error ?? 'Could not resend password reset code. Please try again.');
    }
    setOtpNonce((n) => n + 1);
    setOtpInfo('If that email exists, we sent a code');
  };

  const refreshLivePrices = useCallback(async () => {
    if (typeof navigator !== 'undefined' && !navigator.onLine) {
      setVtuCatalog(EMPTY_VTU_CATALOG);
      setPriceError(OFFLINE_MESSAGE);
      setIsLoadingPrices(false);
      return;
    }
    setIsLoadingPrices(true);
    setPriceError(null);
    const res = await gw('/rest/v1/vtu_prices', { query: { select: '*', active: 'eq.true' } });
    if (!res.ok) {
      setVtuCatalog(EMPTY_VTU_CATALOG);
      setPriceError(res.error ?? 'Could not load live VTU prices. Please retry.');
      setIsLoadingPrices(false);
      return;
    }
    try {
      const parsed = parseVtuPricesRows(res.data);
      setVtuCatalog(parsed);
      setPriceError(null);
    } catch (err) {
      setVtuCatalog(EMPTY_VTU_CATALOG);
      setPriceError(err instanceof Error ? err.message : 'Invalid pricing data from server.');
    } finally {
      setIsLoadingPrices(false);
    }
  }, []);

  const verifyPin = (pin: string) => verifyTransactionPinHash(pin, transactionPinHash);

  const displayTransactions = useMemo(
    () => enrichTransactionsWithCatalog(transactions, vtuCatalog),
    [transactions, vtuCatalog],
  );
  const displayReceipt = useMemo(
    () => (activeReceipt ? enrichTransactionWithCatalog(activeReceipt, vtuCatalog) : null),
    [activeReceipt, vtuCatalog],
  );

  const [forgotPinOpen, setForgotPinOpen] = useState(false);
  const [forgotPinSecurity, setForgotPinSecurity] = useState<ForgotPinSecurityState>({
    failedAttempts: 0,
    lockedUntilMs: 0,
    resendAvailableAtMs: 0,
  });
  const forgotPinOnSuccessRef = useRef<(() => void) | undefined>(undefined);
  const openForgotPin = useCallback((onSuccess?: () => void) => {
    forgotPinOnSuccessRef.current = onSuccess;
    setForgotPinOpen(true);
  }, []);
  const closeForgotPin = useCallback(() => {
    forgotPinOnSuccessRef.current = undefined;
    setForgotPinOpen(false);
  }, []);
  const handleForgotPinCompleted = useCallback(() => {
    const cb = forgotPinOnSuccessRef.current;
    forgotPinOnSuccessRef.current = undefined;
    setForgotPinOpen(false);
    cb?.();
  }, []);
  const forgotPinContextValue = useMemo(
    () => ({ openForgotPin, isForgotPinOpen: forgotPinOpen }),
    [openForgotPin, forgotPinOpen],
  );
  const forgotPinModalNode = (
    <ForgotPinModal
      open={forgotPinOpen}
      userId={user?.id}
      securityState={forgotPinSecurity}
      onUpdateSecurityState={setForgotPinSecurity}
      onPinResetSuccess={(savedHash) => {
        setTransactionPinHash(savedHash);
        clearAppLockLockout(user?.id);
        setAppLockFailedAttempts(0);
        setAppLockLockedUntilMs(0);
        setAppLockError(null);
        setAppLockInfo('PIN reset successfully');
        setPinError(null);
        showToast('PIN reset successfully');
      }}
      onCompletedCallback={handleForgotPinCompleted}
      onClose={closeForgotPin}
    />
  );

  const executePurchase = async (p: {
    serviceType: TransactionRecord['serviceType'];
    provider: string;
    recipient: string;
    amount: number;
    title: string;
    serviceId?: string;
    plan?: string;
    quantity?: number;
    meterType?: string;
    cashbackRate?: number;
    customerName?: string;
  }) => {
    if (!user) return;
    if (typeof navigator !== 'undefined' && !navigator.onLine) {
      return showToast(OFFLINE_MESSAGE);
    }
    if (user.walletBalance < p.amount) {
      return showToast('Insufficient wallet balance.');
    }
    const normalizedType = p.serviceType.toLowerCase();
    const mappedService =
      normalizedType === 'airtime'
        ? 'airtime'
        : normalizedType === 'data'
          ? 'data'
          : normalizedType === 'cable' || normalizedType === 'cable_tv'
            ? 'cable'
            : normalizedType === 'electricity'
              ? 'electricity'
              : normalizedType === 'education' || normalizedType === 'exam_pin'
                ? 'exam_pin'
                : '';
    if (!mappedService) {
      return showToast('Something went wrong, please try again');
    }
    if (normalizedType === 'airtime') {
      const liveMin = findAirtimeRate(vtuCatalog.airtimeRates, p.provider)?.minAmount ?? null;
      if (liveMin !== null && p.amount < liveMin) {
        return showToast(`Minimum airtime amount for ${p.provider} is ₦${liveMin.toLocaleString()}.`);
      }
    }
    const normalizeNetwork = (raw: string): string => {
      const v = raw.trim().toLowerCase();
      if (v === 'etisalat') return '9mobile';
      return v;
    };
    const normalizeDiscoServiceId = (raw: string): string => {
      const clean = raw.trim().toLowerCase();
      if (clean.includes('-electric')) return clean;
      const map: Record<string, string> = {
        ikedc: 'ikeja-electric',
        ikeja: 'ikeja-electric',
        ekedc: 'eko-electric',
        eko: 'eko-electric',
        aedc: 'abuja-electric',
        abuja: 'abuja-electric',
        ibedc: 'ibadan-electric',
        ibadan: 'ibadan-electric',
        eedc: 'enugu-electric',
        enugu: 'enugu-electric',
        phed: 'portharcourt-electric',
        'port harcourt': 'portharcourt-electric',
        portharcourt: 'portharcourt-electric',
        kedco: 'kano-electric',
        kano: 'kano-electric',
        kaedco: 'kaduna-electric',
        kaduna: 'kaduna-electric',
        jed: 'jos-electric',
        jos: 'jos-electric',
        bedc: 'benin-electric',
        benin: 'benin-electric',
      };
      return map[clean] ?? clean;
    };

    const cashbackPreview = calculateCashbackFloor(p.amount, (p.cashbackRate ?? 0) * 100);
    const reference = `DRD-${Date.now()}-${Math.floor(100 + Math.random() * 899)}`;

    const body: Record<string, unknown> = {
      service: mappedService,
      client_reference: reference,
    };
    if (mappedService === 'airtime') {
      body.network = normalizeNetwork(p.provider);
      body.phone = p.recipient.trim();
      body.amount = p.amount;
    } else if (mappedService === 'data') {
      const cleanSid = p.serviceId?.trim().toLowerCase() ?? '';
      if (cleanSid) {
        body.service_id = cleanSid;
      } else {
        body.network = normalizeNetwork(p.provider);
      }
      body.plan_id = p.plan?.trim() ?? '';
      body.phone = p.recipient.trim();
    } else if (mappedService === 'cable') {
      body.service_id = p.serviceId?.trim().toLowerCase() || p.provider.trim().toLowerCase();
      body.plan_id = p.plan?.trim() ?? '';
      body.customer_id = p.recipient.trim();
    } else if (mappedService === 'electricity') {
      body.service_id = normalizeDiscoServiceId(p.serviceId?.trim() || p.provider);
      body.customer_id = p.recipient.trim();
      const mt = (p.meterType ?? 'prepaid').trim().toLowerCase();
      body.meter_type = mt === 'postpaid' ? 'postpaid' : 'prepaid';
      body.amount = p.amount;
    } else if (mappedService === 'exam_pin') {
      body.service_id = p.serviceId?.trim().toLowerCase() || p.provider.trim().toLowerCase();
      body.quantity = Math.max(1, p.quantity ?? 1);
      const isPhone = /^\d{10,}$/.test(p.recipient.trim());
      body.phone = isPhone ? p.recipient.trim() : user.phone.trim() || p.recipient.trim();
    }

    if (typeof body.service !== 'string' || !body.service.trim()) {
      return showToast('Something went wrong, please try again');
    }

    setIsPurchasingVtu(true);
    try {
      const res = await gw(EDGE_FUNCTIONS.gsubzVtuServices, {
        method: 'POST',
        body,
      });
      const localExtras: Array<{ label: string; value: string }> = [];
      if (p.plan) localExtras.push({ label: 'Plan', value: p.plan });
      if (p.quantity && p.quantity > 0) localExtras.push({ label: 'Quantity', value: String(p.quantity) });
      if (p.meterType) {
        localExtras.push({
          label: 'Meter Type',
          value: p.meterType.charAt(0).toUpperCase() + p.meterType.slice(1),
        });
      }
      const failureMsg = detectVtuPurchaseFailure(res);
    if (failureMsg) {
      const failedTx: TransactionRecord = enrichTransactionWithCatalog(
        {
          id: reference,
          orderId: reference,
          reference,
          listKey: reference,
          serviceType: p.serviceType,
          provider: p.provider,
          recipient: p.recipient,
          amount: p.amount,
          discountOrCashback: 0,
          status: 'FAILED',
          tokenOrDetails: failureMsg,
          customerName: p.customerName,
          title: `${p.title} Failed`,
          createdAt: new Date().toLocaleString(),
          extraFields: localExtras.length > 0 ? localExtras : undefined,
        },
        vtuCatalog,
      );
      if (user.id) {
        const balRes = await gw<Array<{ wallet_balance?: number; cashback_balance?: number }>>(
          '/rest/v1/users',
          { query: { select: 'wallet_balance,cashback_balance', id: `eq.${user.id}` } },
        );
        const row = Array.isArray(balRes.data) ? balRes.data[0] : undefined;
        if (row) {
          setUser((prev) =>
            prev
              ? {
                  ...prev,
                  walletBalance: typeof row.wallet_balance === 'number' ? row.wallet_balance : prev.walletBalance,
                  cashbackBalance: typeof row.cashback_balance === 'number' ? row.cashback_balance : prev.cashbackBalance,
                }
              : prev,
          );
        }
        await refreshHistoryFromDatabase(user.id);
      }
      setActiveReceipt(failedTx);
      return showToast(failureMsg);
    }

    const tokenOrDetails = 'Delivered instantly via Dr Data';
    const tx: TransactionRecord = enrichTransactionWithCatalog(
      {
        id: reference,
        orderId: reference,
        reference,
        listKey: reference,
        serviceType: p.serviceType,
        provider: p.provider,
        recipient: p.recipient,
        amount: p.amount,
        discountOrCashback: cashbackPreview,
        status: 'SUCCESS',
        tokenOrDetails,
        customerName: p.customerName,
        title: p.title,
        createdAt: new Date().toLocaleString(),
        extraFields: localExtras.length > 0 ? localExtras : undefined,
      },
      vtuCatalog,
    );
    // Refresh authoritative balances and read-only transaction_history from public.users.
    if (user.id) {
      const balRes = await gw<Array<{ wallet_balance?: number; cashback_balance?: number }>>(
        '/rest/v1/users',
        { query: { select: 'wallet_balance,cashback_balance', id: `eq.${user.id}` } },
      );
      const row = Array.isArray(balRes.data) ? balRes.data[0] : undefined;
      if (row) {
        setUser((prev) =>
          prev
            ? {
                ...prev,
                walletBalance: typeof row.wallet_balance === 'number' ? row.wallet_balance : prev.walletBalance,
                cashbackBalance: typeof row.cashback_balance === 'number' ? row.cashback_balance : prev.cashbackBalance,
              }
            : prev,
        );
      }
      await refreshHistoryFromDatabase(user.id);
    }
      setDailyCalls((c) => c + 1);
      setActiveReceipt(tx);
      showToast(`${p.title} successful`);
    } finally {
      setIsPurchasingVtu(false);
    }
  };

  const handleCreatePermanentAccount = async (nin?: string) => {
    if (!user) return;
    const cleanNin = (nin ?? '').replace(/\D/g, '');
    if (cleanNin && cleanNin.length !== 11) {
      setPermanentError('NIN must be exactly 11 digits.');
      showToast('NIN must be exactly 11 digits.');
      return;
    }
    setIsCreatingPermanent(true);
    setPermanentError(null);
    const parts = user.fullName.trim().split(/\s+/).filter(Boolean);
    const firstName = parts[0] ?? '';
    const lastName = parts.slice(1).join(' ') || firstName;
    const body: Record<string, string> = {
      email: user.email,
      full_name: user.fullName,
      name: user.fullName,
      first_name: firstName,
      last_name: lastName,
    };
    if (user.phone) body.phone = user.phone;
    if (cleanNin) body.nin = cleanNin;

    const res = await gw(EDGE_FUNCTIONS.createPermanentAccount, { method: 'POST', body });
    if (!res.ok) {
      const msg = res.error ?? 'Could not create permanent account.';
      setIsCreatingPermanent(false);
      setPermanentError(msg);
      showToast(msg);
      return;
    }
    const parsed = parseVirtualAccountResponse(res.data, `Dr Data / ${user.fullName}`, false);
    if (user.id && parsed.accountNumber && parsed.hasExplicitAccountName && parsed.accountName) {
      try {
        localStorage.setItem(`drdata_perm_acct_name_${user.id}_${parsed.accountNumber.trim()}`, parsed.accountName.trim());
      } catch {
        // Ignore storage quota/privacy mode failures
      }
    }
    if (user.id) {
      // Always re-read public.users as the single source of truth (no local flags).
      await refreshUserFromDatabase(user.id);
    }
    setIsCreatingPermanent(false);
    setPermanentError(null);
    if (parsed.accountNumber) {
      showToast(`Permanent account created: ${parsed.accountNumber}`);
      return;
    }
    if (parsed.errorMessage) {
      setPermanentError(parsed.errorMessage);
      showToast(parsed.errorMessage);
      return;
    }
    showToast('Account status refreshed from server.');
  };

  const handleGenerateDynamicAccount = async (amt: number) => {
    if (!user) return;
    if (!Number.isFinite(amt) || amt < 100) {
      const msg = 'Enter at least ₦100 to generate a dynamic funding account.';
      setDynamicError(msg);
      showToast(msg);
      return;
    }
    setIsCreatingDynamic(true);
    setDynamicError(null);
    const body: Record<string, unknown> = {
      email: user.email,
      amount: amt,
      name: user.fullName,
    };
    if (user.phone) body.phone = user.phone;

    const res = await gw(EDGE_FUNCTIONS.createDynamicAccount, { method: 'POST', body });
    if (!res.ok) {
      const msg = res.error ?? 'Could not generate dynamic account.';
      setIsCreatingDynamic(false);
      setDynamicError(msg);
      showToast(msg);
      return;
    }
    const parsed = parseVirtualAccountResponse(res.data, 'Wallet topup', true);
    if (parsed.accountNumber) {
      setDynamicAccount({
        bank: 'Flutterwave MFB',
        number: parsed.accountNumber,
        name: 'Wallet topup',
        expires: parsed.expiresAt ?? 'Expires in 30 mins',
      });
      setIsCreatingDynamic(false);
      setDynamicError(null);
      showToast(`Generated account ${parsed.accountNumber} for ${formatNaira(amt)}`);
      return;
    }
    const msg = parsed.errorMessage ?? 'Server did not return a dynamic account number.';
    setIsCreatingDynamic(false);
    setDynamicError(msg);
    showToast(msg);
  };

  const creditWallet = (amount: number) => {
    if (!user || amount <= 0) return;
    const ref = `FND-${Date.now()}`;
    const tx: TransactionRecord = {
      id: ref,
      reference: ref,
      listKey: ref,
      serviceType: 'WALLET_FUNDING',
      provider: 'Dynamic Account',
      recipient: user.permAccountNumber,
      amount,
      discountOrCashback: 0,
      status: 'SUCCESS',
      title: 'Wallet Funding',
      createdAt: new Date().toLocaleString(),
    };
    setUser({ ...user, walletBalance: user.walletBalance + amount });
    setActiveReceipt(tx);
    if (user.id) {
      void refreshHistoryFromDatabase(user.id);
    }
    showToast(`Credited ${formatNaira(amount)}`);
  };

  const navItems: { id: Page; label: string; icon: React.ReactNode }[] = [
    { id: 'home', label: 'Home', icon: <Home className="w-4 h-4" /> },
    { id: 'airtime', label: 'Airtime', icon: <Smartphone className="w-4 h-4" /> },
    { id: 'data', label: 'Data Bundles', icon: <Wifi className="w-4 h-4" /> },
    { id: 'bills', label: 'Bills', icon: <Zap className="w-4 h-4" /> },
    { id: 'dynamic', label: 'Dynamic Account', icon: <Building2 className="w-4 h-4" /> },
    { id: 'history', label: 'History', icon: <History className="w-4 h-4" /> },
    { id: 'forum', label: 'Dev Forum', icon: <Code2 className="w-4 h-4" /> },
    { id: 'security', label: 'Security', icon: <Shield className="w-4 h-4" /> },
  ];

  if (stage === 'auth') {
    return (
      <div className="min-h-screen flex items-center justify-center p-6 bg-[#F7F9FC] dark:bg-[#0A192F]">
        <div className="w-full max-w-md rounded-3xl overflow-hidden shadow-xl border border-slate-200 dark:border-navy-outline bg-white dark:bg-navy-surface">
          <div
            className="p-7 text-white relative bg-cover bg-center"
            style={{ backgroundImage: 'url(/wallet-hero-bg.jpg)' }}
          >
            <div className="absolute inset-0 bg-gradient-to-b from-black/25 to-black/60" />
            <div className="relative flex items-center gap-3">
              <DrDataLogo size={46} />
              <div>
                <h1 className="text-2xl font-extrabold tracking-tight">Dr Data</h1>
                <p className="text-xs text-white/80">Instant VTU &amp; Bill Payments</p>
              </div>
            </div>
            <p className="relative mt-4 text-sm text-white/90 font-medium">
              {authMode === 'login'
                ? 'Welcome back. Top up airtime, data & bills in seconds.'
                : authMode === 'signin_otp'
                ? 'Enter the verification code sent to your email to sign in.'
                : authMode === 'signup'
                ? 'Open your free Dr Data wallet in under a minute.'
                : authMode === 'signup_otp'
                ? 'Verify your email with the code we sent.'
                : authMode === 'forgot'
                ? 'We will send a verification code to your email.'
                : authMode === 'forgot_otp'
                ? 'Enter your recovery code to continue.'
                : authMode === 'change_email'
                ? 'Verify your account to update your email address.'
                : authMode === 'change_email_otp'
                ? 'Enter the code sent to confirm your new email.'
                : 'Choose a strong new password for your account.'}
            </p>
          </div>
          <div className="p-6 space-y-4">
            <h2 className="text-xl font-bold text-slate-900 dark:text-white">
              {authMode === 'login'
                ? 'Sign In'
                : authMode === 'signin_otp'
                ? 'Verify Sign In'
                : authMode === 'signup'
                ? 'Create Account'
                : authMode === 'signup_otp'
                ? 'Verify Your Email'
                : authMode === 'forgot'
                ? 'Reset Password'
                : authMode === 'forgot_otp'
                ? 'Enter Reset Code'
                : authMode === 'change_email'
                ? 'Change Email'
                : authMode === 'change_email_otp'
                ? 'Verify Email Change'
                : 'Choose a New Password'}
            </h2>
          {authMode === 'signin_otp' ? (
            <OtpCodeForm
              description={`Enter the 6 to 10 digit code sent to ${otpEmail} to finish signing in.`}
              countdownNonce={otpNonce}
              loading={otpLoading}
              error={otpError}
              info={otpInfo}
              submitLabel="Verify & Sign In"
              onVerify={handleVerifySignInOtp}
              onResend={handleResendSignInOtp}
            />
          ) : authMode === 'signup_otp' ? (
            <OtpCodeForm
              description={`Enter the 6 to 10 digit code sent to ${otpEmail}.`}
              countdownNonce={otpNonce}
              loading={otpLoading}
              error={otpError}
              info={otpInfo}
              submitLabel="Verify Code"
              onVerify={handleVerifySignUpOtp}
              onResend={handleResendSignUpOtp}
            />
          ) : authMode === 'forgot_otp' ? (
            <OtpCodeForm
              description={`If ${otpEmail} exists, enter the 6 to 10 digit code sent to your inbox.`}
              countdownNonce={otpNonce}
              loading={otpLoading}
              error={otpError}
              info={otpInfo}
              submitLabel="Verify Code"
              onVerify={handleVerifyRecoveryOtp}
              onResend={handleResendRecoveryOtp}
            />
          ) : authMode === 'reset_password' ? (
            <form onSubmit={handleAuthSubmit} className="space-y-3.5">
              <input
                type="password"
                value={newResetPassword}
                onChange={(e) => setNewResetPassword(e.target.value)}
                placeholder="New Password (min 6 chars)"
                className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 text-sm"
              />
              <div>
                <input
                  type="password"
                  value={confirmResetPassword}
                  onChange={(e) => setConfirmResetPassword(e.target.value)}
                  placeholder="Confirm New Password"
                  className={`w-full rounded-xl border bg-transparent px-4 py-3 text-sm ${
                    confirmResetPassword && confirmResetPassword !== newResetPassword
                      ? 'border-red-500'
                      : 'border-slate-300 dark:border-navy-outline'
                  }`}
                />
                {confirmResetPassword && confirmResetPassword !== newResetPassword && (
                  <p className="text-xs text-red-500 mt-1">Passwords do not match.</p>
                )}
              </div>
              <button
                type="submit"
                disabled={authLoading}
                className="w-full rounded-xl bg-brand hover:bg-brand-dark disabled:opacity-50 text-white py-3 text-sm font-semibold transition"
              >
                {authLoading ? 'Saving...' : 'Save New Password'}
              </button>
            </form>
          ) : authMode === 'change_email_otp' ? (
            <form onSubmit={handleAuthSubmit} className="space-y-3.5">
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Enter the verification codes sent to both <span className="font-semibold">{otpEmail}</span> and{' '}
                <span className="font-semibold">{newChangeEmail.trim().toLowerCase()}</span>.
              </p>
              {changeEmailOldVerified ? (
                <p className="text-xs font-semibold text-brand">Verified: {otpEmail}</p>
              ) : (
                <div className="space-y-1">
                  <label className="block text-xs font-semibold text-slate-600 dark:text-slate-300">
                    Code for {otpEmail || 'current email'}
                  </label>
                  <input
                    type="text"
                    inputMode="numeric"
                    maxLength={10}
                    value={changeEmailOldCode}
                    onChange={(e) => setChangeEmailOldCode(e.target.value.replace(/\D/g, '').slice(0, 10))}
                    placeholder={`Enter code sent to ${otpEmail || 'current email'}`}
                    className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 text-sm font-mono tracking-widest"
                  />
                </div>
              )}
              {changeEmailNewVerified ? (
                <p className="text-xs font-semibold text-brand">
                  Verified: {newChangeEmail.trim().toLowerCase()}
                </p>
              ) : (
                <div className="space-y-1">
                  <label className="block text-xs font-semibold text-slate-600 dark:text-slate-300">
                    Code for {newChangeEmail.trim().toLowerCase() || 'new email'}
                  </label>
                  <input
                    type="text"
                    inputMode="numeric"
                    maxLength={10}
                    value={changeEmailNewCode}
                    onChange={(e) => setChangeEmailNewCode(e.target.value.replace(/\D/g, '').slice(0, 10))}
                    placeholder={`Enter code sent to ${newChangeEmail.trim().toLowerCase() || 'new email'}`}
                    className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 text-sm font-mono tracking-widest"
                  />
                </div>
              )}
              <div className="flex justify-end">
                <button
                  type="button"
                  disabled={otpLoading || changeEmailCountdown > 0}
                  onClick={async () => {
                    const cleanNew = newChangeEmail.trim().toLowerCase();
                    if (!cleanNew) return;
                    if (!changeEmailToken) {
                      return setOtpError('Your temporary session expired. Go back and enter your password again.');
                    }
                    setOtpLoading(true);
                    setOtpError(null);
                    setOtpInfo(null);
                    const res = await gw<GatewayUser>('/auth/v1/user', {
                      method: 'PUT',
                      body: { email: cleanNew },
                      accessToken: changeEmailToken,
                    });
                    setOtpLoading(false);
                    if (!res.ok) {
                      const lowerRaw = `${res.rawText} ${res.error ?? ''}`.toLowerCase();
                      const alreadyInUse =
                        res.status === 409 ||
                        isAlreadyRegisteredError(res.rawText) ||
                        lowerRaw.includes('in use') ||
                        lowerRaw.includes('duplicate') ||
                        lowerRaw.includes('taken');
                      return setOtpError(
                        res.status === 401
                          ? 'Your temporary session expired. Go back and enter your password again.'
                          : res.status === 429 || lowerRaw.includes('rate')
                            ? 'Too many requests. Please wait a moment before resending codes.'
                            : alreadyInUse
                              ? 'That email address is already in use. Please enter a different email.'
                              : res.error ?? 'Could not resend codes.',
                      );
                    }
                    setChangeEmailOldVerified(false);
                    setChangeEmailNewVerified(false);
                    setChangeEmailOldCode('');
                    setChangeEmailNewCode('');
                    setChangeEmailCountdown(60);
                    setOtpInfo(`New verification codes were sent to both ${otpEmail} and ${cleanNew}.`);
                  }}
                  className="text-xs text-brand font-semibold hover:underline disabled:opacity-50"
                >
                  {changeEmailCountdown > 0 ? `Resend codes (${changeEmailCountdown}s)` : 'Resend codes'}
                </button>
              </div>
              {otpError && <p className="text-xs font-medium text-red-500">{otpError}</p>}
              {otpInfo && <p className="text-xs font-medium text-brand">{otpInfo}</p>}
              <button
                type="submit"
                disabled={
                  otpLoading ||
                  (!changeEmailOldVerified && changeEmailOldCode.length < 6) ||
                  (!changeEmailNewVerified && changeEmailNewCode.length < 6)
                }
                className="w-full rounded-xl bg-brand hover:bg-brand-dark disabled:opacity-50 text-white py-3 text-sm font-semibold transition"
              >
                {otpLoading ? 'Verifying...' : 'Verify & Update Email'}
              </button>
            </form>
          ) : (
          <form
            onSubmit={handleAuthSubmit}
            className="space-y-3.5"
          >
            {authMode === 'signup' && (
              <input
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="Full Name"
                className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 text-sm"
              />
            )}
            <div>
              <input
                type="email"
                value={email}
                onChange={(e) => {
                  setEmail(e.target.value);
                  if (authEmailError) setAuthEmailError(null);
                }}
                placeholder={authMode === 'change_email' ? 'Current email address' : 'Email address'}
                className={`w-full rounded-xl border bg-transparent px-4 py-3 text-sm ${
                  authEmailError && (authMode === 'signup' || authMode === 'forgot' || authMode === 'change_email')
                    ? 'border-red-500'
                    : 'border-slate-300 dark:border-navy-outline'
                }`}
              />
              {authEmailError && (authMode === 'signup' || authMode === 'forgot' || authMode === 'change_email') && (
                <p className="text-xs font-medium text-red-500 mt-1">{authEmailError}</p>
              )}
              {authMode === 'login' && (
                <div className="flex justify-end mt-1.5">
                  <button
                    type="button"
                    onClick={() => {
                      setAuthEmailError(null);
                      setOtpError(null);
                      setOtpInfo(null);
                      setAuthMode('change_email');
                    }}
                    className="text-xs text-brand font-semibold hover:underline"
                  >
                    Change email?
                  </button>
                </div>
              )}
            </div>
            {authMode === 'signup' && (
              <div className="relative">
                <input
                  type="tel"
                  maxLength={11}
                  value={phone}
                  onChange={(e) => setPhone(e.target.value)}
                  placeholder="Nigerian Phone (up to 11 chars)"
                  className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 pr-24 text-sm font-mono"
                />
                <div className="absolute right-3 top-1/2 -translate-y-1/2">
                  <NetworkPill network={detectedAuthNet} />
                </div>
              </div>
            )}
            {authMode !== 'forgot' && (
              <div>
                <input
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Password"
                  className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 text-sm"
                />
                {authMode === 'login' && (
                  <div className="flex justify-end mt-1.5">
                    <button
                      type="button"
                      onClick={() => setAuthMode('forgot')}
                      className="text-xs text-brand font-semibold hover:underline"
                    >
                      Reset password?
                    </button>
                  </div>
                )}
              </div>
            )}
            {authMode === 'signup' && (
              <div>
                <input
                  type="password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  placeholder="Confirm Password"
                  className={`w-full rounded-xl border bg-transparent px-4 py-3 text-sm ${
                    confirmPassword && confirmPassword !== password
                      ? 'border-red-500'
                      : 'border-slate-300 dark:border-navy-outline'
                  }`}
                />
                {confirmPassword && confirmPassword !== password && (
                  <p className="text-xs text-red-500 mt-1">Passwords do not match.</p>
                )}
              </div>
            )}
            {authMode === 'change_email' && (
              <input
                type="email"
                value={newChangeEmail}
                onChange={(e) => setNewChangeEmail(e.target.value)}
                placeholder="New email address"
                className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 text-sm"
              />
            )}
            {authMode === 'change_email' && otpError && otpError !== authEmailError && (
              <p className="text-xs font-medium text-red-500">{otpError}</p>
            )}
            {authMode === 'login' && otpInfo && (
              <p className="text-xs font-medium text-brand">{otpInfo}</p>
            )}
            <button
              type="submit"
              disabled={authLoading}
              className="w-full rounded-xl bg-brand hover:bg-brand-dark disabled:opacity-50 text-white py-3 text-sm font-semibold transition"
            >
              {authLoading
                ? 'Please wait...'
                : authMode === 'login'
                ? 'Sign In'
                : authMode === 'signup'
                ? 'Create Account'
                : authMode === 'change_email'
                ? 'Send Verification Code'
                : 'Send Reset Code'}
            </button>
          </form>
          )}
          <div className="flex justify-center items-center gap-1.5 text-xs pt-2">
            {authMode === 'login' ? (
              <>
                <span className="text-slate-500 dark:text-slate-400">Don&apos;t have an account?</span>
                <button
                  type="button"
                  onClick={() => {
                    setAuthEmailError(null);
                    setAuthMode('signup');
                  }}
                  className="text-brand font-bold hover:underline"
                >
                  Create account
                </button>
              </>
            ) : authMode === 'signup' ? (
              <>
                <span className="text-slate-500 dark:text-slate-400">Already have an account?</span>
                <button
                  type="button"
                  onClick={() => {
                    setAuthEmailError(null);
                    setAuthMode('login');
                  }}
                  className="text-brand font-bold hover:underline"
                >
                  Sign in
                </button>
              </>
            ) : (
              <button
                type="button"
                onClick={() => {
                  const staleToken = changeEmailToken;
                  setPendingSignIn(null);
                  setChangeEmailToken(null);
                  setChangeEmailOldVerified(false);
                  setChangeEmailNewVerified(false);
                  setChangeEmailOldCode('');
                  setChangeEmailNewCode('');
                  setChangeEmailCountdown(0);
                  setOtpError(null);
                  setOtpInfo(null);
                  setAuthEmailError(null);
                  setAuthMode('login');
                  signOutTempEmailChangeToken(staleToken);
                }}
                className="text-brand font-bold hover:underline"
              >
                Back to Sign In
              </button>
            )}
          </div>
          {(authMode === 'login' || authMode === 'signup') && (
            <p className="text-center text-[11px] text-slate-400 dark:text-slate-500 pt-1">
              {SUPPORT_INFO.footer}
            </p>
          )}
          </div>
        </div>
        {toast && <ToastBanner message={toast} />}
      </div>
    );
  }

  if (stage === 'create_pin') {
    return (
      <div className="min-h-screen flex items-center justify-center p-6">
        <form
          onSubmit={async (e) => {
            e.preventDefault();
            setPinError(null);
            if (newPin.length !== 4 || newPin !== confirmPin) {
              const msg = 'Enter matching 4-digit PINs.';
              setPinError(msg);
              return showToast(msg);
            }
            if (!user?.id) {
              const msg = 'Session expired. Please sign in again.';
              setPinError(msg);
              return showToast(msg);
            }
            setPinBusy(true);
            const hashed = await hashTransactionPin(newPin);
            const saveRes = await saveTransactionPinHash(user.id, hashed);
            setPinBusy(false);
            if (!saveRes.ok) {
              const msg = saveRes.error ?? 'Could not save transaction PIN.';
              setPinError(msg);
              return showToast(msg);
            }
            setTransactionPinHash(hashed);
            setNewPin('');
            setConfirmPin('');
            setStage('app');
          }}
          className="w-full max-w-sm rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4 text-center"
        >
          <div className="flex justify-center"><DrDataLogo size={52} /></div>
          <h2 className="text-xl font-bold">Create 4-Digit Transaction PIN</h2>
          <p className="text-xs text-slate-500">Required to authorize airtime, data, and bill orders.</p>
          <input
            type="password"
            inputMode="numeric"
            maxLength={4}
            value={newPin}
            onChange={(e) => {
              setNewPin(e.target.value.replace(/\D/g, '').slice(0, 4));
              setPinError(null);
            }}
            placeholder="New PIN"
            className="w-full text-center tracking-[0.4em] rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 font-mono"
          />
          <input
            type="password"
            inputMode="numeric"
            maxLength={4}
            value={confirmPin}
            onChange={(e) => {
              setConfirmPin(e.target.value.replace(/\D/g, '').slice(0, 4));
              setPinError(null);
            }}
            placeholder="Confirm PIN"
            className="w-full text-center tracking-[0.4em] rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 font-mono"
          />
          {pinError && <p className="text-xs text-red-500">{pinError}</p>}
          <button
            type="submit"
            disabled={pinBusy}
            className="w-full rounded-xl bg-brand disabled:opacity-60 text-white py-3 text-sm font-semibold"
          >
            {pinBusy ? 'Saving PIN...' : 'Save PIN & Enter Dashboard'}
          </button>
        </form>
        {toast && <ToastBanner message={toast} />}
      </div>
    );
  }

  if (stage === 'enter_pin') {
    return (
      <div className="min-h-screen flex items-center justify-center p-6">
        <form
          onSubmit={async (e) => {
            e.preventDefault();
            setPinError(null);
            if (entryPin.length !== 4) {
              setPinError('Enter your 4-digit Transaction PIN.');
              return;
            }
            setPinBusy(true);
            const ok = await verifyTransactionPinHash(entryPin, transactionPinHash);
            setPinBusy(false);
            if (!ok) {
              setPinError('Incorrect Transaction PIN.');
              setEntryPin('');
              return;
            }
            setEntryPin('');
            setStage('app');
          }}
          className="w-full max-w-sm rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4 text-center"
        >
          <div className="flex justify-center"><DrDataLogo size={52} /></div>
          <h2 className="text-xl font-bold">Enter Transaction PIN</h2>
          <p className="text-xs text-slate-500">Enter your existing 4-digit PIN to access your account.</p>
          <input
            type="password"
            inputMode="numeric"
            maxLength={4}
            autoFocus
            value={entryPin}
            onChange={(e) => {
              setEntryPin(e.target.value.replace(/\D/g, '').slice(0, 4));
              setPinError(null);
            }}
            placeholder="••••"
            className="w-full text-center tracking-[0.5em] text-xl rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 font-mono"
          />
          <div className="flex justify-end -mt-2">
            <button
              type="button"
              onClick={() =>
                openForgotPin(() => {
                  setEntryPin('');
                  setPinError(null);
                })
              }
              className="min-h-[36px] px-1 text-xs font-semibold text-brand hover:underline"
            >
              Forgot PIN?
            </button>
          </div>
          {pinError && <p className="text-xs text-red-500">{pinError}</p>}
          <button
            type="submit"
            disabled={pinBusy}
            className="w-full rounded-xl bg-brand disabled:opacity-60 text-white py-3 text-sm font-semibold"
          >
            {pinBusy ? 'Verifying...' : 'Unlock Account'}
          </button>
        </form>
        {forgotPinModalNode}
        {toast && <ToastBanner message={toast} />}
      </div>
    );
  }

  if (locked && user) {
    return (
      <ForgotPinContext.Provider value={forgotPinContextValue}>
        <WebAppLockScreen
          userName={user.fullName || 'User'}
          lockedUntilMs={appLockLockedUntilMs}
          errorMessage={appLockError}
          infoMessage={appLockInfo}
          onUnlockPin={async (pin) => {
            const ok = await verifyAppLockPin(pin);
            if (ok) {
              hiddenAtRef.current = 0;
              setLocked(false);
              setAppLockError(null);
              setAppLockInfo(null);
            }
            return ok;
          }}
          onOpenForgotPin={openForgotPin}
          onClearMessages={() => {
            setAppLockError(null);
            setAppLockInfo(null);
          }}
          onLogout={async () => {
            await gw('/auth/v1/logout', { method: 'POST', skipRefresh: true });
            clearSessionTokens();
            setSessionSignedInAt(null);
            setRecoveryAccessToken(null);
            setRecoveryRefreshToken(null);
            setTransactionPinHash('');
            setTransactions([]);
            setHistoryError(null);
            setPinError(null);
            setLocked(false);
            setAppLockError(null);
            setAppLockInfo(null);
            hiddenAtRef.current = 0;
            setUser(null);
            setAuthMode('login');
            setStage('auth');
          }}
        />
        {forgotPinModalNode}
        {toast && <ToastBanner message={toast} />}
      </ForgotPinContext.Provider>
    );
  }

  return (
    <ForgotPinContext.Provider value={forgotPinContextValue}>
    <div className="min-h-screen flex bg-[#F7F9FC] dark:bg-[#0A192F]">
      {/* Desktop Sidebar */}
      <aside className="hidden lg:flex flex-col w-64 shrink-0 border-r border-slate-200 dark:border-navy-outline bg-white dark:bg-navy-surface">
        <div className="p-5 flex items-center gap-3 border-b border-slate-200 dark:border-navy-outline">
          <DrDataLogo size={38} />
          <div>
            <div className="font-extrabold text-base leading-tight">Dr Data</div>
            <div className="text-[11px] text-slate-500">VTU &amp; Bill Payments</div>
          </div>
        </div>
        <nav className="flex-1 p-3 space-y-1">
          {navItems.map((item) => (
            <button
              key={item.id}
              onClick={() => setPage(item.id)}
              className={`w-full flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-sm font-medium transition ${
                page === item.id
                  ? 'bg-brand-light dark:bg-brand-dark/40 text-brand font-semibold'
                  : 'text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-navy-card'
              }`}
            >
              {item.icon}
              {item.label}
            </button>
          ))}
        </nav>
        <div className="p-4 text-[11px] text-slate-400 border-t border-slate-200 dark:border-navy-outline">
          {SUPPORT_INFO.footer}
        </div>
      </aside>

      {/* Collapsible Mobile Drawer */}
      {drawerOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="fixed inset-0 bg-slate-950/50" onClick={() => setDrawerOpen(false)} />
          <div className="relative z-10 w-72 bg-white dark:bg-navy-surface h-full flex flex-col p-4">
            <div className="flex items-center justify-between pb-4 border-b border-slate-200 dark:border-navy-outline">
              <div className="flex items-center gap-2.5">
                <DrDataLogo size={34} />
                <span className="font-extrabold">Dr Data</span>
              </div>
              <button onClick={() => setDrawerOpen(false)} className="p-1.5 rounded-lg">
                <X className="w-5 h-5" />
              </button>
            </div>
            <nav className="flex-1 py-3 space-y-1">
              {navItems.map((item) => (
                <button
                  key={item.id}
                  onClick={() => {
                    setPage(item.id);
                    setDrawerOpen(false);
                  }}
                  className={`w-full flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-sm font-medium ${
                    page === item.id
                      ? 'bg-brand-light dark:bg-brand-dark/40 text-brand font-semibold'
                      : 'text-slate-600 dark:text-slate-300'
                  }`}
                >
                  {item.icon}
                  {item.label}
                </button>
              ))}
            </nav>
            <div className="text-[11px] text-slate-400 pt-3 border-t border-slate-200 dark:border-navy-outline">
              {SUPPORT_INFO.footer}
            </div>
          </div>
        </div>
      )}

      {/* Main Column */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Sticky Top Bar */}
        <header className="sticky top-0 z-30 h-16 border-b border-slate-200 dark:border-navy-outline bg-white/90 dark:bg-navy-surface/90 backdrop-blur px-4 sm:px-6 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <button
              onClick={() => setDrawerOpen(true)}
              className="lg:hidden p-2 rounded-lg hover:bg-slate-100 dark:hover:bg-navy-card"
              aria-label="Open menu"
            >
              <Menu className="w-5 h-5" />
            </button>
            {user && (
              <button
                onClick={() => setPage('security')}
                title="Profile & Security"
                aria-label="Open profile and security"
                className="relative w-9 h-9 rounded-full bg-gradient-to-b from-[#10B981] to-[#0E7490] text-white flex items-center justify-center font-bold text-xs overflow-visible border border-white/90 shrink-0"
              >
                <span className="w-full h-full rounded-full overflow-hidden flex items-center justify-center">
                  {user.avatarUrl && !headerAvatarFailed ? (
                    <img
                      src={user.avatarUrl}
                      alt={user.fullName}
                      onError={() => setHeaderAvatarFailed(true)}
                      className="w-full h-full object-cover"
                    />
                  ) : (
                    user.fullName
                      .trim()
                      .split(/\s+/)
                      .slice(0, 2)
                      .map((p) => p.charAt(0).toUpperCase())
                      .join('') || 'DD'
                  )}
                </span>
                <span className="absolute -bottom-0.5 -right-0.5 w-4 h-4 rounded-full bg-[#10B981] text-white flex items-center justify-center border border-white dark:border-navy-surface">
                  <Camera className="w-2.5 h-2.5" />
                </span>
              </button>
            )}
            <span className="font-bold text-sm sm:text-base capitalize">{page === 'home' ? 'Dashboard' : page}</span>
          </div>
          <div className="flex items-center gap-2">
            <button
              onClick={() => setDarkMode(!darkMode)}
              className="p-2 rounded-lg hover:bg-slate-100 dark:hover:bg-navy-card"
              aria-label="Toggle theme"
            >
              {darkMode ? <Sun className="w-4 h-4" /> : <Moon className="w-4 h-4" />}
            </button>
            <button
              onClick={handleLockAppNow}
              disabled={appLockMode === 'off' || !transactionPinHash}
              className="p-2 rounded-lg hover:bg-slate-100 dark:hover:bg-navy-card disabled:opacity-40 disabled:cursor-not-allowed"
              title={appLockMode === 'off' ? 'Turn on App Lock first' : 'Lock App Now'}
              aria-label={appLockMode === 'off' ? 'Turn on App Lock first' : 'Lock App Now'}
            >
              <Lock className="w-4 h-4" />
            </button>
            <button
              onClick={() => showToast('All alerts are up to date')}
              className="p-2 rounded-lg hover:bg-slate-100 dark:hover:bg-navy-card"
              aria-label="Notifications"
            >
              <Bell className="w-4 h-4" />
            </button>
          </div>
        </header>

        <main className="flex-1 p-4 sm:p-6 lg:p-8 max-w-6xl w-full mx-auto space-y-6">
          {page === 'home' && user && (
            <>
              <div className="grid lg:grid-cols-3 gap-5">
                <div
                  className="lg:col-span-2 relative overflow-hidden rounded-3xl text-white p-7 flex flex-col justify-between gap-6 shadow-xl bg-cover bg-center border border-white/15"
                  style={{ backgroundImage: 'url(/wallet-hero-bg.jpg)' }}
                >
                  <div className="absolute inset-0 bg-gradient-to-b from-black/20 to-black/50 pointer-events-none" />
                  <div className="relative flex items-start justify-between">
                    <div>
                      <span className="text-[11px] tracking-[0.14em] uppercase text-white/75 font-semibold">
                        Total Balance
                      </span>
                      <div className="text-4xl font-extrabold font-mono font-tabular mt-1">
                        {balanceHidden ? '₦ •••••••' : formatNaira(user.walletBalance)}
                      </div>
                    </div>
                    <div className="flex items-center gap-1">
                      <button
                        onClick={() => setBalanceHidden(!balanceHidden)}
                        className="p-2.5 rounded-full bg-white/15 hover:bg-white/25 backdrop-blur"
                        aria-label="Toggle balance visibility"
                      >
                        {balanceHidden ? <Eye className="w-4 h-4" /> : <EyeOff className="w-4 h-4" />}
                      </button>
                      <button
                        type="button"
                        onClick={() => void handleRefreshWallet()}
                        disabled={isRefreshingWallet}
                        aria-label="Refresh wallet balance"
                        title="Refresh wallet balance"
                        className="w-11 h-11 min-w-[44px] min-h-[44px] rounded-full bg-transparent hover:bg-white/10 inline-flex items-center justify-center transition disabled:opacity-65 disabled:cursor-not-allowed"
                      >
                        <RotateCw
                          className={`w-5 h-5 text-white ${isRefreshingWallet ? 'animate-spin' : ''}`}
                        />
                      </button>
                    </div>
                  </div>
                  <div className="relative flex flex-wrap items-center justify-between gap-3">
                    <span className="px-3 py-1 rounded-full bg-amber-400/20 border border-amber-300/40 text-amber-100 text-xs font-semibold">
                      Cashback: {balanceHidden ? '••••' : formatNaira(user.cashbackBalance)}
                    </span>
                    <div className="flex gap-2">
                      <button
                        onClick={() => setPage('dynamic')}
                        className="inline-flex items-center gap-1.5 rounded-xl bg-white text-[#1E3A8A] px-4 py-2 text-sm font-bold shadow-sm"
                      >
                        <Plus className="w-4 h-4" /> Fund Wallet
                      </button>
                    </div>
                  </div>
                </div>

                <div className="rounded-3xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 flex flex-col justify-between gap-3">
                  <div className="text-xs font-semibold text-brand">Permanent Virtual Account</div>
                  <div className="text-2xl font-extrabold font-mono">
                    {hasActivePermanentAccount(user)
                      ? user.permAccountNumber
                      : !user.permanentAccountLoaded
                        ? 'Checking account...'
                        : 'Not created yet'}
                  </div>
                  <div className="text-xs text-slate-500">
                    {user.permBankName || 'Dedicated Virtual Account'} • {user.permAccountName || `Dr Data / ${user.fullName}`}
                    {hasActivePermanentAccount(user) && user.vaStatus ? ` • ${user.vaStatus}` : ''}
                  </div>
                  {permanentError && (
                    <div className="text-xs font-medium text-red-600 dark:text-red-400">{permanentError}</div>
                  )}
                  <div className="flex gap-2">
                    {hasActivePermanentAccount(user) ? (
                      <button
                        onClick={() => {
                          navigator.clipboard?.writeText(user.permAccountNumber);
                          showToast('Permanent account copied');
                        }}
                        className="flex-1 inline-flex items-center justify-center gap-1.5 rounded-xl border border-slate-300 dark:border-navy-outline py-2 text-xs font-semibold hover:bg-slate-50 dark:hover:bg-navy-card"
                      >
                        <Copy className="w-3.5 h-3.5" /> Copy
                      </button>
                    ) : user.permanentAccountLoaded ? (
                      <button
                        disabled={isCreatingPermanent}
                        onClick={() => handleCreatePermanentAccount()}
                        className="flex-1 inline-flex items-center justify-center gap-1.5 rounded-xl bg-brand text-white py-2 text-xs font-semibold hover:opacity-90 disabled:opacity-60"
                      >
                        <Building2 className="w-3.5 h-3.5" />
                        {isCreatingPermanent ? 'Creating...' : 'Create Permanent Account'}
                      </button>
                    ) : null}
                    <button
                      onClick={() => setPage('dynamic')}
                      className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-slate-300 dark:border-navy-outline px-3 py-2 text-xs font-semibold hover:bg-slate-50 dark:hover:bg-navy-card"
                    >
                      Manage
                    </button>
                  </div>
                </div>
              </div>

              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                {[
                  { label: 'Airtime', icon: <Smartphone className="w-5 h-5" />, action: () => setPage('airtime') },
                  { label: 'Data Bundles', icon: <Wifi className="w-5 h-5" />, action: () => setPage('data') },
                  { label: 'Electricity', icon: <Zap className="w-5 h-5" />, action: () => { setBillsTab('electricity'); setPage('bills'); } },
                  { label: 'Cable TV', icon: <Tv className="w-5 h-5" />, action: () => { setBillsTab('cable'); setPage('bills'); } },
                  { label: 'Education', icon: <GraduationCap className="w-5 h-5" />, action: () => { setBillsTab('education'); setPage('bills'); } },
                  { label: 'Dynamic Acct', icon: <Building2 className="w-5 h-5" />, action: () => setPage('dynamic') },
                  { label: 'Dev Forum', icon: <Code2 className="w-5 h-5" />, action: () => setPage('forum') },
                  { label: 'History', icon: <Receipt className="w-5 h-5" />, action: () => setPage('history') },
                ].map((q) => (
                  <button
                    key={q.label}
                    onClick={q.action}
                    className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline hover:border-brand p-4 flex flex-col items-center gap-2 transition"
                  >
                    <div className="w-10 h-10 rounded-full bg-brand-light dark:bg-brand-dark/40 text-brand flex items-center justify-center">
                      {q.icon}
                    </div>
                    <span className="text-xs font-semibold">{q.label}</span>
                  </button>
                ))}
              </div>

              <div className="grid lg:grid-cols-3 gap-6">
                <div className="lg:col-span-2 rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-5 space-y-3">
                  <div className="flex items-center justify-between">
                    <h3 className="font-bold">Recent Transactions</h3>
                    <button onClick={() => setPage('history')} className="text-xs font-semibold text-brand">
                      View All
                    </button>
                  </div>
                  {displayTransactions.length === 0 ? (
                    <p className="text-sm text-slate-500 py-8 text-center">
                      No transactions yet. Try buying airtime, data, or paying a bill.
                    </p>
                  ) : (
                    displayTransactions.slice(0, 5).map((tx) => {
                      const planHint = tx.extraFields?.find(
                        (f) => f.label.toLowerCase() === 'plan' && f.value.trim(),
                      )?.value.trim();
                      const showPlanHint =
                        planHint && !(tx.title || '').toLowerCase().includes(planHint.split(' (')[0].toLowerCase())
                          ? planHint
                          : undefined;
                      const subtitle = [showPlanHint, tx.recipient].filter(Boolean).join(' • ');
                      return (
                        <div
                          key={tx.listKey || tx.orderId || tx.reference || tx.id}
                          onClick={() => setActiveReceipt(tx)}
                          className="cursor-pointer rounded-xl hover:bg-slate-50 dark:hover:bg-navy-card p-3 flex items-center gap-3"
                        >
                          {tx.provider && <ProviderBadge code={tx.provider} size="sm" />}
                          <div className="flex-1 min-w-0">
                            <div className="font-semibold text-sm truncate">{tx.title || 'Transaction'}</div>
                            {subtitle && <div className="text-xs text-slate-500 truncate">{subtitle}</div>}
                          </div>
                          <div className="font-bold text-sm font-tabular">
                            {(tx.serviceType || '').toUpperCase() === 'WALLET_FUNDING' ? '+' : '-'}
                            {formatNaira(tx.amount)}
                          </div>
                        </div>
                      );
                    })
                  )}
                </div>

                <CustomerSupportCard onToast={showToast} />
              </div>
            </>
          )}

          {page === 'airtime' && user && (
            <AirtimeView
              defaultPhone={user.phone}
              airtimeRates={vtuCatalog.airtimeRates}
              isLoadingPrices={isLoadingPrices}
              priceError={priceError}
              onRefresh={refreshLivePrices}
              verifyPin={verifyPin}
              onPurchase={executePurchase}
            />
          )}
          {page === 'data' && user && (
            <DataView
              defaultPhone={user.phone}
              plans={vtuCatalog.dataPlans}
              isLoadingPrices={isLoadingPrices}
              priceError={priceError}
              onRefresh={refreshLivePrices}
              verifyPin={verifyPin}
              onPurchase={executePurchase}
            />
          )}
          {page === 'bills' && (
            <BillsView
              initialTab={billsTab}
              cablePlans={vtuCatalog.cablePlans}
              examProducts={vtuCatalog.examProducts}
              electricityRates={vtuCatalog.electricityRates}
              isLoadingPrices={isLoadingPrices}
              priceError={priceError}
              onRefresh={refreshLivePrices}
              verifyPin={verifyPin}
              onPurchase={executePurchase}
            />
          )}
          {page === 'dynamic' && user && (
            <DynamicAccountView
              permanentAccount={
                hasActivePermanentAccount(user)
                  ? {
                      bank: user.permBankName || 'Dedicated Virtual Account',
                      number: user.permAccountNumber,
                      name: user.permAccountName || `Dr Data / ${user.fullName}`,
                      status: user.vaStatus,
                    }
                  : null
              }
              permanentAccountLoaded={Boolean(user.permanentAccountLoaded)}
              dynamicAccount={dynamicAccount}
              isCreatingPermanent={isCreatingPermanent}
              permanentError={permanentError}
              isCreatingDynamic={isCreatingDynamic}
              dynamicError={dynamicError}
              onCreatePermanent={handleCreatePermanentAccount}
              onGenerate={handleGenerateDynamicAccount}
              onPreviewCredit={creditWallet}
              onToast={showToast}
            />
          )}
          {page === 'history' && user && (
            <HistoryView
              transactions={displayTransactions}
              isLoading={isLoadingHistory}
              error={historyError}
              onRefresh={() => {
                if (user.id) void refreshHistoryFromDatabase(user.id);
              }}
              onOpenReceipt={setActiveReceipt}
            />
          )}
          {page === 'forum' && user && (
            <DevForumView
              apiKeyInfo={apiKeyInfo}
              isLoadingApiKeyInfo={isLoadingApiKeyInfo}
              isGeneratingApiKey={isGeneratingApiKey}
              apiKeyError={apiKeyError}
              onFetchApiKeyInfo={async () => {
                setIsLoadingApiKeyInfo(true);
                setApiKeyError(null);
                const res = await getMyApiKeyInfo();
                setIsLoadingApiKeyInfo(false);
                if (!res.ok) {
                  setApiKeyError(res.error ?? 'Could not load API key status.');
                  return res;
                }
                setApiKeyInfo(res.info);
                return res;
              }}
              onRevealApiKey={async () => {
                const res = await revealApiKey();
                if (!res.ok) {
                  setApiKeyError(res.error ?? 'Could not load API key.');
                }
                return res;
              }}
              webhookUrl={webhookUrl}
              dailyCalls={dailyCalls}
              currentUserId={user.id ?? ''}
              currentUserAvatarUrl={user.avatarUrl}
              currentUserName={user.fullName}
              onGenerateKey={async () => {
                setIsGeneratingApiKey(true);
                setApiKeyError(null);
                const res = await gw(EDGE_FUNCTIONS.generateApiKey, {
                  method: 'POST',
                  body: {},
                });
                setIsGeneratingApiKey(false);
                if (!res.ok) {
                  const msg = res.error ?? 'Could not generate API key.';
                  setApiKeyError(msg);
                  showToast(msg);
                  return false;
                }
                const key = parseApiKeyResponse(res.data, res.rawText);
                if (!key) {
                  const msg = 'Server did not return an API key. Please try again.';
                  setApiKeyError(msg);
                  showToast(msg);
                  return false;
                }
                return true;
              }}
              onSaveWebhook={(u) => {
                setWebhookUrl(u);
                showToast('Webhook URL saved');
              }}
              onToast={showToast}
            />
          )}
          {page === 'security' && user && (
            <SecurityView
              user={user}
              darkMode={darkMode}
              appLockMode={appLockMode}
              hasTransactionPin={Boolean(transactionPinHash)}
              appLockLockedUntilMs={appLockLockedUntilMs}
              appLockError={appLockError}
              isCreatingPermanent={isCreatingPermanent}
              permanentError={permanentError}
              isUploadingAvatar={isUploadingAvatar}
              avatarError={avatarError}
              onBack={() => setPage('home')}
              onCreatePermanent={handleCreatePermanentAccount}
              onToggleDark={() => setDarkMode(!darkMode)}
              onLockNow={handleLockAppNow}
              onSetAppLockMode={(mode) => {
                writeAppLockMode(user.id, mode);
                setAppLockMode(mode);
                if (mode === 'off') setLocked(false);
                setAppLockError(null);
                setAppLockInfo(null);
                showToast(mode === 'off' ? 'App Lock turned off.' : 'App Lock set to PIN.');
              }}
              onVerifyPinWithLockout={verifyAppLockPin}
              onCreatePinForAppLock={async (pinVal, confirmVal) => {
                if (pinVal.length !== 4 || !/^\d{4}$/.test(pinVal)) {
                  return 'PIN must be exactly 4 digits.';
                }
                if (pinVal !== confirmVal) {
                  return 'PIN confirmation does not match.';
                }
                if (!user.id) return 'Session expired. Please sign in again.';
                const hashed = await hashTransactionPin(pinVal);
                const saveRes = await saveTransactionPinHash(user.id, hashed);
                if (!saveRes.ok) {
                  return saveRes.error ?? 'Could not save transaction PIN.';
                }
                setTransactionPinHash(hashed);
                showToast('4-digit Transaction PIN saved.');
                return null;
              }}
              onClearAppLockError={() => setAppLockError(null)}
              onChangePin={async (oldP, newP) => {
                if (!user.id) return showToast('Session expired. Please sign in again.');
                if (newP.length !== 4) return showToast('New PIN must be exactly 4 digits.');
                const oldOk = await verifyTransactionPinHash(oldP, transactionPinHash);
                if (!oldOk) {
                  return showToast('Current PIN is incorrect.');
                }
                const hashed = await hashTransactionPin(newP);
                const saveRes = await saveTransactionPinHash(user.id, hashed);
                if (!saveRes.ok) {
                  return showToast(saveRes.error ?? 'Could not update transaction PIN.');
                }
                setTransactionPinHash(hashed);
                showToast('Transaction PIN updated');
              }}
              onUploadAvatarFile={async (file) => {
                if (!user.id) {
                  const msg = 'Please sign in again to upload a profile picture.';
                  setAvatarError(msg);
                  return showToast(msg);
                }
                const hadAvatar = Boolean(user.avatarUrl);
                setIsUploadingAvatar(true);
                setAvatarError(null);
                const res = await uploadAvatar(user.id, file);
                setIsUploadingAvatar(false);
                if (!res.ok) {
                  setAvatarError(res.error);
                  return showToast(res.error);
                }
                setUser((prev) => (prev ? { ...prev, avatarUrl: res.url } : prev));
                showToast(hadAvatar ? 'Profile picture updated' : 'Profile picture added');
              }}
              onRemoveAvatar={async () => {
                if (!user.id) return showToast('Please sign in again to remove your profile picture.');
                setIsUploadingAvatar(true);
                setAvatarError(null);
                const res = await removeAvatar(user.id);
                setIsUploadingAvatar(false);
                if (!res.ok) {
                  const msg = res.error ?? 'Could not remove profile picture.';
                  setAvatarError(msg);
                  return showToast(msg);
                }
                setUser((prev) => (prev ? { ...prev, avatarUrl: undefined } : prev));
                showToast('Profile picture removed');
              }}
              onEmailUpdated={(confirmedEmail) => {
                setUser({ ...user, email: confirmedEmail });
              }}
              onDeleteAccount={async () => {
                const res = await gw(EDGE_FUNCTIONS.deleteUserAccount, {
                  method: 'POST',
                  body: {},
                  skipOfflineCheck: true,
                });
                if (!res.ok) return showToast(res.error ?? 'Could not delete account.');
                clearSessionTokens();
                clearAppLockData(user.id);
                setSessionSignedInAt(null);
                setRecoveryAccessToken(null);
                setRecoveryRefreshToken(null);
                setTransactionPinHash('');
                setTransactions([]);
                setHistoryError(null);
                setPinError(null);
                setLocked(false);
                setAppLockMode('off');
                setAppLockFailedAttempts(0);
                setAppLockLockedUntilMs(0);
                setAppLockError(null);
                setAppLockInfo(null);
                hiddenAtRef.current = 0;
                setUser(null);
                setAuthMode('login');
                setStage('auth');
                showToast('Account deleted successfully.');
              }}
              onLogout={async () => {
                await gw('/auth/v1/logout', { method: 'POST', skipRefresh: true });
                clearSessionTokens();
                setSessionSignedInAt(null);
                setRecoveryAccessToken(null);
                setRecoveryRefreshToken(null);
                setTransactionPinHash('');
                setTransactions([]);
                setHistoryError(null);
                setPinError(null);
                setLocked(false);
                setAppLockError(null);
                setAppLockInfo(null);
                hiddenAtRef.current = 0;
                setUser(null);
                setAuthMode('login');
                setStage('auth');
              }}
              onToast={showToast}
            />
          )}
        </main>

        <footer className="border-t border-slate-200 dark:border-navy-outline px-6 py-4 text-center text-xs text-slate-400">
          {SUPPORT_INFO.footer}
        </footer>
      </div>



      {isPurchasingVtu && (
        <div
          role="status"
          aria-live="polite"
          aria-label="Processing VTU purchase"
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/30"
        >
          <div className="relative w-[78px] h-[78px] rounded-full bg-[#0C1A33]/90 shadow-2xl flex items-center justify-center">
            <svg className="absolute inset-[6px] w-[66px] h-[66px] animate-spin" viewBox="0 0 66 66">
              <circle
                cx="33"
                cy="33"
                r="29"
                fill="none"
                stroke="#3B82F6"
                strokeOpacity="0.24"
                strokeWidth="4"
              />
              <path
                d="M33 4 A29 29 0 0 1 60.2 22.8"
                fill="none"
                stroke="#3B82F6"
                strokeWidth="4"
                strokeLinecap="round"
              />
            </svg>
            <img
              src="/dr-data-icon.png"
              alt="Dr Data"
              className="w-[46px] h-[46px] rounded-full object-cover"
            />
          </div>
        </div>
      )}

      {displayReceipt && (
        <ReceiptModal tx={displayReceipt} onClose={() => setActiveReceipt(null)} onToast={showToast} />
      )}
      {walletToast && (
        <div
          role="status"
          aria-live="polite"
          className="fixed bottom-20 lg:bottom-8 left-1/2 -translate-x-1/2 z-50 flex items-center gap-3 rounded-[18px] bg-[#1B2228]/95 text-white px-4 py-3 text-sm font-medium shadow-2xl max-w-[calc(100vw-2.5rem)]"
        >
          <img
            src="/dr-data-icon.png"
            alt="Dr Data Logo"
            className="w-7 h-7 rounded-lg object-cover shrink-0"
          />
          <span>{walletToast}</span>
        </div>
      )}
      {forgotPinModalNode}
      {toast && <ToastBanner message={toast} />}
    </div>
    </ForgotPinContext.Provider>
  );
}

const ToastBanner: React.FC<{ message: string }> = ({ message }) => (
  <div className="fixed bottom-5 right-5 z-50 rounded-xl bg-slate-900 dark:bg-brand text-white px-4 py-2.5 text-xs font-semibold shadow-xl">
    {message}
  </div>
);

export default App;
