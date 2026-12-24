import React, { useEffect, useMemo, useRef, useState } from 'react';
import { gw, OFFLINE_MESSAGE, verifyVtuCustomer, type GatewayUser } from '../lib/gateway';
import {
  ArrowLeft,
  Building2,
  Camera,
  CheckCircle2,
  Copy,
  ExternalLink,
  Heart,
  Images,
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
  dataPackageTabsFor,
  DISCOS,
  filterDataPlansByTab,
  findAirtimeRate,
  findElectricityRate,
  networkAccentHex,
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
import { NetworkCircleLogo, NetworkPill, ProviderBadge } from './Badges';
import { CustomerSupportCard, DataPlanTitle, PinConfirmModal } from './Modals';

interface PurchasePayload {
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
  verifyPin: (pin: string) => boolean | Promise<boolean>;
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
          summaryLabel={`${network} Airtime`}
          summaryAmount={formatNaira(numericAmount)}
          summaryRecipient={normalizeNigerianPhone(phone)}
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
  verifyPin: (pin: string) => boolean | Promise<boolean>;
  onPurchase: (p: PurchasePayload) => void;
}> = ({ defaultPhone, plans, isLoadingPrices, priceError, onRefresh, verifyPin, onPurchase }) => {
  const [phone, setPhone] = useState(defaultPhone);
  const detected = useMemo(() => detectNetworkFromPhone(phone), [phone]);
  const [manualNetwork, setManualNetwork] = useState(detectNetworkFromPhone(defaultPhone) ?? 'MTN');
  const network = detected ?? manualNetwork;
  const [activeTab, setActiveTab] = useState('SME Data');
  const [pendingPlan, setPendingPlan] = useState<DataPlan | null>(null);
  const [highlightedPlan, setHighlightedPlan] = useState<DataPlan | null>(null);
  const [phoneHintError, setPhoneHintError] = useState<string | null>(null);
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
    setPhoneHintError(null);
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
  const networkPlans = useMemo(
    () => plans.filter((p) => p.network.toLowerCase() === network.toLowerCase()),
    [plans, network],
  );
  const packageTabs = useMemo(() => {
    if (!isOnlineWithLiveData) return [];
    return dataPackageTabsFor(network, networkPlans);
  }, [networkPlans, network, isOnlineWithLiveData]);

  useEffect(() => {
    if (packageTabs.length > 0 && !packageTabs.some((t) => t.toLowerCase() === activeTab.toLowerCase())) {
      setActiveTab(packageTabs[0]);
    }
  }, [packageTabs, activeTab]);

  const visible = useMemo(
    () => filterDataPlansByTab(network, activeTab, networkPlans),
    [networkPlans, network, activeTab],
  );

  useEffect(() => {
    if (highlightedPlan && !visible.some((p) => p.id === highlightedPlan.id)) {
      setHighlightedPlan(null);
    }
  }, [visible, highlightedPlan]);

  return (
    <div className="space-y-5 max-w-2xl">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-2xl font-bold">Buy Data Bundle</h2>
        <button
          onClick={handleRefresh}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold hover:bg-slate-100 dark:hover:bg-navy-card"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoadingPrices ? 'animate-spin' : ''}`} /> Refresh
        </button>
      </div>

      {/* 1. Select Network */}
      <div className="space-y-2.5">
        <h3 className="text-sm font-bold">1. Select Network</h3>
        <div className="grid grid-cols-4 gap-3">
          {TELECOMS.map((t) => {
            const active = network.toLowerCase() === t.code.toLowerCase();
            return (
              <button
                type="button"
                key={t.code}
                onClick={() => {
                  setManualNetwork(t.code);
                  setActiveTab('SME Data');
                  setHighlightedPlan(null);
                }}
                style={active ? { borderColor: networkAccentHex(t.code) } : undefined}
                className={`rounded-2xl bg-white dark:bg-navy-surface p-3 flex flex-col items-center gap-2 transition ${
                  active ? 'border-2' : 'border border-slate-200 dark:border-navy-outline'
                }`}
              >
                <ProviderBadge code={t.code} size="md" active={false} />
                <span className="text-xs font-semibold">{t.code}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* 2. Recipient Phone */}
      <div className="space-y-2.5">
        <h3 className="text-sm font-bold">2. Recipient Phone</h3>
        <div
          className={`flex items-center rounded-2xl border px-3 py-2.5 bg-white dark:bg-navy-surface/50 ${
            phoneHintError ? 'border-red-500' : 'border-slate-300 dark:border-navy-outline'
          }`}
        >
          <div className="relative flex items-center gap-1 pr-3 mr-3 border-r border-slate-300 dark:border-navy-outline shrink-0">
            <NetworkCircleLogo code={network} size={30} />
            <span className="text-emerald-500 text-xs">▾</span>
            <select
              aria-label="Choose network"
              value={network}
              onChange={(e) => {
                setManualNetwork(e.target.value);
                setActiveTab('SME Data');
                setHighlightedPlan(null);
              }}
              className="absolute inset-0 opacity-0 cursor-pointer"
            >
              {TELECOMS.map((t) => (
                <option key={t.code} value={t.code}>
                  {t.code}
                </option>
              ))}
            </select>
          </div>
          <input
            type="tel"
            maxLength={18}
            value={phone}
            onChange={(e) => {
              setPhone(e.target.value);
              setPhoneHintError(null);
            }}
            placeholder="Enter destination phone number"
            className="flex-1 bg-transparent text-sm focus:outline-none placeholder:text-slate-400"
          />
        </div>
        {phoneHintError && <p className="text-xs text-red-600 dark:text-red-400">{phoneHintError}</p>}
      </div>

      {/* 3. Select Package Type */}
      {packageTabs.length > 0 && (
        <div className="space-y-1">
          <h3 className="text-sm font-bold">3. Select Package Type</h3>
          <div className="flex overflow-x-auto border-b border-slate-200 dark:border-navy-outline gap-2 no-scrollbar">
            {packageTabs.map((tab) => {
              const active = activeTab.toLowerCase() === tab.toLowerCase();
              return (
                <button
                  type="button"
                  key={tab}
                  onClick={() => {
                    setActiveTab(tab);
                    setHighlightedPlan(null);
                  }}
                  className={`shrink-0 px-3 py-3 text-sm whitespace-nowrap border-b-[3px] transition ${
                    active
                      ? 'border-emerald-500 text-emerald-500 font-bold'
                      : 'border-transparent text-emerald-500/70 font-medium hover:text-emerald-500'
                  }`}
                >
                  {tab}
                </button>
              );
            })}
          </div>
        </div>
      )}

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
        <PriceEmptyCard message="No data plans available" onRetry={handleRefresh} />
      ) : (
        <div className="space-y-3">
          {visible.map((plan) => {
            const validityText =
              plan.validity.trim().replace(/^validity\s*:\s*/i, '') || 'Live plan';
            const isSelected = highlightedPlan?.id === plan.id;
            return (
              <button
                type="button"
                key={plan.id}
                onClick={() => {
                  setOfflineNotice(null);
                  setPhoneHintError(null);
                  setHighlightedPlan(plan);
                }}
                className={`w-full text-left rounded-2xl px-4 py-3.5 flex items-center justify-between gap-3 transition ${
                  isSelected
                    ? 'border-2 border-emerald-500 bg-emerald-500/10 dark:bg-emerald-500/15'
                    : 'bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline hover:border-emerald-500/70'
                }`}
              >
                <div className="flex items-center gap-3.5 min-w-0 flex-1">
                  <NetworkCircleLogo code={plan.network} size={44} />
                  <div className="min-w-0 flex-1 space-y-1.5">
                    <div className="text-slate-900 dark:text-white">
                      <DataPlanTitle
                        text={plan.sizeLabel}
                        sizeClassName="text-[18px] font-extrabold"
                        baseClassName="text-sm font-semibold"
                      />
                    </div>
                    <div className="flex items-center gap-2 flex-wrap">
                      <span className="rounded-md bg-slate-100 dark:bg-navy-card px-2 py-0.5 text-[10px] font-semibold text-slate-600 dark:text-slate-300 whitespace-nowrap">
                        {plan.category}
                      </span>
                      <span className="text-xs text-slate-500 dark:text-slate-400 whitespace-nowrap">
                        Validity: {validityText}
                      </span>
                    </div>
                  </div>
                </div>
                <div className="flex items-center gap-1.5 shrink-0">
                  <span className="text-[15px] font-bold text-emerald-500 font-tabular">
                    {formatNaira(plan.price)}
                  </span>
                  {isSelected && <CheckCircle2 className="w-4 h-4 text-emerald-500" />}
                </div>
              </button>
            );
          })}
        </div>
      )}

      {/* Sticky bottom Select a Bundle button */}
      <div className="sticky bottom-0 -mx-1 px-1 pt-3 pb-2 bg-slate-50/95 dark:bg-navy-bg/95 backdrop-blur border-t border-slate-200/70 dark:border-navy-outline/60">
        <button
          type="button"
          disabled={!highlightedPlan}
          onClick={() => {
            if (!highlightedPlan) return;
            if (typeof navigator !== 'undefined' && !navigator.onLine) {
              setIsOffline(true);
              setOfflineNotice(OFFLINE_MESSAGE);
              return;
            }
            if (!isValidNigerianPhone(phone)) {
              setPhoneHintError('Enter a valid destination Nigerian phone number.');
              return;
            }
            setOfflineNotice(null);
            setPhoneHintError(null);
            setPendingPlan(highlightedPlan);
          }}
          className={`w-full h-14 rounded-2xl text-sm font-bold transition ${
            highlightedPlan
              ? 'bg-emerald-500 hover:bg-emerald-600 text-white shadow-sm'
              : 'bg-slate-200 dark:bg-navy-card text-slate-500 dark:text-slate-400 cursor-not-allowed'
          }`}
        >
          {highlightedPlan ? `Buy ${formatNaira(highlightedPlan.price)}` : 'Select a Bundle'}
        </button>
      </div>

      {pendingPlan && (() => {
        const displayPlanName = pendingPlan.sizeLabel.toLowerCase().includes(pendingPlan.network.toLowerCase())
          ? pendingPlan.sizeLabel
          : `${pendingPlan.network} ${pendingPlan.sizeLabel}`;
        const confirmValidity =
          pendingPlan.validity.trim().replace(/^validity\s*:\s*/i, '') || 'Live plan';
        return (
        <PinConfirmModal
          title="Confirm Data Bundle"
          subtitle={`${displayPlanName} • ${formatNaira(pendingPlan.price)} to ${normalizeNigerianPhone(phone)}`}
          summaryLabel={displayPlanName}
          summaryAmount={formatNaira(pendingPlan.price)}
          summaryRecipient={normalizeNigerianPhone(phone)}
          summaryBadge={pendingPlan.category}
          summaryValidity={confirmValidity}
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
        );
      })()}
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
  verifyPin: (pin: string) => boolean | Promise<boolean>;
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
  const [meterVerifyError, setMeterVerifyError] = useState<string | null>(null);
  const [isVerifyingMeter, setIsVerifyingMeter] = useState(false);

  const [cableProv, setCableProv] = useState('DStv');
  const [smartcard, setSmartcard] = useState('');
  const [validatedCableName, setValidatedCableName] = useState<string | null>(null);
  const [cableVerifyError, setCableVerifyError] = useState<string | null>(null);
  const [isVerifyingCable, setIsVerifyingCable] = useState(false);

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
              type="button"
              disabled={meter.length < 6 || isVerifyingMeter}
              onClick={async () => {
                if (meter.length < 6 || isVerifyingMeter) return;
                setIsVerifyingMeter(true);
                setMeterVerifyError(null);
                setValidatedMeterName(null);
                const rawDisco = (liveElecRate?.serviceId || disco).trim().toLowerCase();
                const discoMap: Record<string, string> = {
                  ikedc: 'ikeja-electric',
                  ekedc: 'eko-electric',
                  aedc: 'abuja-electric',
                  ibedc: 'ibadan-electric',
                  eedc: 'enugu-electric',
                  phed: 'portharcourt-electric',
                  kedco: 'kano-electric',
                  kaedco: 'kaduna-electric',
                  jed: 'jos-electric',
                  bedc: 'benin-electric',
                };
                const sid = rawDisco.includes('-electric') ? rawDisco : discoMap[rawDisco] ?? rawDisco;
                const res = await verifyVtuCustomer('electricity_verify', sid, meter);
                setIsVerifyingMeter(false);
                if (res.ok && res.customerName) {
                  setValidatedMeterName(res.customerName);
                } else {
                  setMeterVerifyError(res.error ?? 'Purchase failed. Please try again later.');
                }
              }}
              className="rounded-xl border border-brand text-brand px-4 py-2.5 text-xs font-semibold disabled:opacity-50"
            >
              {isVerifyingMeter ? 'Validating...' : 'Validate'}
            </button>
          </div>
          {validatedMeterName && <p className="text-xs font-semibold text-blue-600 dark:text-blue-400">{validatedMeterName}</p>}
          {meterVerifyError && <p className="text-xs font-medium text-red-600 dark:text-red-400">{meterVerifyError}</p>}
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
                meterType: meterType.toLowerCase(),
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
              type="button"
              disabled={smartcard.length < 6 || isVerifyingCable}
              onClick={async () => {
                if (smartcard.length < 6 || isVerifyingCable) return;
                setIsVerifyingCable(true);
                setCableVerifyError(null);
                setValidatedCableName(null);
                const res = await verifyVtuCustomer('cable_verify', cableProv.toLowerCase(), smartcard);
                setIsVerifyingCable(false);
                if (res.ok && res.customerName) {
                  setValidatedCableName(res.customerName);
                } else {
                  setCableVerifyError(res.error ?? 'Purchase failed. Please try again later.');
                }
              }}
              className="rounded-xl border border-brand text-brand px-4 py-2.5 text-xs font-semibold disabled:opacity-50"
            >
              {isVerifyingCable ? 'Validating...' : 'Validate'}
            </button>
          </div>
          {validatedCableName && <p className="text-xs font-semibold text-blue-600 dark:text-blue-400">{validatedCableName}</p>}
          {cableVerifyError && <p className="text-xs font-medium text-red-600 dark:text-red-400">{cableVerifyError}</p>}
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
          summaryLabel={pending.title}
          summaryAmount={formatNaira(pending.amount)}
          summaryRecipient={pending.recipient}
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
  permanentAccount: { bank: string; number: string; name: string; status?: string } | null;
  permanentAccountLoaded?: boolean;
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
  permanentAccountLoaded = true,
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
              {permanentAccount.status && (
                <div className="text-xs font-semibold text-brand dark:text-indigo-200 capitalize">
                  Status: {permanentAccount.status}
                </div>
              )}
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
        ) : !permanentAccountLoaded ? (
          <div className="text-sm text-slate-500 dark:text-slate-400">Checking account status...</div>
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
  isLoading: boolean;
  error: string | null;
  onRefresh: () => void;
  onOpenReceipt: (tx: TransactionRecord) => void;
}> = ({ transactions, isLoading, error, onRefresh, onOpenReceipt }) => {
  const filters = ['ALL', 'AIRTIME', 'DATA', 'ELECTRICITY', 'CABLE_TV', 'EDUCATION', 'WALLET_FUNDING'] as const;
  const [filter, setFilter] = useState<(typeof filters)[number]>('ALL');

  const visible =
    filter === 'ALL'
      ? transactions
      : transactions.filter((t) => (t.serviceType || '').toUpperCase() === filter);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-2xl font-bold">Transaction History</h2>
          <p className="text-sm text-slate-500">{visible.length} records</p>
        </div>
        <button
          type="button"
          onClick={onRefresh}
          disabled={isLoading}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 dark:border-navy-outline px-3.5 py-2 text-xs font-semibold hover:bg-slate-100 dark:hover:bg-navy-card disabled:opacity-60"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} /> Refresh
        </button>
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

      {error && transactions.length > 0 && (
        <div className="rounded-xl bg-red-50 dark:bg-red-950/30 border border-red-200 dark:border-red-900 px-4 py-3 flex items-center justify-between gap-3">
          <span className="text-xs text-red-700 dark:text-red-300">{error}</span>
          <button
            type="button"
            onClick={onRefresh}
            className="text-xs font-semibold text-red-700 dark:text-red-300 underline shrink-0"
          >
            Retry
          </button>
        </div>
      )}

      <div className="space-y-2.5">
        {isLoading && transactions.length === 0 ? (
          <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-12 flex flex-col items-center justify-center gap-3 text-sm text-slate-500">
            <RefreshCw className="w-6 h-6 animate-spin text-brand" />
            <span>Loading transactions...</span>
          </div>
        ) : error && transactions.length === 0 ? (
          <div className="rounded-2xl bg-red-50 dark:bg-red-950/30 border border-red-200 dark:border-red-900 p-10 text-center space-y-3">
            <p className="text-sm text-red-700 dark:text-red-300">{error}</p>
            <button
              type="button"
              onClick={onRefresh}
              className="inline-flex items-center gap-2 rounded-xl bg-brand hover:bg-brand-dark text-white px-4 py-2 text-xs font-semibold"
            >
              <RefreshCw className="w-3.5 h-3.5" /> Retry
            </button>
          </div>
        ) : transactions.length === 0 ? (
          <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-12 text-center text-sm text-slate-500">
            No transactions yet
          </div>
        ) : visible.length === 0 ? (
          <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-12 text-center text-sm text-slate-500">
            No transactions match this filter.
          </div>
        ) : (
          visible.map((tx) => {
            const isFunding = (tx.serviceType || '').toUpperCase() === 'WALLET_FUNDING';
            const subtitle = [tx.recipient, tx.createdAt || tx.orderId || tx.reference].filter(Boolean).join(' • ');
            return (
              <div
                key={tx.listKey || tx.orderId || tx.reference || tx.id}
                onClick={() => onOpenReceipt(tx)}
                className="cursor-pointer rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline hover:border-brand p-4 flex items-center gap-3 transition"
              >
                {tx.provider && <ProviderBadge code={tx.provider} size="md" />}
                <div className="flex-1 min-w-0">
                  <div className="font-semibold text-sm truncate">{tx.title || 'Transaction'}</div>
                  {subtitle && <div className="text-xs text-slate-500 truncate">{subtitle}</div>}
                </div>
                <div className="text-right shrink-0">
                  <div className={`font-bold text-sm font-tabular ${isFunding ? 'text-blue-500' : ''}`}>
                    {isFunding ? '+' : '-'}
                    {formatNaira(tx.amount)}
                  </div>
                  <div className="text-[11px] font-semibold text-violet-500">{tx.status || 'UNKNOWN'}</div>
                </div>
              </div>
            );
          })
        )}
      </div>
    </div>
  );
};

export const DevForumView: React.FC<{
  apiKeyInfo: {
    keyPrefix: string;
    last4: string;
    isActive: boolean;
    lastUsedAt: string | null;
    lastRotatedAt: string | null;
  } | null;
  isLoadingApiKeyInfo: boolean;
  isGeneratingApiKey: boolean;
  apiKeyError: string | null;
  onFetchApiKeyInfo: () => Promise<{
    ok: boolean;
    info: {
      keyPrefix: string;
      last4: string;
      isActive: boolean;
      lastUsedAt: string | null;
      lastRotatedAt: string | null;
    } | null;
    error: string | null;
  }>;
  onRevealApiKey: () => Promise<{
    ok: boolean;
    result:
      | { status: 'success'; apiKey: string }
      | { status: 'unavailable'; message: string }
      | { status: 'none' }
      | null;
    error: string | null;
  }>;
  webhookUrl: string;
  dailyCalls: number;
  topics: ForumTopic[];
  onGenerateKey: () => Promise<boolean>;
  onSaveWebhook: (url: string) => void;
  onToggleLike: (id: string) => void;
  onCreateTopic: (title: string, category: string, body: string) => void;
  onAddReply: (topicId: string, body: string) => void;
  onToast: (msg: string) => void;
}> = ({
  apiKeyInfo,
  isLoadingApiKeyInfo,
  isGeneratingApiKey,
  apiKeyError,
  onFetchApiKeyInfo,
  onRevealApiKey,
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
  const [confirmRegen, setConfirmRegen] = useState(false);
  // Keep the full API key strictly in component memory while the card is mounted.
  const [revealedFullKey, setRevealedFullKey] = useState<string | null>(null);
  const [revealUnavailableMsg, setRevealUnavailableMsg] = useState<string | null>(null);
  const [revealStatusNone, setRevealStatusNone] = useState(false);
  const [isRevealingKey, setIsRevealingKey] = useState(false);
  const [localKeyError, setLocalKeyError] = useState<string | null>(null);

  const loadApiKeyCard = async () => {
    setIsRevealingKey(true);
    setLocalKeyError(null);
    setRevealUnavailableMsg(null);
    setRevealStatusNone(false);
    const infoRes = await onFetchApiKeyInfo();
    if (!infoRes.ok) {
      setRevealedFullKey(null);
      setIsRevealingKey(false);
      setLocalKeyError(infoRes.error ?? 'Could not load API key status.');
      return;
    }
    if (!infoRes.info) {
      setRevealedFullKey(null);
      setRevealStatusNone(true);
      setIsRevealingKey(false);
      return;
    }
    const revealRes = await onRevealApiKey();
    setIsRevealingKey(false);
    if (!revealRes.ok || !revealRes.result) {
      setRevealedFullKey(null);
      setLocalKeyError(revealRes.error ?? 'Could not load API key.');
      return;
    }
    if (revealRes.result.status === 'success') {
      setRevealedFullKey(revealRes.result.apiKey);
      setRevealUnavailableMsg(null);
      setRevealStatusNone(false);
    } else if (revealRes.result.status === 'unavailable') {
      setRevealedFullKey(null);
      setRevealUnavailableMsg('Tap Regenerate Key once to enable viewing your full key.');
      setRevealStatusNone(false);
    } else {
      setRevealedFullKey(null);
      setRevealUnavailableMsg(null);
      setRevealStatusNone(true);
    }
  };

  React.useEffect(() => {
    void loadApiKeyCard();
    return () => {
      setRevealedFullKey(null);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const visible = cat === 'All' ? topics : topics.filter((t) => t.category === cat);
  const hasKey = Boolean(apiKeyInfo && !revealStatusNone);
  const displayKeyValue = !hasKey
    ? 'No API key generated yet'
    : revealedFullKey
      ? revealedFullKey
      : `${apiKeyInfo!.keyPrefix.slice(0, 8)}••••••••••••${apiKeyInfo!.last4}`;
  const isCardBusy = isLoadingApiKeyInfo || isRevealingKey;
  const combinedError = localKeyError ?? apiKeyError;

  const runGenerate = async () => {
    const ok = await onGenerateKey();
    if (ok) {
      await loadApiKeyCard();
    }
  };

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
          {isCardBusy && <span className="text-xs text-slate-500">Loading...</span>}
        </div>
        {combinedError && (
          <div className="flex items-center justify-between gap-3 rounded-xl bg-red-50 dark:bg-red-950/40 border border-red-200 dark:border-red-900 px-3.5 py-2.5 text-xs text-red-600 dark:text-red-400">
            <span>{combinedError}</span>
            <button
              type="button"
              onClick={() => void loadApiKeyCard()}
              disabled={isCardBusy}
              className="font-semibold underline shrink-0"
            >
              Retry
            </button>
          </div>
        )}
        {isCardBusy && !apiKeyInfo && !revealedFullKey ? (
          <div className="rounded-xl bg-slate-100 dark:bg-navy-card px-4 py-3 text-xs text-slate-500">
            Loading API key...
          </div>
        ) : (
          <div className="space-y-1.5">
            <div className="flex items-center justify-between gap-2 rounded-xl bg-slate-100 dark:bg-navy-card px-4 py-3 font-mono text-xs">
              <span className="break-all">{displayKeyValue}</span>
              {hasKey && revealedFullKey && (
                <button
                  type="button"
                  onClick={() => {
                    navigator.clipboard?.writeText(revealedFullKey);
                    onToast('Copied');
                  }}
                  className="p-1.5 rounded-lg hover:bg-slate-200 dark:hover:bg-navy-outline shrink-0"
                  aria-label="Copy API key"
                >
                  <Copy className="w-4 h-4" />
                </button>
              )}
            </div>
            {hasKey && apiKeyInfo && !apiKeyInfo.isActive && (
              <div className="text-xs font-semibold text-red-600 dark:text-red-400">Key disabled</div>
            )}
            {hasKey && !revealedFullKey && revealUnavailableMsg && (
              <div className="text-xs text-slate-500 dark:text-slate-400">{revealUnavailableMsg}</div>
            )}
            {hasKey && apiKeyInfo && (apiKeyInfo.lastUsedAt || apiKeyInfo.lastRotatedAt) && (
              <div className="text-[11px] text-slate-500 dark:text-slate-400 space-y-0.5">
                {apiKeyInfo.lastUsedAt && <div>Last used: {apiKeyInfo.lastUsedAt}</div>}
                {apiKeyInfo.lastRotatedAt && <div>Last rotated: {apiKeyInfo.lastRotatedAt}</div>}
              </div>
            )}
          </div>
        )}
        <button
          type="button"
          disabled={isGeneratingApiKey || isCardBusy}
          onClick={() => {
            if (!hasKey) {
              void runGenerate();
            } else {
              setConfirmRegen(true);
            }
          }}
          className="rounded-xl bg-brand text-white px-4 py-2 text-xs font-semibold disabled:opacity-50"
        >
          {isGeneratingApiKey ? 'Generating...' : hasKey ? 'Regenerate Key' : 'Generate Key'}
        </button>
        {confirmRegen && (
          <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-sm flex items-center justify-center p-4">
            <div className="w-full max-w-sm rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4 shadow-2xl">
              <h3 className="font-bold text-base">Regenerate API Key?</h3>
              <p className="text-sm text-slate-600 dark:text-slate-300">
                This will immediately stop your old key working.
              </p>
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setConfirmRegen(false)}
                  className="rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setConfirmRegen(false);
                    void runGenerate();
                  }}
                  className="rounded-xl bg-brand text-white px-4 py-2 text-xs font-semibold"
                >
                  Regenerate Key
                </button>
              </div>
            </div>
          </div>
        )}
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

      <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4">
        <div className="space-y-1">
          <div className="flex items-center gap-2 font-bold">
            <KeyRound className="w-4 h-4 text-brand" /> VTU API Endpoint
          </div>
          <p className="text-xs text-slate-500">
            Use your generated API key as a Bearer token to call Dr Data VTU services from your server.
          </p>
        </div>
        <div className="flex items-center justify-between gap-2 rounded-xl bg-slate-100 dark:bg-navy-card px-4 py-3 font-mono text-xs">
          <span className="break-all">https://ogqvphevsfqquevqzvga.supabase.co/functions/v1/vtu-api</span>
          <button
            type="button"
            onClick={() => {
              navigator.clipboard?.writeText('https://ogqvphevsfqquevqzvga.supabase.co/functions/v1/vtu-api');
              onToast('VTU API endpoint copied');
            }}
            className="p-1.5 rounded-lg hover:bg-slate-200 dark:hover:bg-navy-outline shrink-0"
            aria-label="Copy VTU API endpoint"
          >
            <Copy className="w-4 h-4" />
          </button>
        </div>
        <pre className="rounded-xl bg-slate-100 dark:bg-navy-card p-3.5 text-[11px] font-mono overflow-x-auto whitespace-pre-wrap break-all">{`curl -X POST https://ogqvphevsfqquevqzvga.supabase.co/functions/v1/vtu-api \\
  -H "Authorization: Bearer YOUR_API_KEY" \\
  -H "Content-Type: application/json" \\
  -d '{"reference":"DRD-1001","service":"data","network":"mtn","plan_id":"PLAN_CODE","phone":"08031234567"}'`}</pre>
        <button
          type="button"
          onClick={() => {
            const cmd = `curl -X POST https://ogqvphevsfqquevqzvga.supabase.co/functions/v1/vtu-api \\\n  -H "Authorization: Bearer YOUR_API_KEY" \\\n  -H "Content-Type: application/json" \\\n  -d '{"reference":"DRD-1001","service":"data","network":"mtn","plan_id":"PLAN_CODE","phone":"08031234567"}'`;
            navigator.clipboard?.writeText(cmd);
            onToast('VTU API cURL copied');
          }}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold hover:bg-slate-50 dark:hover:bg-navy-card"
        >
          <Copy className="w-3.5 h-3.5" /> Copy cURL
        </button>
        <div className="space-y-1.5 text-xs text-slate-600 dark:text-slate-300">
          <div className="font-semibold text-slate-800 dark:text-slate-100">Fields</div>
          <ul className="list-disc pl-5 space-y-1">
            <li>reference: required, 6 to 64 characters (letters, numbers, - _ .), new for every purchase</li>
            <li>service: airtime | data | cable | cable_verify | electricity | electricity_verify | exam_pin</li>
            <li>network: mtn | airtel | glo | 9mobile</li>
            <li>phone: for airtime and data</li>
            <li>amount: for airtime and electricity only</li>
            <li>plan_id: for data, cable and exam_pin</li>
            <li>quantity: 1 to 10, for exam_pin only</li>
          </ul>
        </div>
        <div className="pt-3 border-t border-slate-200 dark:border-navy-outline space-y-3">
          <div className="text-xs font-semibold text-slate-800 dark:text-slate-100">Check a purchase</div>
          <pre className="rounded-xl bg-slate-100 dark:bg-navy-card p-3.5 text-[11px] font-mono overflow-x-auto whitespace-pre-wrap break-all">{`curl "https://ogqvphevsfqquevqzvga.supabase.co/functions/v1/vtu-api?reference=DRD-1001" \\
  -H "Authorization: Bearer YOUR_API_KEY"`}</pre>
          <button
            type="button"
            onClick={() => {
              const cmd = `curl "https://ogqvphevsfqquevqzvga.supabase.co/functions/v1/vtu-api?reference=DRD-1001" \\\n  -H "Authorization: Bearer YOUR_API_KEY"`;
              navigator.clipboard?.writeText(cmd);
              onToast('Check Purchase cURL copied');
            }}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold hover:bg-slate-50 dark:hover:bg-navy-card"
          >
            <Copy className="w-3.5 h-3.5" /> Copy Check cURL
          </button>
        </div>
        <p className="text-xs font-medium text-slate-600 dark:text-slate-300">
          Keep your key on your server only. Purchases are charged to your wallet. Reusing a reference never buys twice.
        </p>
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
  user: {
    fullName: string;
    email: string;
    phone: string;
    avatarUrl?: string;
    permAccountNumber?: string;
    permBankName?: string;
    permAccountName?: string;
    vaStatus?: string;
    permanentAccountLoaded?: boolean;
  };
  darkMode: boolean;
  isCreatingPermanent?: boolean;
  permanentError?: string | null;
  isUploadingAvatar?: boolean;
  avatarError?: string | null;
  onBack?: () => void;
  onCreatePermanent?: (nin?: string) => void;
  onToggleDark: () => void;
  onLockNow: () => void;
  onChangePin: (oldPin: string, newPin: string) => void | Promise<void>;
  onUploadAvatarFile: (file: File) => void;
  onRemoveAvatar: () => void;
  onEmailUpdated: (email: string) => void;
  onDeleteAccount: () => void;
  onLogout: () => void;
  onToast: (msg: string) => void;
}> = ({
  user,
  darkMode,
  isCreatingPermanent = false,
  permanentError = null,
  isUploadingAvatar = false,
  avatarError = null,
  onBack,
  onCreatePermanent,
  onToggleDark,
  onLockNow,
  onChangePin,
  onUploadAvatarFile,
  onRemoveAvatar,
  onEmailUpdated,
  onDeleteAccount,
  onLogout,
  onToast,
}) => {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const cameraInputRef = useRef<HTMLInputElement | null>(null);
  const [inlineNin, setInlineNin] = useState('');
  const [avatarLoadFailed, setAvatarLoadFailed] = useState(false);
  const [showAvatarSheet, setShowAvatarSheet] = useState(false);
  const initials = useMemo(
    () =>
      user.fullName
        .trim()
        .split(/\s+/)
        .slice(0, 2)
        .map((p) => p.charAt(0).toUpperCase())
        .join('') || 'DD',
    [user.fullName],
  );
  const hasAvatar = Boolean(user.avatarUrl);
  const detectedNet = useMemo(() => detectNetworkFromPhone(user.phone || ''), [user.phone]);
  const hasPermAccount = Boolean(
    user.permAccountNumber &&
      user.permAccountNumber.trim() !== '' &&
      user.permAccountNumber.trim() !== '—',
  );
  const permBankLabel = user.permBankName || 'Dedicated Virtual Account';
  const permStatusLabel = user.vaStatus?.trim()
    ? user.vaStatus.trim().charAt(0).toUpperCase() + user.vaStatus.trim().slice(1)
    : 'Active';

  useEffect(() => {
    setAvatarLoadFailed(false);
  }, [user.avatarUrl]);

  const handleAvatarFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    onUploadAvatarFile(file);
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
    <div className="max-w-2xl mx-auto space-y-6">
      <div className="flex items-center gap-3 pb-2 border-b border-slate-200 dark:border-navy-outline">
        {onBack && (
          <button
            type="button"
            onClick={onBack}
            aria-label="Back"
            className="w-10 h-10 -ml-2 rounded-full flex items-center justify-center hover:bg-slate-100 dark:hover:bg-navy-card transition"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
        )}
        <h2 className="text-xl sm:text-2xl font-bold">Profile &amp; Security</h2>
      </div>

      <input
        ref={fileInputRef}
        type="file"
        accept="image/jpeg,image/png,image/webp"
        className="hidden"
        onChange={handleAvatarFile}
      />
      <input
        ref={cameraInputRef}
        type="file"
        accept="image/*"
        capture="user"
        className="hidden"
        onChange={handleAvatarFile}
      />

      {/* Centered Avatar, Name, Email, Phone & Network Pill */}
      <div className="flex flex-col items-center text-center pt-2 space-y-2">
        <div className="relative w-28 h-28 flex items-center justify-center">
          <button
            type="button"
            disabled={isUploadingAvatar}
            onClick={() => setShowAvatarSheet(true)}
            title={hasAvatar ? 'Update profile picture' : 'Add profile picture'}
            className="w-24 h-24 rounded-full bg-gradient-to-b from-[#10B981] to-[#0E7490] text-white flex items-center justify-center font-bold text-3xl overflow-hidden border-[3px] border-white shadow-md disabled:opacity-70"
          >
            {user.avatarUrl && !avatarLoadFailed ? (
              <img
                src={user.avatarUrl}
                alt={user.fullName}
                onError={() => setAvatarLoadFailed(true)}
                className="w-full h-full object-cover"
              />
            ) : (
              initials
            )}
          </button>
          <button
            type="button"
            disabled={isUploadingAvatar}
            onClick={() => setShowAvatarSheet(true)}
            aria-label={hasAvatar ? 'Update profile picture' : 'Add profile picture'}
            className="absolute bottom-1 right-1 w-9 h-9 rounded-full bg-[#10B981] text-white flex items-center justify-center border-2 border-white dark:border-navy-bg shadow-md hover:brightness-110 disabled:opacity-70 transition"
          >
            {isUploadingAvatar ? (
              <RefreshCw className="w-4 h-4 animate-spin" />
            ) : (
              <Camera className="w-4 h-4" />
            )}
          </button>
        </div>

        {avatarError && (
          <div className="text-xs font-medium text-red-500 max-w-xs">{avatarError}</div>
        )}

        <div className="font-bold text-2xl pt-1">{user.fullName}</div>
        <div className="text-sm text-slate-500 dark:text-slate-400">{user.email}</div>

        {user.phone && (
          <div className="flex flex-wrap items-center justify-center gap-2.5 pt-1.5">
            {detectedNet && <NetworkCircleLogo code={detectedNet} size={24} />}
            <span className="font-bold text-base font-mono">{user.phone}</span>
            {detectedNet && (
              <span
                style={{
                  backgroundColor: networkAccentHex(detectedNet),
                  color: detectedNet.toLowerCase() === 'mtn' ? '#1A1A1A' : '#FFFFFF',
                }}
                className="inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1 text-xs font-bold shadow-sm"
              >
                <NetworkCircleLogo code={detectedNet} size={18} />
                {detectedNet}
              </span>
            )}
          </div>
        )}
      </div>

      {showAvatarSheet && (
        <div
          className="fixed inset-0 z-50 flex items-end justify-center bg-black/55 backdrop-blur-[1px]"
          role="dialog"
          aria-modal="true"
          aria-labelledby="update-avatar-sheet-title"
          onClick={() => setShowAvatarSheet(false)}
        >
          <div
            className="w-full max-w-lg rounded-t-[28px] bg-white dark:bg-[#112238] px-6 pt-3 pb-6 shadow-2xl border-t border-slate-200 dark:border-white/5"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="mx-auto mb-5 h-1 w-10 rounded-full bg-slate-300 dark:bg-slate-400/60" />
            <h3
              id="update-avatar-sheet-title"
              className="text-2xl font-bold text-slate-900 dark:text-white"
            >
              Update Profile Picture
            </h3>
            <p className="mt-2.5 text-sm text-slate-600 dark:text-slate-300">
              Choose a picture from your phone gallery or snap a new photo with your camera.
            </p>

            <div className="mt-6 space-y-3.5">
              <button
                type="button"
                disabled={isUploadingAvatar}
                onClick={() => {
                  setShowAvatarSheet(false);
                  fileInputRef.current?.click();
                }}
                className="w-full flex items-center gap-4 rounded-2xl bg-slate-100 hover:bg-slate-200/80 dark:bg-[#182C46] dark:hover:bg-[#1E3656] px-4 py-4 text-left transition disabled:opacity-60"
              >
                <span className="w-12 h-12 rounded-full bg-[#10B981]/15 flex items-center justify-center shrink-0">
                  <Images className="w-6 h-6 text-[#10B981]" />
                </span>
                <span className="min-w-0">
                  <span className="block text-base font-bold text-slate-900 dark:text-white">
                    Choose from Gallery
                  </span>
                  <span className="block text-sm text-slate-500 dark:text-slate-300">
                    Select an existing photo from your device
                  </span>
                </span>
              </button>

              <button
                type="button"
                disabled={isUploadingAvatar}
                onClick={() => {
                  setShowAvatarSheet(false);
                  cameraInputRef.current?.click();
                }}
                className="w-full flex items-center gap-4 rounded-2xl bg-slate-100 hover:bg-slate-200/80 dark:bg-[#182C46] dark:hover:bg-[#1E3656] px-4 py-4 text-left transition disabled:opacity-60"
              >
                <span className="w-12 h-12 rounded-full bg-[#10B981]/15 flex items-center justify-center shrink-0">
                  <Camera className="w-6 h-6 text-[#10B981]" />
                </span>
                <span className="min-w-0">
                  <span className="block text-base font-bold text-slate-900 dark:text-white">
                    Snap a Picture
                  </span>
                  <span className="block text-sm text-slate-500 dark:text-slate-300">
                    Take a new photo using your camera
                  </span>
                </span>
              </button>

              {hasAvatar && (
                <button
                  type="button"
                  disabled={isUploadingAvatar}
                  onClick={() => {
                    setShowAvatarSheet(false);
                    onRemoveAvatar();
                  }}
                  className="w-full flex items-center gap-4 rounded-2xl bg-red-50 hover:bg-red-100/80 dark:bg-[#47252B] dark:hover:bg-[#532B32] px-4 py-4 text-left transition disabled:opacity-60"
                >
                  <span className="w-12 h-12 rounded-full bg-red-100 dark:bg-[#5D343B] flex items-center justify-center shrink-0">
                    <Trash2 className="w-6 h-6 text-red-600 dark:text-[#F5A3A3]" />
                  </span>
                  <span className="min-w-0">
                    <span className="block text-base font-bold text-red-600 dark:text-[#F5A3A3]">
                      Remove Photo
                    </span>
                    <span className="block text-sm text-slate-600 dark:text-slate-300">
                      Revert to default initials avatar ({initials})
                    </span>
                  </span>
                </button>
              )}
            </div>

            <div className="mt-4 flex justify-end">
              <button
                type="button"
                onClick={() => setShowAvatarSheet(false)}
                className="min-h-[48px] px-4 text-base font-semibold text-[#10B981] hover:brightness-110 transition"
              >
                Cancel
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Dedicated Virtual Account Card */}
      {hasPermAccount && (
        <button
          type="button"
          onClick={() => {
            navigator.clipboard?.writeText(user.permAccountNumber || '');
            onToast('Account number copied');
          }}
          className="w-full text-left rounded-2xl bg-slate-100 dark:bg-navy-card border border-slate-200 dark:border-navy-outline p-4 space-y-1.5 hover:border-brand/40 transition"
        >
          <div className="flex items-center justify-between text-xs font-medium text-slate-500 dark:text-slate-400">
            <span>Dedicated Virtual Account</span>
            <Copy className="w-3.5 h-3.5" />
          </div>
          <div className="text-base sm:text-lg font-bold">
            {user.permAccountNumber} ({permBankLabel})
          </div>
          {user.permAccountName && (
            <div className="text-sm font-medium text-[#10B981]">
              Acct Name: {user.permAccountName}
            </div>
          )}
          <div className="text-xs font-medium text-slate-500 dark:text-slate-400">
            Status: {permStatusLabel}
          </div>
        </button>
      )}

      {/* Permanent Funding Account (NIN) */}
      <div className="space-y-2.5">
        <h3 className="text-base sm:text-lg font-bold">Permanent Funding Account (NIN)</h3>
        <p className="text-sm text-slate-500 dark:text-slate-400">
          Verify your 11-digit National Identity Number (NIN) to create or manage your permanent dedicated funding account.
        </p>
        <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-4">
          {hasPermAccount ? (
            <div className="flex items-center gap-3.5">
              <div className="w-11 h-11 rounded-full bg-[#10B981]/15 flex items-center justify-center shrink-0">
                <CheckCircle2 className="w-6 h-6 text-[#10B981]" />
              </div>
              <div className="min-w-0">
                <div className="font-bold text-base">Permanent Dedicated Account</div>
                <div className="text-sm font-medium text-[#10B981]">
                  Dedicated Virtual Account &bull; {permStatusLabel}
                </div>
              </div>
            </div>
          ) : user.permanentAccountLoaded === false ? (
            <div className="text-sm text-slate-500 dark:text-slate-400">Checking account status...</div>
          ) : (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (inlineNin.length === 11 && onCreatePermanent) {
                  onCreatePermanent(inlineNin);
                }
              }}
              className="space-y-3"
            >
              <input
                value={inlineNin}
                onChange={(e) => setInlineNin(e.target.value.replace(/\D/g, '').slice(0, 11))}
                placeholder="Enter 11-digit NIN"
                inputMode="numeric"
                className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2.5 text-sm font-mono"
              />
              <button
                type="submit"
                disabled={isCreatingPermanent || inlineNin.length !== 11}
                className="w-full rounded-xl bg-[#10B981] hover:brightness-110 disabled:opacity-50 text-white py-2.5 text-sm font-semibold transition"
              >
                {isCreatingPermanent ? 'Creating Account...' : 'Create Permanent Account'}
              </button>
              {permanentError && (
                <div className="text-xs text-red-500">{permanentError}</div>
              )}
            </form>
          )}
        </div>
      </div>

      <div className="flex justify-end">
        <button
          onClick={onLockNow}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold"
        >
          <Lock className="w-3.5 h-3.5" /> Lock App Now
        </button>
      </div>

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
