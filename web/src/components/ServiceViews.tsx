import React, { useEffect, useMemo, useRef, useState } from 'react';
import { gw, OFFLINE_MESSAGE, type GatewayUser } from '../lib/gateway';
import {
  Building2,
  Camera,
  Copy,
  ExternalLink,
  Heart,
  KeyRound,
  Lock,
  Pin,
  RefreshCw,
  Send,
  Trash2,
  WifiOff,
} from 'lucide-react';
import {
  airtimeServiceId,
  BANKING_APPS,
  CABLE_PROVIDERS,
  calculateCashbackFloor,
  DISCOS,
  findAirtimeRate,
  findElectricityRate,
  TELECOMS,
  type CablePlan,
  type DataPlan,
  type ExamProduct,
  type ForumTopic,
  type TransactionRecord,
  type VariableServiceRate,
} from '../lib/catalog';
import {
  detectNetworkFromPhone,
  formatNaira,
  isValidNigerianPhone,
  normalizeNigerianPhone,
} from '../lib/phone';
import { NetworkPill, ProviderBadge } from './Badges';
import { CustomerSupportCard, PinConfirmModal } from './Modals';

interface PurchasePayload {
  serviceType: TransactionRecord['serviceType'];
  provider: string;
  recipient: string;
  amount: number;
  title: string;
  serviceId?: string;
  plan?: string;
  quantity?: number;
  cashbackRate?: number;
  customerName?: string;
}

const formatPct = (pct: number) => (Number.isInteger(pct) ? `${pct}%` : `${pct}%`);

const PriceLoadingCard: React.FC<{ label?: string }> = ({ label = 'Loading live prices...' }) => (
  <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 flex items-center justify-center gap-3 text-sm text-slate-500">
    <RefreshCw className="w-4 h-4 animate-spin text-brand" />
    <span>{label}</span>
  </div>
);

const isOfflineMessage = (message: string | null | undefined): boolean => {
  if (!message) return false;
  const m = message.toLowerCase();
  return m.includes('internet') || m.includes('network') || m.includes('offline') || m.includes('connection');
};

const PriceErrorCard: React.FC<{ message: string; onRetry: () => void; isOffline?: boolean }> = ({
  message,
  onRetry,
  isOffline,
}) => {
  const showOfflineIcon = isOffline ?? isOfflineMessage(message);
  return (
    <div className="rounded-2xl bg-red-50 dark:bg-red-950/30 border border-red-200 dark:border-red-900 p-5 text-center space-y-3">
      {showOfflineIcon && <WifiOff className="w-6 h-6 mx-auto text-red-600 dark:text-red-400" />}
      <p className="text-sm text-red-700 dark:text-red-300">{message}</p>
      <button
        type="button"
        onClick={onRetry}
        className="inline-flex items-center gap-2 rounded-xl bg-brand hover:bg-brand-dark text-white px-4 py-2 text-xs font-semibold"
      >
        <RefreshCw className="w-3.5 h-3.5" /> Retry
      </button>
    </div>
  );
};

const PriceEmptyCard: React.FC<{ message: string; onRetry: () => void }> = ({ message, onRetry }) => (
  <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-5 text-center space-y-3">
    <p className="text-sm text-slate-500">{message}</p>
    <button
      type="button"
      onClick={onRetry}
      className="inline-flex items-center gap-2 rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold"
    >
      <RefreshCw className="w-3.5 h-3.5" /> Refresh Prices
    </button>
  </div>
);

export const AirtimeView: React.FC<{
  defaultPhone: string;
  airtimeRates: VariableServiceRate[];
  isLoadingPrices: boolean;
  priceError: string | null;
  onRefresh: () => void;
  verifyPin: (pin: string) => boolean;
  onPurchase: (p: PurchasePayload) => void;
}> = ({ defaultPhone, airtimeRates, isLoadingPrices, priceError, onRefresh, verifyPin, onPurchase }) => {
  const [phone, setPhone] = useState(defaultPhone);
  const detected = useMemo(() => detectNetworkFromPhone(phone), [phone]);
  const [manualNetwork, setManualNetwork] = useState<string>(
    detectNetworkFromPhone(defaultPhone) ?? 'MTN'
  );
  const network = detected ?? manualNetwork;
  const [amount, setAmount] = useState('500');
  const [confirmOpen, setConfirmOpen] = useState(false);

  useEffect(() => {
    onRefresh();
  }, [onRefresh]);

  const liveRate = useMemo(() => findAirtimeRate(airtimeRates, network), [airtimeRates, network]);
  const cashbackPercent = !priceError && liveRate?.cashbackPercent != null ? liveRate.cashbackPercent : null;
  const cashbackRate = (cashbackPercent ?? 0) / 100;
  const minAmount = liveRate?.minAmount ?? null;
  const numericAmount = Number(amount) || 0;
  const belowMinAmount = minAmount !== null && numericAmount > 0 && numericAmount < minAmount;
  const amountValid = minAmount !== null ? numericAmount >= minAmount : numericAmount >= 50;
  const cashbackAmount = cashbackPercent !== null ? calculateCashbackFloor(numericAmount, cashbackPercent) : 0;
  const valid = isValidNigerianPhone(phone) && amountValid;

  return (
    <div className="max-w-2xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-2xl font-bold">Buy Airtime</h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            {isLoadingPrices && !liveRate
              ? 'Loading live cashback rate...'
              : cashbackPercent !== null && cashbackPercent > 0
                ? `Instant recharge with ${formatPct(cashbackPercent)} live cashback.`
                : 'Instant airtime recharge.'}
          </p>
        </div>
        <button
          type="button"
          onClick={onRefresh}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold hover:bg-slate-100 dark:hover:bg-navy-card"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoadingPrices ? 'animate-spin' : ''}`} /> Refresh
        </button>
      </div>

      {priceError && <PriceErrorCard message={priceError} onRetry={onRefresh} />}

      <form
        onSubmit={(e) => {
          e.preventDefault();
          if (valid) setConfirmOpen(true);
        }}
        className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-5"
      >
        <div>
          <label className="text-xs font-semibold uppercase tracking-wide text-slate-500">
            Select Network
          </label>
          <div className="grid grid-cols-4 gap-3 mt-2">
            {TELECOMS.map((t) => (
              <button
                type="button"
                key={t.code}
                onClick={() => setManualNetwork(t.code)}
                className={`rounded-xl border p-3 flex flex-col items-center gap-1.5 transition ${
                  network === t.code
                    ? 'border-brand bg-brand-light/60 dark:bg-brand-dark/30'
                    : 'border-slate-200 dark:border-navy-outline hover:bg-slate-50 dark:hover:bg-navy-card'
                }`}
              >
                <ProviderBadge code={t.code} size="sm" active={network === t.code} />
                <span className="text-xs font-semibold">{t.code}</span>
              </button>
            ))}
          </div>
        </div>

        <div>
          <label className="text-xs font-semibold text-slate-500">Phone Number</label>
          <div className="relative mt-1.5">
            <input
              type="tel"
              maxLength={18}
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="0803 123 4567 or +234..."
              className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 pr-28 text-sm font-mono focus:outline-none focus:ring-2 focus:ring-brand"
            />
            <div className="absolute right-3 top-1/2 -translate-y-1/2">
              <NetworkPill network={detected} />
            </div>
          </div>
        </div>

        <div>
          <label className="text-xs font-semibold text-slate-500">Amount (₦)</label>
          <input
            type="number"
            min={minAmount ?? 50}
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            className={`mt-1.5 w-full rounded-xl border bg-transparent px-4 py-3 text-sm font-tabular focus:outline-none focus:ring-2 ${
              belowMinAmount
                ? 'border-red-500 focus:ring-red-500'
                : 'border-slate-300 dark:border-navy-outline focus:ring-brand'
            }`}
          />
          {belowMinAmount && minAmount !== null && (
            <p className="mt-1.5 text-xs text-red-600 dark:text-red-400">
              Minimum amount for {network} is {formatNaira(minAmount)}.
            </p>
          )}
          {!belowMinAmount && minAmount !== null && (
            <p className="mt-1.5 text-xs text-slate-500">
              Minimum: {formatNaira(minAmount)}
            </p>
          )}
          <div className="flex flex-wrap gap-2 mt-2.5">
            {[100, 200, 500, 1000, 2000, 5000].map((p) => (
              <button
                type="button"
                key={p}
                onClick={() => setAmount(String(p))}
                className={`px-3 py-1.5 rounded-lg text-xs font-semibold border transition ${
                  numericAmount === p
                    ? 'border-brand bg-brand text-white'
                    : 'border-slate-200 dark:border-navy-outline hover:bg-slate-100 dark:hover:bg-navy-card'
                }`}
              >
                ₦{p.toLocaleString()}
              </button>
            ))}
          </div>
        </div>

        <div className="rounded-xl bg-slate-50 dark:bg-navy-card p-4 text-xs space-y-1.5">
          <div className="flex justify-between">
            <span className="text-slate-500">Normalized Number</span>
            <span className="font-mono font-semibold">{normalizeNigerianPhone(phone) || '—'}</span>
          </div>
          {cashbackPercent !== null && (
            <div className="flex justify-between">
              <span className="text-slate-500">
                Cashback ({formatPct(cashbackPercent)})
              </span>
              <span className="text-blue-600 dark:text-violet-300 font-semibold">
                +{formatNaira(cashbackAmount)}
              </span>
            </div>
          )}
        </div>

        <button
          type="submit"
          disabled={!valid}
          className="w-full rounded-xl bg-brand hover:bg-brand-dark disabled:opacity-50 text-white py-3 text-sm font-semibold transition"
        >
          Pay {formatNaira(numericAmount)}
        </button>
      </form>

      {confirmOpen && (
        <PinConfirmModal
          title="Confirm Airtime Purchase"
          subtitle={`${network} ${formatNaira(numericAmount)} to ${normalizeNigerianPhone(phone)}`}
          providerCode={network}
          verifyPin={verifyPin}
          onClose={() => setConfirmOpen(false)}
          onConfirm={() => {
            setConfirmOpen(false);
            onPurchase({
              serviceType: 'AIRTIME',
              provider: network,
              serviceId: liveRate?.serviceId || airtimeServiceId(network),
              recipient: normalizeNigerianPhone(phone),
              amount: numericAmount,
              cashbackRate,
              title: `${network} Airtime`,
            });
          }}
        />
      )}
    </div>
  );
};

export const DataView: React.FC<{
  defaultPhone: string;
  plans: DataPlan[];
  isLoadingPrices: boolean;
  priceError: string | null;
  onRefresh: () => void;
  verifyPin: (pin: string) => boolean;
  onPurchase: (p: PurchasePayload) => void;
}> = ({ defaultPhone, plans, isLoadingPrices, priceError, onRefresh, verifyPin, onPurchase }) => {
  const [phone, setPhone] = useState(defaultPhone);
  const detected = useMemo(() => detectNetworkFromPhone(phone), [phone]);
  const [manualNetwork, setManualNetwork] = useState(detectNetworkFromPhone(defaultPhone) ?? 'MTN');
  const network = detected ?? manualNetwork;
  const [category, setCategory] = useState('All');
  const [pendingPlan, setPendingPlan] = useState<DataPlan | null>(null);
  const [isOffline, setIsOffline] = useState(
    () => (typeof navigator !== 'undefined' ? !navigator.onLine : false),
  );
  const [offlineNotice, setOfflineNotice] = useState<string | null>(null);

  useEffect(() => {
    const handleOnline = () => {
      setIsOffline(false);
      setOfflineNotice(null);
    };
    const handleOffline = () => {
      setIsOffline(true);
    };
    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);
    return () => {
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
    };
  }, []);

  const handleRefresh = () => {
    setOfflineNotice(null);
    if (typeof navigator !== 'undefined' && !navigator.onLine) {
      setIsOffline(true);
    } else {
      setIsOffline(false);
    }
    onRefresh();
  };

  useEffect(() => {
    handleRefresh();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [onRefresh]);

  const isOnlineWithLiveData = !isOffline && !priceError && !isLoadingPrices;
  const networkPlans = plans.filter((p) => p.network.toLowerCase() === network.toLowerCase());
  const categories = useMemo(() => {
    if (!isOnlineWithLiveData) return [];
    const base = Array.from(new Set(networkPlans.map((p) => p.category)));
    // Only 9mobile includes a Daily category when online even if vtu_prices has no Daily rows.
    if (network.toLowerCase() === '9mobile' && !base.some((c) => c.toLowerCase() === 'daily')) {
      base.unshift('Daily');
    }
    return ['All', ...base];
  }, [networkPlans, network, isOnlineWithLiveData]);
  const visible =
    category === 'All'
      ? networkPlans
      : networkPlans.filter((p) => p.category.toLowerCase() === category.toLowerCase());

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-2xl font-bold">Data Bundles</h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">Live rates with instant delivery</p>
        </div>
        <button
          onClick={handleRefresh}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold hover:bg-slate-100 dark:hover:bg-navy-card"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoadingPrices ? 'animate-spin' : ''}`} /> Refresh Prices
        </button>
      </div>

      <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-5 space-y-4">
        <div className="grid grid-cols-4 gap-3">
          {TELECOMS.map((t) => (
            <button
              key={t.code}
              onClick={() => {
                setManualNetwork(t.code);
                setCategory('All');
              }}
              className={`rounded-xl border p-3 flex flex-col items-center gap-1.5 ${
                network === t.code ? 'border-brand bg-brand-light/60 dark:bg-brand-dark/30' : 'border-slate-200 dark:border-navy-outline'
              }`}
            >
              <ProviderBadge code={t.code} size="sm" active={network === t.code} />
              <span className="text-xs font-semibold">{t.code}</span>
            </button>
          ))}
        </div>

        <div className="relative">
          <input
            type="tel"
            maxLength={18}
            value={phone}
            onChange={(e) => setPhone(e.target.value)}
            placeholder="Recipient Nigerian phone..."
            className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-3 pr-28 text-sm font-mono focus:outline-none focus:ring-2 focus:ring-brand"
          />
          <div className="absolute right-3 top-1/2 -translate-y-1/2">
            <NetworkPill network={detected} />
          </div>
        </div>

        {categories.length > 1 && (
          <div className="flex flex-wrap gap-2">
            {categories.map((c) => (
              <button
                key={c}
                onClick={() => setCategory(c)}
                className={`px-3 py-1.5 rounded-full text-xs font-semibold ${
                  category === c
                    ? 'bg-brand text-white'
                    : 'bg-slate-100 dark:bg-navy-card text-slate-600 dark:text-slate-300'
                }`}
              >
                {c}
              </button>
            ))}
          </div>
        )}
      </div>

      {offlineNotice && !priceError && !isOffline && (
        <PriceErrorCard message={offlineNotice} onRetry={handleRefresh} isOffline />
      )}

      {isLoadingPrices && plans.length === 0 ? (
        <PriceLoadingCard label={`Loading live ${network} data plans...`} />
      ) : priceError ? (
        <PriceErrorCard
          message={priceError}
          onRetry={handleRefresh}
          isOffline={isOffline || isOfflineMessage(priceError)}
        />
      ) : isOffline ? (
        <PriceErrorCard message={OFFLINE_MESSAGE} onRetry={handleRefresh} isOffline />
      ) : visible.length === 0 ? (
        <PriceEmptyCard
          message={
            network.toLowerCase() === '9mobile' && category.toLowerCase() === 'daily'
              ? 'No data plans available'
              : `No data plans available for ${network}.`
          }
          onRetry={handleRefresh}
        />
      ) : (
        <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {visible.map((plan) => (
            <button
              key={plan.id}
              onClick={() => {
                if (typeof navigator !== 'undefined' && !navigator.onLine) {
                  setIsOffline(true);
                  setOfflineNotice(OFFLINE_MESSAGE);
                  return;
                }
                if (isValidNigerianPhone(phone)) {
                  setOfflineNotice(null);
                  setPendingPlan(plan);
                }
              }}
              className="text-left rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline hover:border-brand p-4 flex items-center justify-between gap-3 transition"
            >
              <div className="flex items-center gap-3">
                <ProviderBadge code={plan.network} size="md" />
                <div>
                  <div className="font-bold text-sm">
                    {plan.network} {plan.sizeLabel}
                  </div>
                  <div className="text-xs text-slate-500">
                    {plan.category} • {plan.validity}
                  </div>
                </div>
              </div>
              <div className="font-bold text-brand font-tabular">{formatNaira(plan.price)}</div>
            </button>
          ))}
        </div>
      )}

      {pendingPlan && (
        <PinConfirmModal
          title="Confirm Data Bundle"
          subtitle={`${pendingPlan.network} ${pendingPlan.sizeLabel} • ${formatNaira(pendingPlan.price)} to ${normalizeNigerianPhone(phone)}`}
          providerCode={pendingPlan.network}
          verifyPin={verifyPin}
          onClose={() => setPendingPlan(null)}
          onConfirm={() => {
            const p = pendingPlan;
            setPendingPlan(null);
            onPurchase({
              serviceType: 'DATA',
              provider: p.network,
              serviceId: p.serviceId,
              plan: p.plan,
              recipient: normalizeNigerianPhone(phone),
              amount: p.price,
              cashbackRate: p.cashbackPercent / 100,
              title: `${p.network} ${p.sizeLabel}`,
            });
          }}
        />
      )}
    </div>
  );
};

export const BillsView: React.FC<{
  initialTab?: 'electricity' | 'cable' | 'education';
  cablePlans: CablePlan[];
  examProducts: ExamProduct[];
  electricityRates: VariableServiceRate[];
  isLoadingPrices: boolean;
  priceError: string | null;
  onRefresh: () => void;
  verifyPin: (pin: string) => boolean;
  onPurchase: (p: PurchasePayload) => void;
}> = ({
  initialTab = 'electricity',
  cablePlans,
  examProducts,
  electricityRates,
  isLoadingPrices,
  priceError,
  onRefresh,
  verifyPin,
  onPurchase,
}) => {
  const [tab, setTab] = useState(initialTab);
  const [disco, setDisco] = useState('IKEDC');
  const [meter, setMeter] = useState('');
  const [meterType, setMeterType] = useState<'Prepaid' | 'Postpaid'>('Prepaid');
  const [elecAmount, setElecAmount] = useState('2000');
  const [validatedMeterName, setValidatedMeterName] = useState<string | null>(null);

  const [cableProv, setCableProv] = useState('DStv');
  const [smartcard, setSmartcard] = useState('');
  const [validatedCableName, setValidatedCableName] = useState<string | null>(null);

  const [selectedExamId, setSelectedExamId] = useState<string | null>(null);
  const [examQty, setExamQty] = useState(1);
  const [jambCode, setJambCode] = useState('');

  const [pending, setPending] = useState<PurchasePayload | null>(null);

  useEffect(() => {
    onRefresh();
  }, [tab, onRefresh]);

  const liveElecRate = useMemo(() => findElectricityRate(electricityRates, disco), [electricityRates, disco]);
  const elecCashbackPercent = liveElecRate?.cashbackPercent ?? 0;
  const elecCashbackRate = elecCashbackPercent / 100;
  const elecNumeric = Number(elecAmount) || 0;

  const visibleCablePlans = useMemo(
    () => cablePlans.filter((p) => p.provider.toLowerCase() === cableProv.toLowerCase()),
    [cablePlans, cableProv],
  );
  const selectedExam = useMemo(
    () => examProducts.find((x) => x.id === selectedExamId) ?? examProducts[0] ?? null,
    [examProducts, selectedExamId],
  );

  return (
    <div className="space-y-5 max-w-3xl">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-2xl font-bold">Bill Payments</h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">Electricity, Cable TV &amp; Education Exam PINs</p>
        </div>
        <button
          onClick={onRefresh}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoadingPrices ? 'animate-spin' : ''}`} /> Refresh Prices
        </button>
      </div>

      <div className="inline-flex rounded-xl bg-slate-200/70 dark:bg-navy-card p-1">
        {(['electricity', 'cable', 'education'] as const).map((t) => (
          <button
            key={t}
            onClick={() => setTab(t)}
            className={`px-4 py-2 rounded-lg text-xs font-semibold capitalize transition ${
              tab === t ? 'bg-white dark:bg-navy-surface shadow-sm text-brand' : 'text-slate-600 dark:text-slate-300'
            }`}
          >
            {t === 'cable' ? 'Cable TV' : t}
          </button>
        ))}
      </div>

      {tab === 'electricity' && (
        <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4">
          {priceError && <PriceErrorCard message={priceError} onRetry={onRefresh} />}
          <div className="flex flex-wrap gap-2">
            {DISCOS.map((d) => (
              <button
                key={d.code}
                onClick={() => { setDisco(d.code); setValidatedMeterName(null); }}
                className={`p-2 rounded-xl border flex flex-col items-center gap-1 ${
                  disco === d.code ? 'border-brand bg-brand-light/60 dark:bg-brand-dark/30' : 'border-slate-200 dark:border-navy-outline'
                }`}
              >
                <ProviderBadge code={d.code} size="sm" active={disco === d.code} />
                <span className="text-[10px] font-semibold">{d.code}</span>
              </button>
            ))}
          </div>
          <div className="flex gap-2">
            {(['Prepaid', 'Postpaid'] as const).map((m) => (
              <button
                key={m}
                onClick={() => setMeterType(m)}
                className={`px-4 py-1.5 rounded-full text-xs font-semibold ${
                  meterType === m ? 'bg-brand text-white' : 'bg-slate-100 dark:bg-navy-card'
                }`}
              >
                {m}
              </button>
            ))}
          </div>
          <div className="flex gap-2">
            <input
              value={meter}
              onChange={(e) => { setMeter(e.target.value.replace(/\D/g, '').slice(0, 13)); setValidatedMeterName(null); }}
              placeholder="Meter number"
              className="flex-1 rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-sm font-mono"
            />
            <button
              onClick={() => meter.length >= 6 && setValidatedMeterName(`${disco} ${meterType} Customer (${meter.slice(-4)})`)}
              className="rounded-xl border border-brand text-brand px-4 py-2.5 text-xs font-semibold"
            >
              Validate
            </button>
          </div>
          {validatedMeterName && <p className="text-xs font-semibold text-blue-600 dark:text-blue-400">{validatedMeterName}</p>}
          <input
            type="number"
            min={500}
            value={elecAmount}
            onChange={(e) => setElecAmount(e.target.value)}
            placeholder="Amount (minimum ₦500)"
            className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-sm font-tabular"
          />
          <div className="rounded-xl bg-slate-50 dark:bg-navy-card p-3.5 text-xs space-y-1">
            <div className="flex justify-between">
              <span className="text-slate-500">
                {elecCashbackPercent > 0 ? `Cashback (${formatPct(elecCashbackPercent)})` : 'Cashback'}
              </span>
              <span className="text-blue-600 dark:text-violet-300 font-semibold">
                +{formatNaira(elecNumeric * elecCashbackRate)}
              </span>
            </div>
          </div>
          <button
            disabled={meter.length < 6 || elecNumeric < 500}
            onClick={() =>
              setPending({
                serviceType: 'ELECTRICITY',
                provider: disco,
                serviceId: liveElecRate?.serviceId || disco.toLowerCase(),
                recipient: meter,
                amount: elecNumeric,
                cashbackRate: elecCashbackRate,
                title: `${disco} ${meterType}`,
                customerName: validatedMeterName ?? 'Meter Customer',
              })
            }
            className="w-full rounded-xl bg-brand disabled:opacity-50 text-white py-3 text-sm font-semibold"
          >
            Pay {formatNaira(elecNumeric)}
          </button>
        </div>
      )}

      {tab === 'cable' && (
        <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4">
          <div className="grid grid-cols-4 gap-3">
            {CABLE_PROVIDERS.map((cp) => (
              <button
                key={cp.code}
                onClick={() => { setCableProv(cp.code); setValidatedCableName(null); }}
                className={`rounded-xl border p-3 flex flex-col items-center gap-1 ${
                  cableProv === cp.code ? 'border-brand bg-brand-light/60 dark:bg-brand-dark/30' : 'border-slate-200 dark:border-navy-outline'
                }`}
              >
                <ProviderBadge code={cp.code} size="sm" active={cableProv === cp.code} />
                <span className="text-xs font-semibold">{cp.code}</span>
              </button>
            ))}
          </div>
          <div className="flex gap-2">
            <input
              value={smartcard}
              onChange={(e) => { setSmartcard(e.target.value.replace(/\D/g, '').slice(0, 12)); setValidatedCableName(null); }}
              placeholder="Smartcard / IUC number"
              className="flex-1 rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-sm font-mono"
            />
            <button
              onClick={() => smartcard.length >= 6 && setValidatedCableName(`${cableProv} Subscriber (${smartcard.slice(-4)})`)}
              className="rounded-xl border border-brand text-brand px-4 py-2.5 text-xs font-semibold"
            >
              Validate
            </button>
          </div>
          {validatedCableName && <p className="text-xs font-semibold text-blue-600 dark:text-blue-400">{validatedCableName}</p>}
          {isLoadingPrices && cablePlans.length === 0 ? (
            <PriceLoadingCard label={`Loading live ${cableProv} bouquets...`} />
          ) : priceError ? (
            <PriceErrorCard message={priceError} onRetry={onRefresh} />
          ) : visibleCablePlans.length === 0 ? (
            <PriceEmptyCard message={`No active ${cableProv} plans found.`} onRetry={onRefresh} />
          ) : (
            <div className="grid sm:grid-cols-2 gap-3">
              {visibleCablePlans.map((p) => (
                <button
                  key={p.id}
                  disabled={smartcard.length < 6}
                  onClick={() =>
                    setPending({
                      serviceType: 'CABLE_TV',
                      provider: p.provider,
                      serviceId: p.serviceId,
                      plan: p.plan,
                      recipient: smartcard,
                      amount: p.price,
                      cashbackRate: p.cashbackPercent / 100,
                      title: p.name,
                      customerName: validatedCableName ?? 'Cable Subscriber',
                    })
                  }
                  className="rounded-xl border border-slate-200 dark:border-navy-outline hover:border-brand disabled:opacity-50 p-4 flex justify-between items-center"
                >
                  <span className="font-semibold text-sm">{p.name}</span>
                  <span className="font-bold text-brand font-tabular">{formatNaira(p.price)}</span>
                </button>
              ))}
            </div>
          )}
        </div>
      )}

      {tab === 'education' && (
        <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4">
          {isLoadingPrices && examProducts.length === 0 ? (
            <PriceLoadingCard label="Loading live exam PIN prices..." />
          ) : priceError ? (
            <PriceErrorCard message={priceError} onRetry={onRefresh} />
          ) : examProducts.length === 0 ? (
            <PriceEmptyCard message="No active exam PIN products found." onRetry={onRefresh} />
          ) : (
            <>
              <div className="grid sm:grid-cols-2 gap-3">
                {examProducts.map((ex) => (
                  <button
                    key={ex.id}
                    onClick={() => setSelectedExamId(ex.id)}
                    className={`text-left rounded-xl border p-4 flex items-center justify-between gap-3 ${
                      selectedExam?.id === ex.id ? 'border-brand bg-brand-light/60 dark:bg-brand-dark/30' : 'border-slate-200 dark:border-navy-outline'
                    }`}
                  >
                    <div className="flex items-center gap-3">
                      <ProviderBadge code={ex.code} size="md" active={selectedExam?.id === ex.id} />
                      <div>
                        <div className="font-bold text-sm">{ex.name}</div>
                        <div className="text-xs text-slate-500">{ex.description}</div>
                      </div>
                    </div>
                    <div className="font-bold text-brand font-tabular">{formatNaira(ex.price)}</div>
                  </button>
                ))}
              </div>
              {selectedExam?.code === 'JAMB' && (
                <input
                  value={jambCode}
                  onChange={(e) => setJambCode(e.target.value)}
                  placeholder="JAMB Profile Code"
                  className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-sm font-mono"
                />
              )}
              <div className="flex items-center justify-between">
                <span className="text-sm font-semibold">Quantity</span>
                <div className="flex gap-2">
                  {[1, 2, 3, 5].map((q) => (
                    <button
                      key={q}
                      onClick={() => setExamQty(q)}
                      className={`px-3 py-1.5 rounded-lg text-xs font-semibold ${
                        examQty === q ? 'bg-brand text-white' : 'bg-slate-100 dark:bg-navy-card'
                      }`}
                    >
                      x{q}
                    </button>
                  ))}
                </div>
              </div>
              {selectedExam && (
                <button
                  disabled={selectedExam.code === 'JAMB' && !jambCode.trim()}
                  onClick={() =>
                    setPending({
                      serviceType: 'EDUCATION',
                      provider: selectedExam.code,
                      serviceId: selectedExam.serviceId,
                      plan: selectedExam.plan,
                      quantity: examQty,
                      recipient: jambCode || selectedExam.code,
                      amount: selectedExam.price * examQty,
                      cashbackRate: selectedExam.cashbackPercent / 100,
                      title: `${selectedExam.code} Exam PIN (x${examQty})`,
                    })
                  }
                  className="w-full rounded-xl bg-brand disabled:opacity-50 text-white py-3 text-sm font-semibold"
                >
                  Buy {selectedExam.code} (x{examQty}) • {formatNaira(selectedExam.price * examQty)}
                </button>
              )}
            </>
          )}
        </div>
      )}

      {pending && (
        <PinConfirmModal
          title={`Confirm ${pending.title}`}
          subtitle={`${pending.provider} • ${pending.recipient} • ${formatNaira(pending.amount)}`}
          providerCode={pending.provider}
          verifyPin={verifyPin}
          onClose={() => setPending(null)}
          onConfirm={() => {
            const p = pending;
            setPending(null);
            onPurchase(p);
          }}
        />
      )}
    </div>
  );
};

export const DynamicAccountView: React.FC<{
  permanentAccount: { bank: string; number: string; name: string } | null;
  dynamicAccount: { bank: string; number: string; name: string; expires: string } | null;
  isCreatingPermanent: boolean;
  permanentError: string | null;
  isCreatingDynamic: boolean;
  dynamicError: string | null;
  onCreatePermanent: (nin?: string) => void;
  onGenerate: (amount: number) => void;
  onPreviewCredit: (amount: number) => void;
  onToast: (msg: string) => void;
}> = ({
  permanentAccount,
  dynamicAccount,
  isCreatingPermanent,
  permanentError,
  isCreatingDynamic,
  dynamicError,
  onCreatePermanent,
  onGenerate,
  onPreviewCredit,
  onToast,
}) => {
  const [amount, setAmount] = useState('5000');
  const [nin, setNin] = useState('');

  return (
    <div className="space-y-6 max-w-4xl">
      <div>
        <h2 className="text-2xl font-bold">Virtual Accounts</h2>
        <p className="text-sm text-slate-500 dark:text-slate-400">
          Create your dedicated permanent account or generate a one-time funding bank account.
        </p>
      </div>

      <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4">
        <div className="text-base font-bold">Permanent Virtual Account</div>
        {permanentAccount ? (
          <div className="rounded-2xl bg-brand-light dark:bg-brand-dark/40 border border-brand/30 p-5 flex flex-wrap items-center justify-between gap-4">
            <div className="space-y-1">
              <div className="text-xs font-semibold text-brand-dark dark:text-indigo-200">
                {permanentAccount.bank}
              </div>
              <div className="text-3xl font-extrabold font-mono tracking-wide">{permanentAccount.number}</div>
              <div className="text-xs text-slate-600 dark:text-slate-300">{permanentAccount.name}</div>
            </div>
            <button
              type="button"
              onClick={() => {
                navigator.clipboard?.writeText(permanentAccount.number);
                onToast('Permanent account copied');
              }}
              className="inline-flex items-center gap-1.5 rounded-xl bg-white dark:bg-navy-surface px-4 py-2 text-xs font-semibold border border-slate-200 dark:border-navy-outline"
            >
              <Copy className="w-3.5 h-3.5" /> Copy Account
            </button>
          </div>
        ) : (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              const cleanNin = nin.replace(/\D/g, '');
              onCreatePermanent(cleanNin || undefined);
            }}
            className="flex flex-wrap gap-3 items-end"
          >
            <div className="flex-1 min-w-[200px]">
              <label className="text-xs font-semibold text-slate-500">NIN (Optional, 11 digits)</label>
              <input
                type="text"
                inputMode="numeric"
                maxLength={11}
                placeholder="Only if required by your bank"
                value={nin}
                onChange={(e) => setNin(e.target.value.replace(/\D/g, '').slice(0, 11))}
                className="mt-1 w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-sm font-mono"
              />
            </div>
            <button
              type="submit"
              disabled={isCreatingPermanent}
              className="inline-flex items-center gap-2 rounded-xl bg-brand hover:bg-brand-dark disabled:opacity-60 text-white px-5 py-2.5 text-sm font-semibold"
            >
              <Building2 className="w-4 h-4" />
              {isCreatingPermanent ? 'Creating...' : 'Create Permanent Account'}
            </button>
            {permanentError && (
              <div className="w-full text-xs font-medium text-red-600 dark:text-red-400">{permanentError}</div>
            )}
          </form>
        )}
      </div>

      <form
        onSubmit={(e) => {
          e.preventDefault();
          onGenerate(Number(amount) || 5000);
        }}
        className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 flex flex-wrap gap-3 items-end"
      >
        <div className="w-full text-base font-bold">One-Time Dynamic Account</div>
        <div className="flex-1 min-w-[200px]">
          <label className="text-xs font-semibold text-slate-500">Funding Amount (₦)</label>
          <input
            type="number"
            min={100}
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            className="mt-1 w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-sm font-tabular"
          />
        </div>
        <button
          type="submit"
          disabled={isCreatingDynamic}
          className="inline-flex items-center gap-2 rounded-xl bg-brand hover:bg-brand-dark disabled:opacity-60 text-white px-5 py-2.5 text-sm font-semibold"
        >
          <Building2 className="w-4 h-4" />
          {isCreatingDynamic ? 'Generating...' : 'Generate Account'}
        </button>
        {dynamicError && (
          <div className="w-full text-xs font-medium text-red-600 dark:text-red-400">{dynamicError}</div>
        )}
      </form>

      {dynamicAccount && (
        <div className="rounded-2xl bg-brand-light dark:bg-brand-dark/40 border border-brand/30 p-6 flex flex-wrap items-center justify-between gap-4">
          <div className="space-y-1">
            <div className="text-xs font-semibold text-brand-dark dark:text-indigo-200">
              Flutterwave MFB • {dynamicAccount.expires}
            </div>
            <div className="text-3xl font-extrabold font-mono tracking-wide">{dynamicAccount.number}</div>
            <div className="text-xs text-slate-600 dark:text-slate-300">Wallet topup</div>
          </div>
          <div className="flex gap-2">
            <button
              onClick={() => {
                navigator.clipboard?.writeText(dynamicAccount.number);
                onToast('Account number copied');
              }}
              className="inline-flex items-center gap-1.5 rounded-xl bg-white dark:bg-navy-surface px-4 py-2 text-xs font-semibold border border-slate-200 dark:border-navy-outline"
            >
              <Copy className="w-3.5 h-3.5" /> Copy
            </button>
            <button
              onClick={() => onPreviewCredit(Number(amount) || 5000)}
              className="rounded-xl bg-brand text-white px-4 py-2 text-xs font-semibold"
            >
              Credit Preview Wallet
            </button>
          </div>
        </div>
      )}

      <div>
        <h3 className="text-base font-bold mb-3">Quick Launch Nigerian Banks</h3>
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3">
          {BANKING_APPS.map((b) => (
            <a
              key={b.name}
              href={b.url}
              target="_blank"
              rel="noopener noreferrer"
              className="rounded-xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline hover:border-brand p-3 flex items-center gap-2.5 transition"
            >
              {b.logoUrl ? (
                <img
                  src={b.logoUrl}
                  alt={`${b.name} logo`}
                  className="w-9 h-9 rounded-lg object-contain shrink-0"
                />
              ) : (
                <div
                  style={{ backgroundColor: b.bg }}
                  className="w-9 h-9 rounded-lg text-white text-xs font-bold flex items-center justify-center shrink-0"
                >
                  {b.short}
                </div>
              )}
              <span className="text-xs font-semibold truncate flex-1">{b.name}</span>
              <ExternalLink className="w-3.5 h-3.5 text-slate-400" />
            </a>
          ))}
        </div>
      </div>
    </div>
  );
};

export const HistoryView: React.FC<{
  transactions: TransactionRecord[];
  onOpenReceipt: (tx: TransactionRecord) => void;
  onDelete: (id: string) => void;
  onClearAll: () => void;
}> = ({ transactions, onOpenReceipt, onDelete, onClearAll }) => {
  const filters = ['ALL', 'AIRTIME', 'DATA', 'ELECTRICITY', 'CABLE_TV', 'EDUCATION', 'WALLET_FUNDING'] as const;
  const [filter, setFilter] = useState<(typeof filters)[number]>('ALL');

  const visible =
    filter === 'ALL' ? transactions : transactions.filter((t) => t.serviceType === filter);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-2xl font-bold">Transaction History</h2>
          <p className="text-sm text-slate-500">{visible.length} records</p>
        </div>
        {transactions.length > 0 && (
          <button
            onClick={() => {
              if (window.confirm('Clear all transaction history?')) onClearAll();
            }}
            className="inline-flex items-center gap-1.5 rounded-xl border border-red-300 text-red-600 px-3.5 py-2 text-xs font-semibold hover:bg-red-50 dark:hover:bg-red-950/30"
          >
            <Trash2 className="w-3.5 h-3.5" /> Clear All
          </button>
        )}
      </div>

      <div className="flex flex-wrap gap-2">
        {filters.map((f) => (
          <button
            key={f}
            onClick={() => setFilter(f)}
            className={`px-3 py-1.5 rounded-full text-xs font-semibold transition ${
              filter === f
                ? 'bg-brand text-white'
                : 'bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline'
            }`}
          >
            {f.replace('_', ' ')}
          </button>
        ))}
      </div>

      <div className="space-y-2.5">
        {visible.length === 0 ? (
          <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-12 text-center text-sm text-slate-500">
            No transactions match this filter.
          </div>
        ) : (
          visible.map((tx) => (
            <div
              key={tx.id}
              onClick={() => onOpenReceipt(tx)}
              className="cursor-pointer rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline hover:border-brand p-4 flex items-center gap-3 transition"
            >
              <ProviderBadge code={tx.provider} size="md" />
              <div className="flex-1 min-w-0">
                <div className="font-semibold text-sm truncate">{tx.title}</div>
                <div className="text-xs text-slate-500 truncate">
                  {tx.recipient} • {tx.createdAt}
                </div>
              </div>
              <div className="text-right">
                <div className={`font-bold text-sm font-tabular ${tx.serviceType === 'WALLET_FUNDING' ? 'text-blue-500' : ''}`}>
                  {tx.serviceType === 'WALLET_FUNDING' ? '+' : '-'}
                  {formatNaira(tx.amount)}
                </div>
                <div className="text-[11px] font-semibold text-violet-500">{tx.status}</div>
              </div>
              <button
                onClick={(e) => {
                  e.stopPropagation();
                  if (window.confirm('Delete this transaction?')) onDelete(tx.id);
                }}
                className="p-2 rounded-lg text-slate-400 hover:text-red-500 hover:bg-red-50 dark:hover:bg-red-950/30"
              >
                <Trash2 className="w-4 h-4" />
              </button>
            </div>
          ))
        )}
      </div>
    </div>
  );
};

export const DevForumView: React.FC<{
  apiKey: string;
  webhookUrl: string;
  dailyCalls: number;
  topics: ForumTopic[];
  onGenerateKey: () => void;
  onSaveWebhook: (url: string) => void;
  onToggleLike: (id: string) => void;
  onCreateTopic: (title: string, category: string, body: string) => void;
  onAddReply: (topicId: string, body: string) => void;
  onToast: (msg: string) => void;
}> = ({
  apiKey,
  webhookUrl,
  dailyCalls,
  topics,
  onGenerateKey,
  onSaveWebhook,
  onToggleLike,
  onCreateTopic,
  onAddReply,
  onToast,
}) => {
  const [wh, setWh] = useState(webhookUrl);
  const [cat, setCat] = useState('All');
  const [title, setTitle] = useState('');
  const [body, setBody] = useState('');
  const [replyDrafts, setReplyDrafts] = useState<Record<string, string>>({});

  const visible = cat === 'All' ? topics : topics.filter((t) => t.category === cat);
  const masked = apiKey ? `${apiKey.slice(0, 10)}••••••••••••${apiKey.slice(-4)}` : 'Not generated yet';

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold">Developers Hub &amp; Forum</h2>
        <p className="text-sm text-slate-500">API keys, webhooks, stats &amp; community Q&amp;A</p>
      </div>

      <div className="grid sm:grid-cols-3 gap-4">
        <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-4">
          <div className="text-xs text-slate-500">Daily API Calls</div>
          <div className="text-2xl font-extrabold text-brand font-tabular">{dailyCalls}</div>
        </div>
        <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-4">
          <div className="text-xs text-slate-500">Rate Limit</div>
          <div className="text-2xl font-extrabold text-brand font-tabular">120/min</div>
        </div>
        <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-4">
          <div className="text-xs text-slate-500">API Status</div>
          <div className="text-lg font-bold text-emerald-600 dark:text-emerald-400">Active</div>
        </div>
      </div>

      <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2 font-bold">
            <KeyRound className="w-4 h-4 text-brand" /> Developer API Key
          </div>
          <button
            onClick={() => {
              if (!apiKey || window.confirm('Regenerate API key? Previous key will be revoked.')) {
                onGenerateKey();
              }
            }}
            className="rounded-xl bg-brand text-white px-4 py-2 text-xs font-semibold"
          >
            {apiKey ? 'Regenerate Key' : 'Generate Key'}
          </button>
        </div>
        <div className="flex items-center justify-between rounded-xl bg-slate-100 dark:bg-navy-card px-4 py-3 font-mono text-xs">
          <span className="truncate">{masked}</span>
          {apiKey && (
            <button
              onClick={() => {
                navigator.clipboard?.writeText(apiKey);
                onToast('API key copied');
              }}
              className="p-1.5 rounded-lg hover:bg-slate-200 dark:hover:bg-navy-outline"
            >
              <Copy className="w-4 h-4" />
            </button>
          )}
        </div>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            onSaveWebhook(wh);
          }}
          className="flex gap-2"
        >
          <input
            value={wh}
            onChange={(e) => setWh(e.target.value)}
            placeholder="Webhook URL (https://...)"
            className="flex-1 rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-sm font-mono"
          />
          <button type="submit" className="rounded-xl border border-brand text-brand px-4 py-2.5 text-xs font-semibold">
            Save Webhook
          </button>
        </form>
      </div>

      <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-5 space-y-3">
        <h3 className="font-bold text-sm">Start a Community Topic</h3>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (!title.trim() || !body.trim()) return;
            onCreateTopic(title, cat === 'All' ? 'Integrations' : cat, body);
            setTitle('');
            setBody('');
          }}
          className="space-y-2.5"
        >
          <input
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="Topic title..."
            className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2 text-sm"
          />
          <textarea
            value={body}
            onChange={(e) => setBody(e.target.value)}
            placeholder="Share your integration question or tip..."
            rows={2}
            className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2 text-sm"
          />
          <button type="submit" className="rounded-xl bg-brand text-white px-4 py-2 text-xs font-semibold">
            Publish Topic
          </button>
        </form>
      </div>

      <div className="flex flex-wrap gap-2">
        {['All', 'Announcements', 'Integrations', 'Troubleshooting', 'General'].map((c) => (
          <button
            key={c}
            onClick={() => setCat(c)}
            className={`px-3 py-1.5 rounded-full text-xs font-semibold ${
              cat === c ? 'bg-brand text-white' : 'bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline'
            }`}
          >
            {c}
          </button>
        ))}
      </div>

      <div className="space-y-4">
        {visible.map((t) => (
          <div
            key={t.id}
            className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-5 space-y-3"
          >
            <div className="flex items-center gap-2 text-xs">
              {t.isPinned && <Pin className="w-3.5 h-3.5 text-brand" />}
              <span className="px-2.5 py-0.5 rounded-full bg-brand-light dark:bg-brand-dark/40 text-brand font-semibold">
                {t.category}
              </span>
              <span className="text-slate-400 ml-auto">{t.createdAt}</span>
            </div>
            <h4 className="font-bold">{t.title}</h4>
            <p className="text-sm text-slate-600 dark:text-slate-300">{t.body}</p>
            <div className="flex items-center justify-between text-xs text-slate-500">
              <span>by {t.author}</span>
              <button
                onClick={() => onToggleLike(t.id)}
                className={`inline-flex items-center gap-1 font-semibold ${t.likedByMe ? 'text-red-500' : ''}`}
              >
                <Heart className={`w-4 h-4 ${t.likedByMe ? 'fill-red-500' : ''}`} /> {t.likes}
              </button>
            </div>
            {t.replies.map((r) => (
              <div key={r.id} className="rounded-xl bg-slate-50 dark:bg-navy-card px-3 py-2 text-xs">
                <span className="font-semibold">{r.author}</span>{' '}
                <span className="text-slate-400">• {r.createdAt}</span>
                <p className="mt-0.5">{r.body}</p>
              </div>
            ))}
            <form
              onSubmit={(e) => {
                e.preventDefault();
                const val = (replyDrafts[t.id] ?? '').trim();
                if (!val) return;
                onAddReply(t.id, val);
                setReplyDrafts((prev) => ({ ...prev, [t.id]: '' }));
              }}
              className="flex gap-2"
            >
              <input
                value={replyDrafts[t.id] ?? ''}
                onChange={(e) => setReplyDrafts((prev) => ({ ...prev, [t.id]: e.target.value }))}
                placeholder="Write a reply and press Enter..."
                className="flex-1 rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-3 py-2 text-xs"
              />
              <button type="submit" className="rounded-xl bg-slate-100 dark:bg-navy-card px-3 py-2">
                <Send className="w-3.5 h-3.5" />
              </button>
            </form>
          </div>
        ))}
      </div>
    </div>
  );
};

export const SecurityView: React.FC<{
  user: { fullName: string; email: string; phone: string; avatarUrl?: string };
  darkMode: boolean;
  onToggleDark: () => void;
  onLockNow: () => void;
  onChangePin: (oldPin: string, newPin: string) => void;
  onUpdateAvatarUrl: (url: string) => void;
  onRemoveAvatar: () => void;
  onEmailUpdated: (email: string) => void;
  onDeleteAccount: () => void;
  onLogout: () => void;
  onToast: (msg: string) => void;
}> = ({
  user,
  darkMode,
  onToggleDark,
  onLockNow,
  onChangePin,
  onUpdateAvatarUrl,
  onRemoveAvatar,
  onEmailUpdated,
  onDeleteAccount,
  onLogout,
  onToast,
}) => {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [avatarUrl, setAvatarUrl] = useState(
    user.avatarUrl && user.avatarUrl.startsWith('https://') ? user.avatarUrl : '',
  );

  useEffect(() => {
    setAvatarUrl(user.avatarUrl && user.avatarUrl.startsWith('https://') ? user.avatarUrl : '');
  }, [user.avatarUrl]);

  const handleAvatarFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      onToast('Please choose a valid image file.');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      const img = new Image();
      img.onload = () => {
        const maxDim = 256;
        const ratio = Math.min(maxDim / img.width, maxDim / img.height, 1);
        const canvas = document.createElement('canvas');
        canvas.width = Math.max(1, Math.round(img.width * ratio));
        canvas.height = Math.max(1, Math.round(img.height * ratio));
        const ctx = canvas.getContext('2d');
        if (!ctx) return onToast('Could not process selected image.');
        ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
        const dataUrl = canvas.toDataURL('image/jpeg', 0.85);
        onUpdateAvatarUrl(dataUrl);
      };
      img.onerror = () => onToast('Could not load selected image.');
      if (typeof reader.result === 'string') img.src = reader.result;
    };
    reader.readAsDataURL(file);
  };
  const [oldPin, setOldPin] = useState('');
  const [newPin, setNewPin] = useState('');
  const [newPass, setNewPass] = useState('');
  const [confirmPass, setConfirmPass] = useState('');
  const [passLoading, setPassLoading] = useState(false);

  // Change Email (OTP) state — keep showing old user.email until verified
  const [newEmailInput, setNewEmailInput] = useState('');
  const [pendingNewEmail, setPendingNewEmail] = useState('');
  const [emailOtpOpen, setEmailOtpOpen] = useState(false);
  const [emailRequiresBoth, setEmailRequiresBoth] = useState(false);
  const [oldEmailVerified, setOldEmailVerified] = useState(false);
  const [newEmailVerified, setNewEmailVerified] = useState(false);
  const [oldCode, setOldCode] = useState('');
  const [newCode, setNewCode] = useState('');
  const [emailErr, setEmailErr] = useState<string | null>(null);
  const [emailInfo, setEmailInfo] = useState<string | null>(null);
  const [emailLoading, setEmailLoading] = useState(false);
  const [emailCountdown, setEmailCountdown] = useState(0);

  useEffect(() => {
    if (emailCountdown <= 0) return;
    const t = window.setInterval(() => setEmailCountdown((s) => (s <= 1 ? 0 : s - 1)), 1000);
    return () => window.clearInterval(t);
  }, [emailCountdown]);

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (newPass.length < 6) return onToast('Password must be at least 6 characters.');
    if (newPass !== confirmPass) return onToast('Passwords do not match.');
    setPassLoading(true);
    const res = await gw('/auth/v1/user', { method: 'PUT', body: { password: newPass } });
    setPassLoading(false);
    if (!res.ok) return onToast(res.error ?? 'Could not update password.');
    setNewPass('');
    setConfirmPass('');
    onToast('Password updated successfully.');
  };

  const handleStartEmailChange = async (e: React.FormEvent) => {
    e.preventDefault();
    const clean = newEmailInput.trim();
    if (!clean.includes('@')) return setEmailErr('Enter a valid email address.');
    if (clean.toLowerCase() === user.email.toLowerCase()) {
      return setEmailErr('Enter a different email address.');
    }
    setEmailLoading(true);
    setEmailErr(null);
    setEmailInfo(null);
    const res = await gw<GatewayUser>('/auth/v1/user', { method: 'PUT', body: { email: clean } });
    setEmailLoading(false);
    if (!res.ok) return setEmailErr(res.error ?? 'Could not start email change.');

    const msg = String(res.data?.msg ?? res.data?.message ?? '').toLowerCase();
    const both = msg.includes('both') || msg.includes('each') || msg.includes('two');
    setPendingNewEmail(clean);
    setEmailRequiresBoth(both);
    setOldEmailVerified(false);
    setNewEmailVerified(false);
    setOldCode('');
    setNewCode('');
    setEmailCountdown(60);
    setEmailOtpOpen(true);
    setEmailInfo(
      both
        ? `Enter the codes sent to both ${user.email} and ${clean}.`
        : `Enter the confirmation code sent to ${clean}.`,
    );
  };

  const handleVerifyEmailChange = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleanNew = newCode.replace(/\D/g, '');
    const cleanOld = oldCode.replace(/\D/g, '');
    if (emailRequiresBoth && !oldEmailVerified && (cleanOld.length < 6 || cleanOld.length > 10)) {
      return setEmailErr(`Enter the 6–10 digit code sent to ${user.email}.`);
    }
    if (!newEmailVerified && (cleanNew.length < 6 || cleanNew.length > 10)) {
      return setEmailErr(`Enter the 6–10 digit code sent to ${pendingNewEmail}.`);
    }

    setEmailLoading(true);
    setEmailErr(null);
    setEmailInfo(null);

    if (emailRequiresBoth && !oldEmailVerified) {
      const rOld = await gw('/auth/v1/verify', {
        method: 'POST',
        body: { type: 'email_change', email: user.email, token: cleanOld },
        accessToken: '',
      });
      if (!rOld.ok) {
        setEmailLoading(false);
        return setEmailErr(`Old email code: ${rOld.error ?? 'Incorrect or expired code.'}`);
      }
      setOldEmailVerified(true);
    }

    if (!newEmailVerified) {
      const rNew = await gw('/auth/v1/verify', {
        method: 'POST',
        body: { type: 'email_change', email: pendingNewEmail, token: cleanNew },
        accessToken: '',
      });
      if (!rNew.ok) {
        setEmailLoading(false);
        return setEmailErr(rNew.error ?? 'Incorrect or expired code.');
      }
      setNewEmailVerified(true);
    }

    // Refresh displayed email via GET /auth/v1/user
    const refreshed = await gw<GatewayUser>('/auth/v1/user', { method: 'GET' });
    const confirmedEmail = refreshed.data?.email || pendingNewEmail;
    onEmailUpdated(confirmedEmail);
    setEmailLoading(false);
    setEmailOtpOpen(false);
    setNewEmailInput('');
    setPendingNewEmail('');
    setOldCode('');
    setNewCode('');
    onToast(`Email updated to ${confirmedEmail}.`);
  };

  const handleResendEmailOtp = async () => {
    if (!pendingNewEmail) return;
    setEmailLoading(true);
    setEmailErr(null);
    setEmailInfo(null);
    const res = await gw('/auth/v1/resend', {
      method: 'POST',
      body: { type: 'email_change', email: pendingNewEmail },
      accessToken: '',
    });
    setEmailLoading(false);
    if (!res.ok) return setEmailErr(res.error ?? 'Could not resend code.');
    setEmailCountdown(60);
    setEmailInfo('A new confirmation code was sent.');
  };

  return (
    <div className="max-w-3xl space-y-6">
      <h2 className="text-2xl font-bold">Profile &amp; Security</h2>

      <input
        ref={fileInputRef}
        type="file"
        accept="image/*"
        className="hidden"
        onChange={handleAvatarFile}
      />

      <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4">
        <div className="flex flex-wrap items-center gap-4">
          <button
            type="button"
            onClick={() => fileInputRef.current?.click()}
            title={user.avatarUrl ? 'Change profile picture' : 'Add profile picture'}
            className="relative w-16 h-16 rounded-full bg-brand-light dark:bg-brand-dark/50 text-brand flex items-center justify-center font-bold text-xl overflow-hidden group shrink-0"
          >
            {user.avatarUrl ? (
              <img src={user.avatarUrl} alt={user.fullName} className="w-full h-full object-cover" />
            ) : (
              user.fullName.charAt(0).toUpperCase()
            )}
            <span className="absolute inset-0 bg-black/35 opacity-0 group-hover:opacity-100 flex items-center justify-center text-white transition">
              <Camera className="w-5 h-5" />
            </span>
          </button>
          <div className="flex-1 min-w-[200px]">
            <div className="font-bold text-lg">{user.fullName}</div>
            <div className="text-sm text-slate-500">{user.email}</div>
            <div className="text-xs font-mono text-brand">{user.phone}</div>
          </div>
          <button
            onClick={onLockNow}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold"
          >
            <Lock className="w-3.5 h-3.5" /> Lock App Now
          </button>
        </div>

        <div className="flex flex-wrap gap-2 pt-2 border-t border-slate-200 dark:border-navy-outline">
          <button
            type="button"
            onClick={() => fileInputRef.current?.click()}
            className="inline-flex items-center gap-1.5 rounded-xl bg-brand hover:bg-brand-dark text-white px-4 py-2 text-xs font-semibold"
          >
            <Camera className="w-3.5 h-3.5" />
            {user.avatarUrl ? 'Change Photo' : 'Add Photo'}
          </button>
          {user.avatarUrl && (
            <button
              type="button"
              onClick={onRemoveAvatar}
              className="inline-flex items-center gap-1.5 rounded-xl border border-red-300 dark:border-red-500/40 text-red-600 dark:text-red-400 px-4 py-2 text-xs font-semibold hover:bg-red-50 dark:hover:bg-red-950/30"
            >
              <Trash2 className="w-3.5 h-3.5" />
              Remove Photo
            </button>
          )}
        </div>
      </div>

      <form
        onSubmit={(e) => {
          e.preventDefault();
          onUpdateAvatarUrl(avatarUrl);
        }}
        className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-3"
      >
        <h3 className="font-bold text-sm">Or Set Profile Picture from URL</h3>
        <div className="flex gap-2">
          <input
            value={avatarUrl}
            onChange={(e) => setAvatarUrl(e.target.value)}
            placeholder="https://example.com/photo.jpg"
            className="flex-1 rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2 text-sm"
          />
          <button type="submit" className="rounded-xl bg-brand text-white px-4 py-2 text-xs font-semibold">
            Save
          </button>
        </div>
      </form>

      <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4">
        <div className="flex items-center justify-between">
          <div>
            <div className="font-semibold text-sm">Navy Dark Theme</div>
            <div className="text-xs text-slate-500">Switch between Light and Navy Dark palette</div>
          </div>
          <button
            onClick={onToggleDark}
            className={`px-4 py-1.5 rounded-full text-xs font-semibold ${darkMode ? 'bg-brand text-white' : 'bg-slate-200 text-slate-800'}`}
          >
            {darkMode ? 'Dark On' : 'Light On'}
          </button>
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            onChangePin(oldPin, newPin);
            setOldPin('');
            setNewPin('');
          }}
          className="pt-3 border-t border-slate-200 dark:border-navy-outline space-y-3"
        >
          <div className="font-semibold text-sm">Change 4-Digit Transaction PIN</div>
          <div className="grid sm:grid-cols-2 gap-3">
            <input
              type="password"
              maxLength={4}
              value={oldPin}
              onChange={(e) => setOldPin(e.target.value.replace(/\D/g, '').slice(0, 4))}
              placeholder="Current PIN"
              className="rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2 text-sm font-mono"
            />
            <input
              type="password"
              maxLength={4}
              value={newPin}
              onChange={(e) => setNewPin(e.target.value.replace(/\D/g, '').slice(0, 4))}
              placeholder="New 4-digit PIN"
              className="rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2 text-sm font-mono"
            />
          </div>
          <button type="submit" className="rounded-xl bg-brand text-white px-4 py-2 text-xs font-semibold">
            Update PIN
          </button>
        </form>

        <form
          onSubmit={handleChangePassword}
          className="pt-3 border-t border-slate-200 dark:border-navy-outline space-y-3"
        >
          <div className="font-semibold text-sm">Change Account Password</div>
          <div className="grid sm:grid-cols-2 gap-3">
            <input
              type="password"
              value={newPass}
              onChange={(e) => setNewPass(e.target.value)}
              placeholder="New password (min 6 chars)"
              className="rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2 text-sm"
            />
            <input
              type="password"
              value={confirmPass}
              onChange={(e) => setConfirmPass(e.target.value)}
              placeholder="Confirm new password"
              className="rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2 text-sm"
            />
          </div>
          <button
            type="submit"
            disabled={passLoading}
            className="rounded-xl bg-brand disabled:opacity-50 text-white px-4 py-2 text-xs font-semibold"
          >
            {passLoading ? 'Updating...' : 'Update Password'}
          </button>
        </form>

        <div className="pt-3 border-t border-slate-200 dark:border-navy-outline space-y-3">
          <div>
            <div className="font-semibold text-sm">Change Email Address (Code Verification)</div>
            <div className="text-xs text-slate-500">
              Current email stays <span className="font-semibold">{user.email}</span> until confirmed.
            </div>
          </div>
          {!emailOtpOpen ? (
            <form onSubmit={handleStartEmailChange} className="space-y-2.5">
              <div className="flex gap-2">
                <input
                  type="email"
                  value={newEmailInput}
                  onChange={(e) => { setNewEmailInput(e.target.value); setEmailErr(null); }}
                  placeholder="New email address"
                  className="flex-1 rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2 text-sm"
                />
                <button
                  type="submit"
                  disabled={emailLoading}
                  className="rounded-xl bg-brand disabled:opacity-50 text-white px-4 py-2 text-xs font-semibold"
                >
                  Send Code
                </button>
              </div>
              {emailErr && <p className="text-xs text-red-500">{emailErr}</p>}
            </form>
          ) : (
            <form onSubmit={handleVerifyEmailChange} className="space-y-3 rounded-xl bg-slate-50 dark:bg-navy-card p-4">
              <label className="flex items-center gap-2 text-xs text-slate-600 dark:text-slate-300">
                <input
                  type="checkbox"
                  checked={emailRequiresBoth}
                  onChange={(e) => { setEmailRequiresBoth(e.target.checked); setEmailErr(null); }}
                />
                I received two codes (old &amp; new email)
              </label>
              {emailRequiresBoth && !oldEmailVerified && (
                <input
                  type="text"
                  inputMode="numeric"
                  maxLength={10}
                  value={oldCode}
                  onChange={(e) => setOldCode(e.target.value.replace(/\D/g, '').slice(0, 10))}
                  placeholder={`Code sent to ${user.email}`}
                  className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-white dark:bg-navy-surface px-4 py-2.5 text-sm font-mono tracking-widest"
                />
              )}
              {emailRequiresBoth && oldEmailVerified && (
                <p className="text-xs text-blue-600 dark:text-blue-400 font-semibold">Old email verified.</p>
              )}
              {!newEmailVerified && (
                <input
                  type="text"
                  inputMode="numeric"
                  maxLength={10}
                  value={newCode}
                  onChange={(e) => setNewCode(e.target.value.replace(/\D/g, '').slice(0, 10))}
                  placeholder={`Code sent to ${pendingNewEmail}`}
                  className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-white dark:bg-navy-surface px-4 py-2.5 text-sm font-mono tracking-widest"
                />
              )}
              {emailErr && <p className="text-xs text-red-500">{emailErr}</p>}
              {emailInfo && <p className="text-xs text-brand font-medium">{emailInfo}</p>}
              <div className="flex flex-wrap items-center justify-between gap-2">
                <button
                  type="button"
                  disabled={emailCountdown > 0 || emailLoading}
                  onClick={handleResendEmailOtp}
                  className="text-xs font-semibold text-brand disabled:text-slate-400 hover:underline"
                >
                  {emailCountdown > 0 ? `Resend code (${emailCountdown}s)` : 'Resend code'}
                </button>
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => { setEmailOtpOpen(false); setEmailErr(null); setEmailInfo(null); }}
                    className="rounded-lg border border-slate-300 dark:border-navy-outline px-3 py-1.5 text-xs font-semibold"
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    disabled={emailLoading}
                    className="rounded-lg bg-brand disabled:opacity-50 text-white px-4 py-1.5 text-xs font-semibold"
                  >
                    {emailLoading ? 'Verifying...' : 'Verify'}
                  </button>
                </div>
              </div>
            </form>
          )}
        </div>
      </div>

      <CustomerSupportCard onToast={onToast} />

      <div className="space-y-2.5">
        <button
          onClick={onLogout}
          className="w-full rounded-xl bg-red-500 hover:bg-red-600 text-white py-3 text-sm font-semibold"
        >
          Sign Out
        </button>
        <button
          onClick={() => {
            if (window.confirm('Delete your Dr Data account permanently? This cannot be undone.')) {
              onDeleteAccount();
            }
          }}
          className="w-full rounded-xl border border-red-400 text-red-600 dark:text-red-400 hover:bg-red-50 dark:hover:bg-red-950/30 py-2.5 text-xs font-semibold"
        >
          Delete Account
        </button>
      </div>
    </div>
  );
};
