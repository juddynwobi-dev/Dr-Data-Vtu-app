import React, { useEffect, useState } from 'react';
import { CheckCircle2, Circle, Delete, Lock } from 'lucide-react';
import { DrDataLogo } from './Badges';
import { useForgotPin } from './ForgotPinModal';

export type WebAppLockMode = 'off' | 'pin';

export interface AppLockLockoutState {
  failedAttempts: number;
  lockedUntilMs: number;
}

export const APP_LOCK_BACKGROUND_TIMEOUT_MS = 30_000;
export const APP_LOCK_MAX_ATTEMPTS = 5;
export const APP_LOCK_LOCKOUT_MS = 15 * 60_000;

const modeStorageKey = (uid: string) => `drdata_app_lock_mode_${uid}`;
const lockoutStorageKey = (uid: string) => `drdata_app_lock_lockout_${uid}`;

// Stores only the chosen option ('off' | 'pin'). Never stores an "unlocked" flag or PIN.
export function readAppLockMode(uid?: string): WebAppLockMode {
  if (!uid || typeof localStorage === 'undefined') return 'off';
  try {
    return localStorage.getItem(modeStorageKey(uid)) === 'pin' ? 'pin' : 'off';
  } catch {
    return 'off';
  }
}

export function writeAppLockMode(uid: string | undefined, mode: WebAppLockMode): void {
  if (!uid || typeof localStorage === 'undefined') return;
  try {
    localStorage.setItem(modeStorageKey(uid), mode);
  } catch {
    // ignore storage errors
  }
}

export function readAppLockLockout(uid?: string): AppLockLockoutState {
  if (!uid || typeof localStorage === 'undefined') return { failedAttempts: 0, lockedUntilMs: 0 };
  try {
    const raw = localStorage.getItem(lockoutStorageKey(uid));
    if (!raw) return { failedAttempts: 0, lockedUntilMs: 0 };
    const parsed = JSON.parse(raw) as Partial<AppLockLockoutState>;
    const failedAttempts =
      typeof parsed.failedAttempts === 'number' && Number.isFinite(parsed.failedAttempts)
        ? Math.max(0, Math.floor(parsed.failedAttempts))
        : 0;
    const lockedUntilMs =
      typeof parsed.lockedUntilMs === 'number' && Number.isFinite(parsed.lockedUntilMs)
        ? Math.max(0, parsed.lockedUntilMs)
        : 0;
    if (lockedUntilMs > 0 && Date.now() >= lockedUntilMs) {
      clearAppLockLockout(uid);
      return { failedAttempts: 0, lockedUntilMs: 0 };
    }
    return { failedAttempts, lockedUntilMs };
  } catch {
    return { failedAttempts: 0, lockedUntilMs: 0 };
  }
}

export function writeAppLockLockout(uid: string | undefined, state: AppLockLockoutState): void {
  if (!uid || typeof localStorage === 'undefined') return;
  try {
    localStorage.setItem(
      lockoutStorageKey(uid),
      JSON.stringify({
        failedAttempts: Math.max(0, Math.floor(state.failedAttempts)),
        lockedUntilMs: Math.max(0, state.lockedUntilMs),
      }),
    );
  } catch {
    // ignore storage errors
  }
}

export function clearAppLockLockout(uid?: string): void {
  if (!uid || typeof localStorage === 'undefined') return;
  try {
    localStorage.removeItem(lockoutStorageKey(uid));
  } catch {
    // ignore storage errors
  }
}

export function clearAppLockData(uid?: string): void {
  if (!uid || typeof localStorage === 'undefined') return;
  try {
    localStorage.removeItem(modeStorageKey(uid));
    localStorage.removeItem(lockoutStorageKey(uid));
  } catch {
    // ignore storage errors
  }
}

export function formatLockoutCountdown(remainingMs: number): string {
  const totalSeconds = Math.max(0, Math.ceil(remainingMs / 1000));
  const mins = Math.floor(totalSeconds / 60);
  const secs = totalSeconds % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}

export const WebAppLockScreen: React.FC<{
  userName: string;
  lockedUntilMs: number;
  errorMessage: string | null;
  infoMessage: string | null;
  onUnlockPin: (pin: string) => Promise<boolean>;
  onOpenForgotPin: (onSuccess: () => void) => void;
  onClearMessages: () => void;
  onLogout: () => void;
}> = ({
  userName,
  lockedUntilMs,
  errorMessage,
  infoMessage,
  onUnlockPin,
  onOpenForgotPin,
  onClearMessages,
  onLogout,
}) => {
  const [pin, setPin] = useState('');
  const [checking, setChecking] = useState(false);
  const [nowMs, setNowMs] = useState(() => Date.now());

  useEffect(() => {
    if (lockedUntilMs <= Date.now()) {
      setNowMs(Date.now());
      return;
    }
    const id = window.setInterval(() => setNowMs(Date.now()), 1000);
    return () => window.clearInterval(id);
  }, [lockedUntilMs]);

  const remainingMs = Math.max(0, lockedUntilMs - nowMs);
  const isLockedOut = remainingMs > 0;

  useEffect(() => {
    if (isLockedOut && pin) setPin('');
  }, [isLockedOut, pin]);

  const submitPin = async (value: string) => {
    if (isLockedOut || checking || value.length !== 4) return;
    setChecking(true);
    const ok = await onUnlockPin(value);
    setChecking(false);
    if (!ok) setPin('');
  };

  const handleDigit = (d: string) => {
    if (isLockedOut || checking || pin.length >= 4) return;
    if (errorMessage || infoMessage) onClearMessages();
    const next = `${pin}${d}`;
    setPin(next);
    if (next.length === 4) {
      void submitPin(next);
    }
  };

  const handleBackspace = () => {
    if (isLockedOut || checking || pin.length === 0) return;
    setPin((p) => p.slice(0, -1));
  };

  return (
    <div className="min-h-screen flex flex-col items-center justify-center bg-[#F7F9FC] dark:bg-[#0A192F] p-6">
      <div className="w-full max-w-sm rounded-3xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-5 text-center shadow-2xl">
        <div className="flex justify-center">
          <DrDataLogo size={56} />
        </div>
        <div className="space-y-1">
          <h2 className="font-bold text-xl">Dr Data Locked</h2>
          <p className="text-xs text-slate-500 dark:text-slate-400">
            {isLockedOut
              ? 'Too many wrong PIN attempts.'
              : `Welcome back, ${userName || 'User'}. Enter your 4-digit PIN.`}
          </p>
        </div>

        {isLockedOut ? (
          <div className="rounded-2xl bg-red-50 dark:bg-red-950/40 border border-red-200 dark:border-red-900 p-4 space-y-1.5">
            <div className="font-mono text-2xl font-bold text-red-600 dark:text-red-400">
              Try again in {formatLockoutCountdown(remainingMs)}
            </div>
            <p className="text-xs text-red-600/80 dark:text-red-300/80">
              Use Forgot PIN? below to reset your PIN with an email code.
            </p>
          </div>
        ) : (
          <>
            <div className="flex justify-center gap-3 py-1" aria-label="PIN progress">
              {[0, 1, 2, 3].map((idx) => {
                const filled = idx < pin.length;
                const active = idx === pin.length && pin.length < 4;
                return (
                  <div
                    key={idx}
                    className={`w-12 h-12 rounded-xl border flex items-center justify-center transition ${
                      active
                        ? 'border-brand ring-2 ring-brand/20'
                        : filled
                          ? 'border-brand'
                          : 'border-slate-300 dark:border-navy-outline'
                    }`}
                  >
                    {filled && <span className="w-3.5 h-3.5 rounded-full bg-brand" />}
                  </div>
                );
              })}
            </div>

            {errorMessage ? (
              <p className="text-xs text-red-500 font-medium">{errorMessage}</p>
            ) : infoMessage ? (
              <p className="text-xs text-brand font-semibold">{infoMessage}</p>
            ) : null}

            <div className="grid grid-cols-3 gap-2.5 pt-1">
              {['1', '2', '3', '4', '5', '6', '7', '8', '9'].map((digit) => (
                <button
                  key={digit}
                  type="button"
                  disabled={checking}
                  onClick={() => handleDigit(digit)}
                  className="h-14 rounded-xl border border-slate-200 dark:border-navy-outline bg-slate-50 dark:bg-navy-card hover:bg-slate-100 dark:hover:bg-navy-outline/40 text-lg font-bold transition disabled:opacity-50"
                >
                  {digit}
                </button>
              ))}
              <div />
              <button
                type="button"
                disabled={checking}
                onClick={() => handleDigit('0')}
                className="h-14 rounded-xl border border-slate-200 dark:border-navy-outline bg-slate-50 dark:bg-navy-card hover:bg-slate-100 dark:hover:bg-navy-outline/40 text-lg font-bold transition disabled:opacity-50"
              >
                0
              </button>
              <button
                type="button"
                disabled={checking}
                onClick={handleBackspace}
                aria-label="Backspace"
                className="h-14 rounded-xl border border-slate-200 dark:border-navy-outline bg-slate-100 dark:bg-navy-outline/40 hover:bg-slate-200 dark:hover:bg-navy-outline/60 flex items-center justify-center transition disabled:opacity-50"
              >
                <Delete className="w-5 h-5" />
              </button>
            </div>
          </>
        )}

        <div className="flex flex-col items-center gap-1 pt-1">
          <button
            type="button"
            onClick={() => onOpenForgotPin(() => setPin(''))}
            className="min-h-[40px] px-3 text-xs font-semibold text-brand hover:underline"
          >
            Forgot PIN?
          </button>
          <button
            type="button"
            onClick={onLogout}
            className="min-h-[40px] px-3 text-xs text-slate-500 hover:text-slate-700 dark:hover:text-slate-300"
          >
            Switch account / Sign out
          </button>
        </div>
      </div>
    </div>
  );
};

export const WebAppLockSelector: React.FC<{
  mode: WebAppLockMode;
  onSelectMode: (next: WebAppLockMode) => void;
}> = ({ mode, onSelectMode }) => {
  const options: Array<{ id: WebAppLockMode; label: string; desc: string }> = [
    { id: 'off', label: 'Off', desc: 'Never lock the app automatically' },
    { id: 'pin', label: 'PIN', desc: 'Lock after 30 seconds away and on manual lock' },
  ];

  return (
    <div className="space-y-2.5 pt-3 border-t border-slate-200 dark:border-navy-outline">
      <div className="flex items-center gap-2">
        <Lock className="w-4 h-4 text-brand" />
        <div>
          <div className="font-semibold text-sm">App Lock</div>
          <div className="text-xs text-slate-500">
            Optional PIN lock. Fingerprint / Face unlock is only available in the Android app.
          </div>
        </div>
      </div>
      <div className="grid sm:grid-cols-2 gap-2.5">
        {options.map((opt) => {
          const selected = mode === opt.id;
          return (
            <button
              key={opt.id}
              type="button"
              onClick={() => onSelectMode(opt.id)}
              className={`min-h-[56px] w-full text-left rounded-xl border px-3.5 py-2.5 flex items-center gap-3 transition ${
                selected
                  ? 'border-brand bg-brand/10 dark:bg-brand/15'
                  : 'border-slate-200 dark:border-navy-outline hover:bg-slate-50 dark:hover:bg-navy-card'
              }`}
            >
              <div className="flex-1 min-w-0">
                <div className="text-sm font-semibold">{opt.label}</div>
                <div className="text-xs text-slate-500 dark:text-slate-400">{opt.desc}</div>
              </div>
              {selected ? (
                <CheckCircle2 className="w-5 h-5 text-brand shrink-0" />
              ) : (
                <Circle className="w-5 h-5 text-slate-400 shrink-0" />
              )}
            </button>
          );
        })}
      </div>
    </div>
  );
};

export const VerifyPinForLockChangeModal: React.FC<{
  lockedUntilMs: number;
  errorMessage: string | null;
  onVerifyPin: (pin: string) => Promise<boolean>;
  onSuccess: () => void;
  onClose: () => void;
}> = ({ lockedUntilMs, errorMessage, onVerifyPin, onSuccess, onClose }) => {
  const forgotPin = useForgotPin();
  const [pin, setPin] = useState('');
  const [checking, setChecking] = useState(false);
  const [nowMs, setNowMs] = useState(() => Date.now());

  useEffect(() => {
    if (lockedUntilMs <= Date.now()) {
      setNowMs(Date.now());
      return;
    }
    const id = window.setInterval(() => setNowMs(Date.now()), 1000);
    return () => window.clearInterval(id);
  }, [lockedUntilMs]);

  const remainingMs = Math.max(0, lockedUntilMs - nowMs);
  const isLockedOut = remainingMs > 0;

  return (
    <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-sm flex items-center justify-center p-4">
      <form
        onSubmit={async (e) => {
          e.preventDefault();
          if (isLockedOut || checking || pin.length !== 4) return;
          setChecking(true);
          const ok = await onVerifyPin(pin);
          setChecking(false);
          if (ok) {
            setPin('');
            onSuccess();
          } else {
            setPin('');
          }
        }}
        className="w-full max-w-sm rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4 shadow-2xl"
      >
        <div className="space-y-1">
          <h3 className="text-lg font-bold">Enter PIN to turn off App Lock</h3>
          <p className="text-xs text-slate-500">Confirm your 4-digit transaction PIN first.</p>
        </div>
        {isLockedOut ? (
          <p className="text-xs font-semibold text-red-500">
            Too many wrong attempts. Try again in {formatLockoutCountdown(remainingMs)}.
          </p>
        ) : (
          <div className="space-y-1.5">
            <input
              type="password"
              inputMode="numeric"
              maxLength={4}
              autoFocus
              value={pin}
              onChange={(e) => setPin(e.target.value.replace(/\D/g, '').slice(0, 4))}
              placeholder="••••"
              className="w-full text-center tracking-[0.5em] text-xl font-mono rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3"
            />
            {errorMessage && <p className="text-xs text-red-500">{errorMessage}</p>}
          </div>
        )}
        {forgotPin && (
          <button
            type="button"
            onClick={() => forgotPin.openForgotPin(() => setPin(''))}
            className="min-h-[36px] text-xs font-semibold text-brand hover:underline"
          >
            Forgot PIN?
          </button>
        )}
        <div className="flex gap-2 justify-end">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl border border-slate-300 dark:border-navy-outline text-xs font-semibold"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={isLockedOut || checking || pin.length !== 4}
            className="px-4 py-2 rounded-xl bg-brand disabled:opacity-50 text-white text-xs font-semibold"
          >
            {checking ? 'Verifying...' : 'Confirm'}
          </button>
        </div>
      </form>
    </div>
  );
};

export const CreatePinForAppLockModal: React.FC<{
  onSavePin: (pin: string, confirmPin: string) => Promise<string | null>;
  onCreated: () => void;
  onClose: () => void;
}> = ({ onSavePin, onCreated, onClose }) => {
  const [pin, setPin] = useState('');
  const [confirmPin, setConfirmPin] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  return (
    <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-sm flex items-center justify-center p-4">
      <form
        onSubmit={async (e) => {
          e.preventDefault();
          if (saving) return;
          setError(null);
          setSaving(true);
          const err = await onSavePin(pin, confirmPin);
          setSaving(false);
          if (err) {
            setError(err);
          } else {
            onCreated();
          }
        }}
        className="w-full max-w-sm rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4 shadow-2xl"
      >
        <div className="space-y-1">
          <h3 className="text-lg font-bold">Create Transaction PIN</h3>
          <p className="text-xs text-slate-500">
            App Lock uses your 4-digit transaction PIN. Create one first to turn App Lock on.
          </p>
        </div>
        <div className="space-y-2.5">
          <input
            type="password"
            inputMode="numeric"
            maxLength={4}
            value={pin}
            onChange={(e) => setPin(e.target.value.replace(/\D/g, '').slice(0, 4))}
            placeholder="New 4-digit PIN"
            className="w-full text-center tracking-[0.4em] font-mono rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-sm"
          />
          <input
            type="password"
            inputMode="numeric"
            maxLength={4}
            value={confirmPin}
            onChange={(e) => setConfirmPin(e.target.value.replace(/\D/g, '').slice(0, 4))}
            placeholder="Confirm 4-digit PIN"
            className="w-full text-center tracking-[0.4em] font-mono rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-sm"
          />
          {error && <p className="text-xs text-red-500">{error}</p>}
        </div>
        <div className="flex gap-2 justify-end">
          <button
            type="button"
            onClick={onClose}
            disabled={saving}
            className="px-4 py-2 rounded-xl border border-slate-300 dark:border-navy-outline text-xs font-semibold"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={saving || pin.length !== 4 || confirmPin.length !== 4}
            className="px-4 py-2 rounded-xl bg-brand disabled:opacity-50 text-white text-xs font-semibold"
          >
            {saving ? 'Saving...' : 'Save PIN'}
          </button>
        </div>
      </form>
    </div>
  );
};
