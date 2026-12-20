import React, { useEffect, useState } from 'react';

interface OtpCodeFormProps {
  description: string;
  countdownNonce: number;
  loading?: boolean;
  error?: string | null;
  info?: string | null;
  submitLabel?: string;
  onVerify: (code: string) => void;
  onResend: () => void;
}

export const OtpCodeForm: React.FC<OtpCodeFormProps> = ({
  description,
  countdownNonce,
  loading = false,
  error,
  info,
  submitLabel = 'Verify',
  onVerify,
  onResend,
}) => {
  const [code, setCode] = useState('');
  const [secondsLeft, setSecondsLeft] = useState(60);

  useEffect(() => {
    setCode('');
    setSecondsLeft(60);
  }, [countdownNonce]);

  useEffect(() => {
    if (secondsLeft <= 0) return;
    const timer = window.setInterval(() => {
      setSecondsLeft((prev) => (prev <= 1 ? 0 : prev - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [secondsLeft]);

  const valid = code.length >= 6 && code.length <= 10;

  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        if (valid && !loading) onVerify(code);
      }}
      className="space-y-3.5"
    >
      <p className="text-xs text-slate-500 dark:text-slate-400">{description}</p>
      <input
        type="text"
        inputMode="numeric"
        autoComplete="one-time-code"
        maxLength={10}
        value={code}
        onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 10))}
        placeholder="Enter 6–10 digit code"
        className="w-full text-center tracking-[0.25em] text-lg font-mono rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3"
      />
      {error && <p className="text-xs text-red-500">{error}</p>}
      {info && <p className="text-xs text-brand font-medium">{info}</p>}
      <div className="flex justify-end">
        <button
          type="button"
          disabled={secondsLeft > 0 || loading}
          onClick={onResend}
          className="text-xs font-semibold text-brand disabled:text-slate-400 hover:underline"
        >
          {secondsLeft > 0 ? `Resend code (${secondsLeft}s)` : 'Resend code'}
        </button>
      </div>
      <button
        type="submit"
        disabled={!valid || loading}
        className="w-full rounded-xl bg-brand hover:bg-brand-dark disabled:opacity-50 text-white py-3 text-sm font-semibold transition"
      >
        {loading ? 'Verifying...' : submitLabel}
      </button>
    </form>
  );
};
