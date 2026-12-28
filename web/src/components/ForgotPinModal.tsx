import React, { createContext, useContext, useEffect, useState } from 'react';
import { Loader2, LockKeyhole, MailCheck, ShieldCheck, X } from 'lucide-react';
import {
  type GatewayUser,
  gw,
  hashTransactionPin,
  saveTransactionPinHash,
} from '../lib/gateway';

export interface ForgotPinContextValue {
  openForgotPin: (onSuccess?: () => void) => void;
  isForgotPinOpen: boolean;
}

export const ForgotPinContext = createContext<ForgotPinContextValue | null>(null);

export function useForgotPin(): ForgotPinContextValue | null {
  return useContext(ForgotPinContext);
}

/** Masks an email like d••••l@gmail.com so the full address is never displayed. */
export function maskEmailAddress(email: string): string {
  const clean = email.trim();
  const at = clean.indexOf('@');
  if (at <= 0 || at === clean.length - 1) return 'your email';
  const local = clean.slice(0, at);
  const domain = clean.slice(at);
  let maskedLocal = '••••';
  if (local.length === 2) {
    maskedLocal = `${local[0]}••••`;
  } else if (local.length > 2) {
    maskedLocal = `${local[0]}••••${local[local.length - 1]}`;
  }
  return `${maskedLocal}${domain}`;
}

export interface ForgotPinSecurityState {
  failedAttempts: number;
  lockedUntilMs: number;
  resendAvailableAtMs: number;
}

type ForgotPinStep = 'send' | 'verify' | 'set_pin';

interface ForgotPinModalProps {
  open: boolean;
  userId?: string;
  securityState: ForgotPinSecurityState;
  onUpdateSecurityState: (next: ForgotPinSecurityState) => void;
  onPinResetSuccess: (savedHash: string) => void;
  onCompletedCallback: () => void;
  onClose: () => void;
}

const MAX_WRONG_ATTEMPTS = 5;
const LOCKOUT_MS = 15 * 60 * 1000;
const RESEND_COOLDOWN_MS = 60 * 1000;

export const ForgotPinModal: React.FC<ForgotPinModalProps> = ({
  open,
  userId,
  securityState,
  onUpdateSecurityState,
  onPinResetSuccess,
  onCompletedCallback,
  onClose,
}) => {
  const [step, setStep] = useState<ForgotPinStep>('send');
  const [authEmail, setAuthEmail] = useState('');
  const [maskedEmail, setMaskedEmail] = useState('');
  const [loadingEmail, setLoadingEmail] = useState(false);
  const [busy, setBusy] = useState(false);
  const [code, setCode] = useState('');
  const [newPin, setNewPin] = useState('');
  const [confirmPin, setConfirmPin] = useState('');
  const [verifiedForReset, setVerifiedForReset] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [nowMs, setNowMs] = useState(() => Date.now());

  // Reset all flow state every time modal opens or closes; never persist code or PIN.
  useEffect(() => {
    if (!open) {
      setStep('send');
      setAuthEmail('');
      setMaskedEmail('');
      setLoadingEmail(false);
      setBusy(false);
      setCode('');
      setNewPin('');
      setConfirmPin('');
      setVerifiedForReset(false);
      setError(null);
      setInfo(null);
      return;
    }

    let cancelled = false;
    setStep('send');
    setAuthEmail('');
    setMaskedEmail('');
    setCode('');
    setNewPin('');
    setConfirmPin('');
    setVerifiedForReset(false);
    setError(null);
    setInfo(null);
    setNowMs(Date.now());

    if (securityState.lockedUntilMs > 0 && Date.now() >= securityState.lockedUntilMs) {
      onUpdateSecurityState({
        ...securityState,
        failedAttempts: 0,
        lockedUntilMs: 0,
      });
    }

    setLoadingEmail(true);
    void (async () => {
      const res = await gw<GatewayUser>('/auth/v1/user', { method: 'GET' });
      if (cancelled) return;
      setLoadingEmail(false);
      const email = res.data?.email?.trim() ?? '';
      if (!res.ok || !email) {
        setError(res.error ?? 'Could not load your account email. Please sign in again.');
        return;
      }
      setAuthEmail(email);
      setMaskedEmail(maskEmailAddress(email));
    })();

    return () => {
      cancelled = true;
    };
    // Intentionally run only when `open` toggles so active step state is preserved.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  // Countdown tick for resend cooldown and 15-minute lockout.
  useEffect(() => {
    if (!open) return;
    if (
      securityState.resendAvailableAtMs <= Date.now() &&
      securityState.lockedUntilMs <= Date.now()
    ) {
      setNowMs(Date.now());
      return;
    }
    const timer = window.setInterval(() => {
      setNowMs(Date.now());
    }, 500);
    return () => window.clearInterval(timer);
  }, [open, securityState.resendAvailableAtMs, securityState.lockedUntilMs]);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !busy) {
        onClose();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, busy, onClose]);

  if (!open) return null;

  const resendSecondsLeft = Math.max(
    0,
    Math.ceil((securityState.resendAvailableAtMs - nowMs) / 1000),
  );
  const lockoutMillisLeft = Math.max(0, securityState.lockedUntilMs - nowMs);
  const isLockedOut = lockoutMillisLeft > 0;
  const lockoutSecondsLeft = Math.ceil(lockoutMillisLeft / 1000);
  const lockoutMinutesLeft = Math.max(1, Math.ceil(lockoutMillisLeft / 60000));
  const lockoutText =
    lockoutSecondsLeft >= 60
      ? `Too many incorrect attempts. Try again in ${lockoutMinutesLeft} minute${lockoutMinutesLeft === 1 ? '' : 's'}.`
      : `Too many incorrect attempts. Try again in ${lockoutSecondsLeft}s.`;

  const sendCode = async () => {
    const now = Date.now();
    if (securityState.lockedUntilMs > now || securityState.resendAvailableAtMs > now) return;
    if (!authEmail) {
      setError('Account email is unavailable. Close and try again.');
      return;
    }
    setBusy(true);
    setError(null);
    setInfo(null);
    // Call /auth/v1/otp without touching the active session token or refreshing.
    const res = await gw('/auth/v1/otp', {
      method: 'POST',
      body: { email: authEmail, create_user: false },
      accessToken: '',
      skipRefresh: true,
    });
    setBusy(false);
    if (!res.ok) {
      setError(res.error ?? 'Could not send verification code. Please try again.');
      return;
    }
    const nextResendAt = Date.now() + RESEND_COOLDOWN_MS;
    onUpdateSecurityState({
      ...securityState,
      resendAvailableAtMs: nextResendAt,
    });
    setNowMs(Date.now());
    setCode('');
    setStep('verify');
    setInfo(`Verification code sent to ${maskedEmail}.`);
  };

  const verifyCode = async (e?: React.FormEvent) => {
    e?.preventDefault();
    const now = Date.now();
    if (securityState.lockedUntilMs > now) {
      setError(null);
      return;
    }
    const cleanCode = code.replace(/\D/g, '');
    if (cleanCode.length < 6) {
      setError('Enter the full verification code.');
      return;
    }
    if (!authEmail) {
      setError('Account email is unavailable. Close and try again.');
      return;
    }
    setBusy(true);
    setError(null);
    setInfo(null);
    // Verify with type 'email' and discard returned session tokens completely so
    // the user stays signed in on the exact same screen.
    const res = await gw('/auth/v1/verify', {
      method: 'POST',
      body: { type: 'email', email: authEmail, token: cleanCode },
      accessToken: '',
      skipRefresh: true,
    });
    setBusy(false);
    if (!res.ok) {
      const isWrongCode = [400, 401, 403, 422].includes(res.status);
      if (isWrongCode) {
        const nextAttempts = securityState.failedAttempts + 1;
        if (nextAttempts >= MAX_WRONG_ATTEMPTS) {
          onUpdateSecurityState({
            ...securityState,
            failedAttempts: nextAttempts,
            lockedUntilMs: Date.now() + LOCKOUT_MS,
          });
          setNowMs(Date.now());
          setError(null);
          setInfo(null);
        } else {
          onUpdateSecurityState({
            ...securityState,
            failedAttempts: nextAttempts,
          });
          setError('Incorrect code');
          setInfo(null);
        }
      } else {
        setError(res.error ?? 'Could not verify code. Please try again.');
      }
      return;
    }
    setCode('');
    setVerifiedForReset(true);
    onUpdateSecurityState({
      ...securityState,
      failedAttempts: 0,
      lockedUntilMs: 0,
    });
    setStep('set_pin');
    setError(null);
    setInfo(null);
  };

  const saveNewPin = async (e?: React.FormEvent) => {
    e?.preventDefault();
    if (!verifiedForReset || step !== 'set_pin') {
      setError('Verify the email code before setting a new PIN.');
      return;
    }
    if (newPin.length !== 4 || !/^\d{4}$/.test(newPin)) {
      setError('New PIN must be exactly 4 digits.');
      return;
    }
    if (newPin !== confirmPin) {
      setError('PIN confirmation does not match.');
      return;
    }
    if (!userId) {
      setError('Session expired. Please sign in again.');
      return;
    }
    setBusy(true);
    setError(null);
    setInfo(null);
    const hashed = await hashTransactionPin(newPin);
    const saveRes = await saveTransactionPinHash(userId, hashed);
    setBusy(false);
    if (!saveRes.ok) {
      setError(saveRes.error ?? 'Could not save new Transaction PIN.');
      return;
    }
    setVerifiedForReset(false);
    setNewPin('');
    setConfirmPin('');
    setCode('');
    setAuthEmail('');
    onUpdateSecurityState({
      ...securityState,
      failedAttempts: 0,
      lockedUntilMs: 0,
    });
    onPinResetSuccess(hashed);
    onCompletedCallback();
  };

  const StepIcon =
    step === 'send' ? LockKeyhole : step === 'verify' ? MailCheck : ShieldCheck;
  const heading =
    step === 'send'
      ? 'Reset Transaction PIN'
      : step === 'verify'
        ? 'Enter Verification Code'
        : 'Set New Transaction PIN';

  return (
    <div
      className="fixed inset-0 z-[80] bg-slate-950/70 backdrop-blur-sm flex items-center justify-center p-4"
      onClick={() => {
        if (!busy) onClose();
      }}
      role="dialog"
      aria-modal="true"
      aria-labelledby="forgot-pin-title"
    >
      <div
        className="w-full max-w-sm rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 shadow-2xl space-y-4 max-h-[90vh] overflow-y-auto"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <div className="w-10 h-10 rounded-full bg-brand-light dark:bg-brand-dark/40 flex items-center justify-center shrink-0">
              <StepIcon className="w-5 h-5 text-brand" />
            </div>
            <h3 id="forgot-pin-title" className="font-bold text-base text-slate-900 dark:text-white">
              {heading}
            </h3>
          </div>
          <button
            type="button"
            disabled={busy}
            onClick={onClose}
            aria-label="Close"
            className="min-w-[40px] min-h-[40px] inline-flex items-center justify-center rounded-full hover:bg-slate-100 dark:hover:bg-navy-card transition disabled:opacity-50"
          >
            <X className="w-4 h-4 text-slate-600 dark:text-slate-300" />
          </button>
        </div>

        {step === 'send' && (
          <div className="space-y-3">
            {loadingEmail ? (
              <div className="flex items-center gap-2 text-xs text-slate-500 py-2">
                <Loader2 className="w-4 h-4 animate-spin text-brand" />
                <span>Checking your account email...</span>
              </div>
            ) : (
              <>
                <p className="text-xs text-slate-600 dark:text-slate-300">
                  We will send a one-time verification code to the email address on your account:
                </p>
                {maskedEmail && (
                  <div className="rounded-xl bg-brand-light/70 dark:bg-brand-dark/30 px-3.5 py-2.5 text-sm font-mono font-semibold text-slate-900 dark:text-white break-all">
                    {maskedEmail}
                  </div>
                )}
                <p className="text-[11px] text-slate-500 dark:text-slate-400">
                  The code works once and expires soon. You will stay signed in on this screen.
                </p>
              </>
            )}
            {isLockedOut && <p className="text-xs text-red-500">{lockoutText}</p>}
            {!isLockedOut && error && <p className="text-xs text-red-500">{error}</p>}
            <div className="flex items-center justify-end gap-2 pt-1">
              <button
                type="button"
                disabled={busy}
                onClick={onClose}
                className="min-h-[44px] px-4 rounded-xl text-xs font-semibold text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-navy-card transition disabled:opacity-50"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={busy || loadingEmail || !maskedEmail || isLockedOut || resendSecondsLeft > 0}
                onClick={() => void sendCode()}
                className="min-h-[44px] px-4 rounded-xl bg-brand text-white text-xs font-semibold inline-flex items-center gap-2 disabled:opacity-50 transition"
              >
                {busy && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                <span>{resendSecondsLeft > 0 ? `Wait ${resendSecondsLeft}s` : 'Send code'}</span>
              </button>
            </div>
          </div>
        )}

        {step === 'verify' && (
          <form onSubmit={(e) => void verifyCode(e)} className="space-y-3">
            <p className="text-xs text-slate-600 dark:text-slate-300">
              Enter the verification code sent to <span className="font-mono font-semibold">{maskedEmail}</span>. It works once and expires soon.
            </p>
            <input
              type="text"
              inputMode="numeric"
              autoComplete="one-time-code"
              maxLength={8}
              autoFocus
              disabled={busy || isLockedOut}
              value={code}
              onChange={(e) => {
                setCode(e.target.value.replace(/\D/g, '').slice(0, 8));
                setError(null);
              }}
              placeholder="Verification code"
              className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-base font-mono tracking-[0.25em] text-center disabled:opacity-50"
            />
            <div className="flex items-center justify-start">
              <button
                type="button"
                disabled={busy || isLockedOut || resendSecondsLeft > 0}
                onClick={() => void sendCode()}
                className="min-h-[40px] text-xs font-semibold text-brand disabled:opacity-50 hover:underline"
              >
                {resendSecondsLeft > 0 ? `Resend code (${resendSecondsLeft}s)` : 'Resend code'}
              </button>
            </div>
            {isLockedOut && <p className="text-xs text-red-500">{lockoutText}</p>}
            {!isLockedOut && error && <p className="text-xs text-red-500">{error}</p>}
            {!isLockedOut && info && <p className="text-xs text-brand font-medium">{info}</p>}
            <div className="flex items-center justify-end gap-2 pt-1">
              <button
                type="button"
                disabled={busy}
                onClick={onClose}
                className="min-h-[44px] px-4 rounded-xl text-xs font-semibold text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-navy-card transition disabled:opacity-50"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={busy || isLockedOut || !code.trim()}
                className="min-h-[44px] px-4 rounded-xl bg-brand text-white text-xs font-semibold inline-flex items-center gap-2 disabled:opacity-50 transition"
              >
                {busy && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                <span>Verify code</span>
              </button>
            </div>
          </form>
        )}

        {step === 'set_pin' && (
          <form onSubmit={(e) => void saveNewPin(e)} className="space-y-3">
            <p className="text-xs text-slate-600 dark:text-slate-300">
              Verification complete. Choose a new 4-digit Transaction PIN.
            </p>
            <input
              type="password"
              inputMode="numeric"
              maxLength={4}
              autoFocus
              disabled={busy}
              value={newPin}
              onChange={(e) => {
                setNewPin(e.target.value.replace(/\D/g, '').slice(0, 4));
                setError(null);
              }}
              placeholder="Set new PIN"
              aria-label="Set new PIN"
              className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-lg font-mono tracking-[0.45em] text-center"
            />
            <input
              type="password"
              inputMode="numeric"
              maxLength={4}
              disabled={busy}
              value={confirmPin}
              onChange={(e) => {
                setConfirmPin(e.target.value.replace(/\D/g, '').slice(0, 4));
                setError(null);
              }}
              placeholder="Confirm new PIN"
              aria-label="Confirm new PIN"
              className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-lg font-mono tracking-[0.45em] text-center"
            />
            {error && <p className="text-xs text-red-500">{error}</p>}
            <div className="flex items-center justify-end gap-2 pt-1">
              <button
                type="button"
                disabled={busy}
                onClick={onClose}
                className="min-h-[44px] px-4 rounded-xl text-xs font-semibold text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-navy-card transition disabled:opacity-50"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={busy || !verifiedForReset || newPin.length !== 4 || confirmPin.length !== 4}
                className="min-h-[44px] px-4 rounded-xl bg-brand text-white text-xs font-semibold inline-flex items-center gap-2 disabled:opacity-50 transition"
              >
                {busy && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                <span>Save PIN</span>
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
};
