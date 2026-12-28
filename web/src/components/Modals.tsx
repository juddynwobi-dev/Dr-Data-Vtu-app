import React, { useEffect, useState } from 'react';
import { CheckCircle2, Clock, Copy, Delete, Mail, MessageCircle, Phone, Send, Share2, ShieldCheck, X, XCircle } from 'lucide-react';
import { formatNaira, SUPPORT_INFO } from '../lib/phone';
import type { TransactionRecord } from '../lib/catalog';
import { ProviderBadge } from './Badges';
import { useForgotPin } from './ForgotPinModal';

export const CustomerSupportCard: React.FC<{ onToast: (msg: string) => void }> = ({ onToast }) => {
  const copy = (label: string, value: string) => {
    navigator.clipboard?.writeText(value);
    onToast(`${label} copied to clipboard`);
  };

  return (
    <div className="rounded-2xl border border-slate-200 dark:border-navy-outline bg-white dark:bg-navy-surface p-5 space-y-3">
      <div className="flex items-center gap-3">
        <div className="w-10 h-10 rounded-full bg-brand-light dark:bg-brand-dark/50 text-brand flex items-center justify-center">
          <MessageCircle className="w-5 h-5" />
        </div>
        <div>
          <h3 className="font-semibold text-sm">Dr Data Customer Support</h3>
          <p className="text-xs text-slate-500 dark:text-slate-400">24/7 help for orders &amp; funding</p>
        </div>
      </div>

      <div className="flex items-center justify-between gap-2 rounded-xl bg-slate-50 dark:bg-navy-card px-3 py-2.5">
        <div className="flex items-center gap-2.5 min-w-0">
          <Mail className="w-4 h-4 text-brand shrink-0" />
          <div className="min-w-0">
            <div className="text-[11px] text-slate-500 dark:text-slate-400">Email Support</div>
            <div className="text-xs font-medium truncate">{SUPPORT_INFO.email}</div>
          </div>
        </div>
        <div className="flex items-center gap-1 shrink-0">
          <button
            onClick={() => copy('Email', SUPPORT_INFO.email)}
            className="p-2 rounded-lg hover:bg-slate-200/70 dark:hover:bg-navy-outline"
            title="Copy email"
          >
            <Copy className="w-3.5 h-3.5" />
          </button>
          <a
            href={`mailto:${SUPPORT_INFO.email}?subject=${encodeURIComponent(SUPPORT_INFO.emailSubject)}`}
            className="text-xs font-semibold text-brand px-2.5 py-1.5 rounded-lg hover:bg-brand-light dark:hover:bg-brand-dark/40"
          >
            Email
          </a>
        </div>
      </div>

      <div className="flex items-center justify-between gap-2 rounded-xl bg-slate-50 dark:bg-navy-card px-3 py-2.5">
        <div className="flex items-center gap-2.5 min-w-0">
          <Phone className="w-4 h-4 text-brand shrink-0" />
          <div>
            <div className="text-[11px] text-slate-500 dark:text-slate-400">Phone, WhatsApp &amp; Telegram</div>
            <div className="text-xs font-medium font-mono">{SUPPORT_INFO.phoneDisplay}</div>
          </div>
        </div>
        <div className="flex items-center gap-1 shrink-0">
          <button
            onClick={() => copy('Phone', SUPPORT_INFO.phoneDisplay)}
            className="p-2 rounded-lg hover:bg-slate-200/70 dark:hover:bg-navy-outline"
            title="Copy phone"
          >
            <Copy className="w-3.5 h-3.5" />
          </button>
          <a
            href={`tel:${SUPPORT_INFO.phoneIntl}`}
            className="text-xs font-semibold text-brand px-2.5 py-1.5 rounded-lg hover:bg-brand-light dark:hover:bg-brand-dark/40"
          >
            Call
          </a>
        </div>
      </div>

      <a
        href={SUPPORT_INFO.whatsappUrl}
        target="_blank"
        rel="noopener noreferrer"
        className="w-full inline-flex items-center justify-center gap-2 rounded-xl bg-brand hover:bg-brand-dark text-white text-sm font-semibold py-2.5 transition"
      >
        <MessageCircle className="w-4 h-4" />
        WhatsApp Support ({SUPPORT_INFO.phoneDisplay})
      </a>

      <a
        href={SUPPORT_INFO.telegramUrl}
        target="_blank"
        rel="noopener noreferrer"
        className="w-full inline-flex items-center justify-center gap-2 rounded-xl border border-brand/40 text-brand hover:bg-brand-light/50 dark:hover:bg-brand-dark/30 text-sm font-semibold py-2.5 transition"
      >
        <Send className="w-4 h-4" />
        Telegram Support ({SUPPORT_INFO.phoneDisplay})
      </a>
    </div>
  );
};

const DATA_SIZE_REGEX = /(\b\d+(?:\.\d+)?\s*(?:MB|GB|TB)\b)/i;

export const DataPlanTitle: React.FC<{
  text: string;
  sizeClassName?: string;
  baseClassName?: string;
}> = ({ text, sizeClassName = 'text-[18px] font-extrabold', baseClassName = 'text-sm font-semibold' }) => {
  const match = text.match(DATA_SIZE_REGEX);
  if (!match || match.index === undefined) {
    return <span className={`${sizeClassName} leading-snug break-words`}>{text}</span>;
  }
  const before = text.slice(0, match.index);
  const size = match[0];
  const after = text.slice(match.index + size.length);
  return (
    <span className="leading-snug break-words">
      {before && <span className={baseClassName}>{before}</span>}
      <span className={sizeClassName}>{size}</span>
      {after && <span className={baseClassName}>{after}</span>}
    </span>
  );
};

export const PinConfirmModal: React.FC<{
  title: string;
  subtitle: string;
  providerCode?: string;
  summaryLabel?: string;
  summaryAmount?: string;
  summaryRecipient?: string;
  summaryBadge?: string;
  summaryValidity?: string;
  verifyPin: (pin: string) => boolean | Promise<boolean>;
  onConfirm: () => void;
  onClose: () => void;
}> = ({
  subtitle,
  summaryLabel,
  summaryAmount,
  summaryRecipient,
  summaryBadge,
  summaryValidity,
  verifyPin,
  onConfirm,
  onClose,
}) => {
  const [pin, setPin] = useState('');
  const [error, setError] = useState('');
  const [checking, setChecking] = useState(false);
  const [keypadOpen, setKeypadOpen] = useState(true);
  const forgotPin = useForgotPin();
  const isForgotPinOpen = forgotPin?.isForgotPinOpen ?? false;

  const submit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    if (pin.length !== 4) {
      setError('Enter your 4-digit Transaction PIN.');
      return;
    }
    setChecking(true);
    const ok = await verifyPin(pin);
    setChecking(false);
    if (ok) {
      onConfirm();
    } else {
      setError('Incorrect Transaction PIN.');
      setPin('');
    }
  };

  const appendDigit = (digit: string) => {
    if (pin.length < 4) {
      setPin((prev) => prev + digit);
      setError('');
    }
  };

  const backspace = () => {
    setPin((prev) => prev.slice(0, -1));
    setError('');
  };

  useEffect(() => {
    if (isForgotPinOpen) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key >= '0' && e.key <= '9') {
        appendDigit(e.key);
      } else if (e.key === 'Backspace') {
        backspace();
      } else if (e.key === 'Enter' && pin.length === 4) {
        void submit();
      } else if (e.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  });

  return (
    <div
      className="fixed inset-0 z-50 bg-slate-950/65 backdrop-blur-sm flex items-end sm:items-center justify-center sm:p-4"
      onClick={onClose}
    >
      <div
        className="w-full sm:max-w-md rounded-t-[28px] sm:rounded-[28px] bg-[#0C2A35] text-white shadow-2xl overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="p-5 sm:p-6 space-y-5">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-full bg-[#134148] flex items-center justify-center">
                <ShieldCheck className="w-5 h-5 text-emerald-500" />
              </div>
              <h3 className="font-bold text-lg text-white">Transaction PIN</h3>
            </div>
            <button
              type="button"
              onClick={onClose}
              aria-label="Close"
              className="p-2 rounded-full hover:bg-white/10 transition"
            >
              <X className="w-5 h-5 text-white/90" />
            </button>
          </div>

          <div className="rounded-2xl bg-[#173353] px-4 py-3.5">
            {summaryBadge || summaryValidity ? (
              <div className="space-y-2">
                {summaryLabel && (
                  <div className="text-white">
                    <DataPlanTitle
                      text={summaryLabel}
                      sizeClassName="text-[19px] font-extrabold"
                      baseClassName="text-[15px] font-semibold"
                    />
                  </div>
                )}
                <div className="flex items-center gap-2 flex-wrap">
                  {summaryBadge && (
                    <span className="rounded-md bg-white/15 px-2 py-0.5 text-[10px] font-semibold text-white/90 whitespace-nowrap">
                      {summaryBadge}
                    </span>
                  )}
                  {summaryValidity && (
                    <span className="text-xs text-[#9FB6BF] whitespace-nowrap">
                      Validity: {summaryValidity}
                    </span>
                  )}
                </div>
                <div className="flex items-center justify-between gap-3 pt-0.5">
                  {summaryAmount && (
                    <div className="text-base font-extrabold text-emerald-500 font-tabular">
                      {summaryAmount}
                    </div>
                  )}
                  {summaryRecipient && (
                    <div className="text-sm font-semibold text-white shrink-0 truncate max-w-[55%]">
                      {summaryRecipient}
                    </div>
                  )}
                </div>
              </div>
            ) : summaryLabel || summaryAmount ? (
              <div className="flex items-center justify-between gap-3">
                <div className="min-w-0 space-y-0.5">
                  {summaryLabel && (
                    <div className="text-sm text-white/90 font-medium break-words">{summaryLabel}</div>
                  )}
                  {summaryAmount && (
                    <div className="text-xl font-extrabold text-emerald-500 font-tabular">
                      {summaryAmount}
                    </div>
                  )}
                </div>
                {summaryRecipient && (
                  <div className="text-sm font-semibold text-white shrink-0 truncate max-w-[48%]">
                    {summaryRecipient}
                  </div>
                )}
              </div>
            ) : (
              <p className="text-sm text-white/90">{subtitle}</p>
            )}
          </div>

          <div className="text-center space-y-1.5 pt-1">
            <h4 className="font-bold text-base text-white">Enter 4-Digit Transaction PIN</h4>
            <p className="text-xs text-[#9FB6BF]">Verify your identity to authorize this transaction</p>
          </div>

          <div
            className="flex items-center justify-center gap-3 cursor-pointer"
            onClick={() => setKeypadOpen(true)}
          >
            {[0, 1, 2, 3].map((idx) => {
              const filled = idx < pin.length;
              const active = idx === pin.length && pin.length < 4;
              return (
                <div
                  key={idx}
                  className={`w-14 h-14 rounded-[14px] flex items-center justify-center bg-white/[0.03] transition ${
                    active
                      ? 'border-2 border-emerald-500'
                      : filled
                        ? 'border border-emerald-500/70'
                        : 'border border-[#3E5E6B]'
                  }`}
                >
                  {filled ? (
                    <span className="w-3 h-3 rounded-full bg-white" />
                  ) : active ? (
                    <span className="w-0.5 h-6 bg-emerald-500 rounded-full" />
                  ) : null}
                </div>
              );
            })}
          </div>

          {error && <p className="text-xs text-red-300 text-center">{error}</p>}

          <button
            type="button"
            disabled={pin.length !== 4 || checking}
            onClick={() => void submit()}
            className={`w-full h-[52px] rounded-[14px] font-bold text-sm transition ${
              pin.length === 4 && !checking
                ? 'bg-emerald-500 hover:bg-emerald-600 text-white'
                : 'bg-[#39565E] text-[#9EB3B8] cursor-not-allowed'
            }`}
          >
            {checking ? 'Verifying...' : 'Verify PIN'}
          </button>
          {forgotPin && (
            <div className="flex justify-center">
              <button
                type="button"
                onClick={() =>
                  forgotPin.openForgotPin(() => {
                    setError('');
                    setPin('');
                  })
                }
                className="min-h-[40px] px-3 text-xs font-semibold text-emerald-400 hover:text-emerald-300 hover:underline transition"
              >
                Forgot PIN?
              </button>
            </div>
          )}
        </div>

        {keypadOpen && (
          <div className="bg-[#08202A] px-2.5 pb-3 pt-2 space-y-2">
            <div className="flex items-center justify-between px-2.5 py-1">
              <div className="flex items-center gap-2 text-xs font-semibold text-white/85">
                <ShieldCheck className="w-4 h-4 text-emerald-500" />
                <span>Secure Numeric Keypad</span>
              </div>
              <button
                type="button"
                onClick={() => (pin.length === 4 ? void submit() : setKeypadOpen(false))}
                className="text-xs font-bold text-emerald-500 px-2 py-1"
              >
                Done
              </button>
            </div>
            <div className="grid grid-cols-3 gap-2">
              {['1', '2', '3', '4', '5', '6', '7', '8', '9'].map((d) => (
                <button
                  key={d}
                  type="button"
                  onClick={() => appendDigit(d)}
                  className="h-[52px] rounded-xl bg-[#11313D] hover:bg-[#194353] active:scale-[0.98] text-white text-xl font-bold transition"
                >
                  {d}
                </button>
              ))}
              <button
                type="button"
                onClick={() => appendDigit('0')}
                className="col-span-2 h-[52px] rounded-xl bg-[#11313D] hover:bg-[#194353] active:scale-[0.98] text-white text-xl font-bold transition"
              >
                0
              </button>
              <button
                type="button"
                onClick={backspace}
                aria-label="Backspace"
                className="h-[52px] rounded-xl bg-[#11313D] hover:bg-[#194353] active:scale-[0.98] text-white flex items-center justify-center transition"
              >
                <Delete className="w-5 h-5" />
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};

export const ReceiptModal: React.FC<{
  tx: TransactionRecord;
  onClose: () => void;
  onToast: (msg: string) => void;
}> = ({ tx, onClose, onToast }) => {
  const receiptText = [
    'Dr Data Transaction Receipt',
    `Service: ${tx.title || 'Transaction'}`,
    tx.provider ? `Provider: ${tx.provider}` : null,
    tx.recipient ? `Recipient: ${tx.recipient}` : null,
    `Amount: ${formatNaira(tx.amount)}`,
    tx.discountOrCashback > 0 ? `Cashback: ${formatNaira(tx.discountOrCashback)}` : null,
    `Status: ${tx.status || 'UNKNOWN'}`,
    tx.orderId ? `Order ID: ${tx.orderId}` : null,
    tx.reference ? `Reference: ${tx.reference}` : null,
    tx.createdAt ? `Date: ${tx.createdAt}` : null,
    ...(tx.extraFields ?? []).filter((f) => f.value).map((f) => `${f.label}: ${f.value}`),
    tx.tokenOrDetails ? `Details: ${tx.tokenOrDetails}` : null,
    `— ${SUPPORT_INFO.footer}`,
  ]
    .filter(Boolean)
    .join('\n');

  const statusUpper = (tx.status || '').toUpperCase();
  const Icon =
    statusUpper === 'SUCCESS' ? CheckCircle2 : statusUpper === 'PENDING' ? Clock : XCircle;
  const color =
    statusUpper === 'SUCCESS' ? 'text-blue-500' : statusUpper === 'PENDING' ? 'text-amber-500' : 'text-red-500';

  const handleShare = async () => {
    if (navigator.share) {
      await navigator.share({ title: 'Dr Data Receipt', text: receiptText }).catch(() => {});
    } else {
      navigator.clipboard?.writeText(receiptText);
      onToast('Receipt copied to clipboard');
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="w-full max-w-md rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4 shadow-2xl max-h-[90vh] overflow-y-auto">
        <div className="flex justify-end">
          <button onClick={onClose} className="p-1.5 rounded-lg hover:bg-slate-100 dark:hover:bg-navy-card">
            <X className="w-4 h-4" />
          </button>
        </div>
        <div className="text-center space-y-1">
          <div className="flex items-center justify-center gap-3 mb-1">
            {tx.provider && <ProviderBadge code={tx.provider} size="lg" />}
            <Icon className={`w-12 h-12 ${color}`} />
          </div>
          <h3 className="font-bold text-lg">{tx.title || 'Transaction'}</h3>
          <div className="text-2xl font-extrabold text-brand font-tabular">{formatNaira(tx.amount)}</div>
        </div>
        <div className="space-y-2 text-xs border-y border-slate-200 dark:border-navy-outline py-3">
          <Row label="Status" value={tx.status || 'UNKNOWN'} />
          {tx.provider && <Row label="Provider" value={tx.provider} />}
          {tx.recipient && <Row label="Recipient" value={tx.recipient} />}
          {tx.customerName && <Row label="Customer" value={tx.customerName} />}
          {tx.discountOrCashback > 0 && <Row label="Cashback" value={`+${formatNaira(tx.discountOrCashback)}`} />}
          {tx.orderId && <Row label="Order ID" value={tx.orderId} mono />}
          {tx.reference && <Row label="Reference" value={tx.reference} mono />}
          {tx.createdAt && <Row label="Date" value={tx.createdAt} />}
          {(tx.extraFields ?? []).map((f) =>
            f.value ? <Row key={`${f.label}-${f.value}`} label={f.label} value={f.value} /> : null,
          )}
        </div>
        {tx.tokenOrDetails && (
          <div className="rounded-xl bg-brand-light/70 dark:bg-brand-dark/30 p-3 text-xs">
            <div className="text-slate-500 dark:text-slate-400 mb-0.5">Token / PIN / Details</div>
            <div className="font-mono font-semibold break-all">{tx.tokenOrDetails}</div>
          </div>
        )}
        <div className="flex gap-2">
          <button
            onClick={() => {
              navigator.clipboard?.writeText(receiptText);
              onToast('Receipt copied');
            }}
            className="flex-1 inline-flex items-center justify-center gap-1.5 rounded-xl border border-slate-300 dark:border-navy-outline py-2.5 text-sm font-medium"
          >
            <Copy className="w-4 h-4" /> Copy
          </button>
          <button
            onClick={handleShare}
            className="flex-1 inline-flex items-center justify-center gap-1.5 rounded-xl bg-brand text-white py-2.5 text-sm font-semibold"
          >
            <Share2 className="w-4 h-4" /> Share
          </button>
        </div>
        <p className="text-[11px] text-center text-slate-400">{SUPPORT_INFO.footer}</p>
      </div>
    </div>
  );
};

const Row: React.FC<{ label: string; value: string; mono?: boolean }> = ({ label, value, mono }) => (
  <div className="flex justify-between gap-4">
    <span className="text-slate-500 dark:text-slate-400">{label}</span>
    <span className={`font-semibold text-right break-all ${mono ? 'font-mono' : ''}`}>{value}</span>
  </div>
);
