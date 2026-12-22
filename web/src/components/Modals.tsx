import React, { useState } from 'react';
import { CheckCircle2, Clock, Copy, Mail, MessageCircle, Phone, Share2, ShieldCheck, X, XCircle } from 'lucide-react';
import { formatNaira, SUPPORT_INFO } from '../lib/phone';
import type { TransactionRecord } from '../lib/catalog';
import { ProviderBadge } from './Badges';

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
            <div className="text-[11px] text-slate-500 dark:text-slate-400">Phone &amp; WhatsApp</div>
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
    </div>
  );
};

export const PinConfirmModal: React.FC<{
  title: string;
  subtitle: string;
  providerCode?: string;
  verifyPin: (pin: string) => boolean | Promise<boolean>;
  onConfirm: () => void;
  onClose: () => void;
}> = ({ title, subtitle, providerCode, verifyPin, onConfirm, onClose }) => {
  const [pin, setPin] = useState('');
  const [error, setError] = useState('');
  const [checking, setChecking] = useState(false);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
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

  return (
    <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-sm flex items-center justify-center p-4">
      <form
        onSubmit={submit}
        className="w-full max-w-sm rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4 shadow-2xl"
      >
        <div className="flex items-start justify-between">
          <div className="flex items-center gap-2">
            <ShieldCheck className="w-5 h-5 text-brand" />
            <h3 className="font-bold text-base">{title}</h3>
          </div>
          <button type="button" onClick={onClose} className="p-1 rounded-lg hover:bg-slate-100 dark:hover:bg-navy-card">
            <X className="w-4 h-4" />
          </button>
        </div>
        <div className="flex items-center gap-3">
          {providerCode && <ProviderBadge code={providerCode} size="md" />}
          <p className="text-xs text-slate-500 dark:text-slate-400">{subtitle}</p>
        </div>
        <input
          type="password"
          inputMode="numeric"
          maxLength={4}
          autoFocus
          value={pin}
          onChange={(e) => {
            setPin(e.target.value.replace(/\D/g, '').slice(0, 4));
            setError('');
          }}
          placeholder="••••"
          className="w-full text-center tracking-[0.5em] text-xl font-mono rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 focus:outline-none focus:ring-2 focus:ring-brand"
        />
        {error && <p className="text-xs text-red-500">{error}</p>}
        <div className="flex gap-2">
          <button
            type="button"
            onClick={onClose}
            className="flex-1 rounded-xl border border-slate-300 dark:border-navy-outline py-2.5 text-sm font-medium"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={checking}
            className="flex-1 rounded-xl bg-brand hover:bg-brand-dark disabled:opacity-60 text-white py-2.5 text-sm font-semibold"
          >
            {checking ? 'Verifying...' : 'Confirm & Pay'}
          </button>
        </div>
      </form>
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
