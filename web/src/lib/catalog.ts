export interface ProviderBadgeMeta {
  code: string;
  name: string;
  shortLabel: string;
  bg: string;
  fg: string;
  logoUrl?: string;
}

export interface DataPlan {
  id: string;
  serviceId: string;
  plan: string;
  network: string;
  category: string;
  sizeLabel: string;
  validity: string;
  price: number;
  cashbackPercent: number;
}

export interface CablePlan {
  id: string;
  serviceId: string;
  plan: string;
  provider: string;
  name: string;
  price: number;
  cashbackPercent: number;
}

export interface ExamProduct {
  id: string;
  serviceId: string;
  plan: string;
  code: string;
  name: string;
  description: string;
  price: number;
  cashbackPercent: number;
}

export interface VariableServiceRate {
  id: string;
  serviceType: 'airtime' | 'electricity';
  serviceId: string;
  provider: string;
  cashbackPercent: number | null;
  minAmount: number | null;
}

export interface LiveVtuCatalog {
  dataPlans: DataPlan[];
  cablePlans: CablePlan[];
  examProducts: ExamProduct[];
  airtimeRates: VariableServiceRate[];
  electricityRates: VariableServiceRate[];
}

export const EMPTY_VTU_CATALOG: LiveVtuCatalog = {
  dataPlans: [],
  cablePlans: [],
  examProducts: [],
  airtimeRates: [],
  electricityRates: [],
};

export interface TransactionExtraField {
  label: string;
  value: string;
}

export interface TransactionRecord {
  id: string;
  orderId?: string;
  reference: string;
  listKey: string;
  serviceType: string;
  provider: string;
  recipient: string;
  amount: number;
  discountOrCashback: number;
  status: string;
  tokenOrDetails?: string;
  customerName?: string;
  title: string;
  createdAt: string;
  extraFields?: TransactionExtraField[];
}

export interface ForumReply {
  id: string;
  author: string;
  body: string;
  createdAt: string;
}

export interface ForumTopic {
  id: string;
  title: string;
  category: string;
  author: string;
  body: string;
  likes: number;
  likedByMe?: boolean;
  isPinned?: boolean;
  createdAt: string;
  replies: ForumReply[];
}

export const TELECOMS: ProviderBadgeMeta[] = [
  { code: 'MTN', name: 'MTN Nigeria', shortLabel: 'MTN', bg: '#FFCC00', fg: '#1A1A1A', logoUrl: '/assets/icons/ic_provider_mtn.png' },
  { code: 'Airtel', name: 'Airtel Nigeria', shortLabel: 'airtel', bg: '#E60000', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_airtel.png' },
  { code: 'GLO', name: 'Globacom', shortLabel: 'GLO', bg: '#28A745', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_glo.png' },
  { code: '9mobile', name: '9mobile', shortLabel: '9mob', bg: '#006A4E', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_9mobile.png' },
];

export const DISCOS: ProviderBadgeMeta[] = [
  { code: 'AEDC', name: 'Abuja Electric', shortLabel: 'AEDC', bg: '#005B96', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_aedc.png' },
  { code: 'BEDC', name: 'Benin Electric', shortLabel: 'BEDC', bg: '#1D4ED8', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_bedc.png' },
  { code: 'EEDC', name: 'Enugu Electric', shortLabel: 'EEDC', bg: '#0D9488', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_eedc.png' },
  { code: 'EKEDC', name: 'Eko Electric', shortLabel: 'EKEDC', bg: '#E11D48', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_ekedc.png' },
  { code: 'IBEDC', name: 'Ibadan Electric', shortLabel: 'IBEDC', bg: '#7C3AED', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_ibedc.png' },
  { code: 'IKEDC', name: 'Ikeja Electric', shortLabel: 'IKEDC', bg: '#EA580C', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_ikedc.png' },
  { code: 'JED', name: 'Jos Electric', shortLabel: 'JED', bg: '#047857', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_jed.png' },
  { code: 'KAEDCO', name: 'Kaduna Electric', shortLabel: 'KAED', bg: '#B45309', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_kaedco.png' },
  { code: 'KEDCO', name: 'Kano Electric', shortLabel: 'KEDCO', bg: '#4338CA', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_kedco.png' },
  { code: 'PHED', name: 'Port Harcourt Electric', shortLabel: 'PHED', bg: '#0F766E', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_phed.png' },
];

export const CABLE_PROVIDERS: ProviderBadgeMeta[] = [
  { code: 'DStv', name: 'DStv', shortLabel: 'DStv', bg: '#0066B3', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_dstv.png' },
  { code: 'GOtv', name: 'GOtv', shortLabel: 'GOtv', bg: '#00A859', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_gotv.png' },
  { code: 'Showmax', name: 'Showmax', shortLabel: 'SHOW', bg: '#E50914', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_showmax.png' },
  { code: 'StarTimes', name: 'StarTimes', shortLabel: 'STAR', bg: '#FF6600', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_startimes.png' },
];

export const EXAM_PROVIDERS: ProviderBadgeMeta[] = [
  { code: 'WAEC', name: 'WAEC Result Checker', shortLabel: 'WAEC', bg: '#1E3A8A', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_waec.png' },
  { code: 'NECO', name: 'NECO Token', shortLabel: 'NECO', bg: '#065F46', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_neco.png' },
  { code: 'JAMB', name: 'JAMB e-PIN', shortLabel: 'JAMB', bg: '#991B1B', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_jamb.png' },
  { code: 'NABTEB', name: 'NABTEB PIN', shortLabel: 'NAB', bg: '#5B21B6', fg: '#FFFFFF', logoUrl: '/assets/icons/ic_provider_nabteb.png' },
];

export const BANKING_APPS = [
  { name: 'OPay', short: 'OP', bg: '#00B875', url: 'https://www.opayweb.com/', logoUrl: '/assets/icons/ic_bank_opay.png' },
  { name: 'PalmPay', short: 'PP', bg: '#6B21A8', url: 'https://www.palmpay.com/', logoUrl: '/assets/icons/ic_bank_palmpay.png' },
  { name: 'Kuda', short: 'KD', bg: '#40196D', url: 'https://kuda.com/', logoUrl: '/assets/icons/ic_bank_kuda.png' },
  { name: 'Moniepoint', short: 'MP', bg: '#0369A1', url: 'https://moniepoint.com/', logoUrl: '/assets/icons/ic_bank_moniepoint.png' },
  { name: 'GTWorld', short: 'GT', bg: '#D9480F', url: 'https://www.gtbank.com/', logoUrl: '/assets/icons/ic_bank_gtworld.png' },
  { name: 'Zenith', short: 'ZB', bg: '#C92A2A', url: 'https://www.zenithbank.com/', logoUrl: '/assets/icons/ic_bank_zenith.png' },
  { name: 'Access', short: 'AC', bg: '#F59E0B', url: 'https://www.accessbankplc.com/', logoUrl: '/assets/icons/ic_bank_access.png' },
  { name: 'FirstMobile', short: 'FB', bg: '#003366', url: 'https://www.firstbanknigeria.com/', logoUrl: '/assets/icons/ic_bank_firstbank.png' },
  { name: 'UBA', short: 'UB', bg: '#B91C1C', url: 'https://www.ubagroup.com/', logoUrl: '/assets/icons/ic_bank_uba.png' },
  { name: 'Stanbic IBTC', short: 'SB', bg: '#0033A1', url: 'https://www.stanbicibtc.com/', logoUrl: '/assets/icons/ic_bank_stanbic.png' },
];

export function normalizeNetworkCode(raw: string): string {
  const v = raw.trim().toLowerCase();
  if (v.includes('mtn')) return 'MTN';
  if (v.includes('airtel')) return 'Airtel';
  if (v.includes('glo')) return 'GLO';
  if (v.includes('9mobile') || v.includes('etisalat') || v.includes('9mob')) return '9mobile';
  return raw.trim();
}

/** Exact public.vtu_prices service_id for airtime rows (9mobile uses '9mobile', never 'etisalat'). */
export function airtimeServiceId(network: string): string {
  const v = network.trim().toLowerCase();
  if (v === 'mtn' || v === 'airtel' || v === 'glo' || v === '9mobile') return v;
  return v;
}

/** Round cashback DOWN to the nearest kobo (2 decimal places), matching server behavior. */
export function calculateCashbackFloor(amount: number, cashbackPercent: number): number {
  if (!Number.isFinite(amount) || !Number.isFinite(cashbackPercent) || amount <= 0 || cashbackPercent <= 0) {
    return 0;
  }
  return Math.floor(amount * cashbackPercent + 1e-9) / 100;
}

export function normalizeCableProvider(raw: string): string {
  const v = raw.trim().toLowerCase();
  if (v.includes('dstv')) return 'DStv';
  if (v.includes('gotv')) return 'GOtv';
  if (v.includes('showmax')) return 'Showmax';
  if (v.includes('startimes') || v.includes('star')) return 'StarTimes';
  return raw.trim();
}

export function normalizeExamCode(raw: string): string {
  const v = raw.trim().toLowerCase();
  if (v.includes('waec')) return 'WAEC';
  if (v.includes('neco')) return 'NECO';
  if (v.includes('nabteb')) return 'NABTEB';
  if (v.includes('jamb')) return 'JAMB';
  return raw.trim().toUpperCase();
}

export function normalizeDiscoCode(raw: string): string {
  const v = raw.trim().toLowerCase();
  if (v.includes('aedc') || v.includes('abuja')) return 'AEDC';
  if (v.includes('bedc') || v.includes('benin')) return 'BEDC';
  if (v.includes('eedc') || v.includes('enugu')) return 'EEDC';
  if (v.includes('ekedc') || v.includes('eko')) return 'EKEDC';
  if (v.includes('ibedc') || v.includes('ibadan')) return 'IBEDC';
  if (v.includes('ikedc') || v.includes('ikeja')) return 'IKEDC';
  if (v.includes('kaedco') || v.includes('kaduna')) return 'KAEDCO';
  if (v.includes('kedco') || v.includes('kano')) return 'KEDCO';
  if (v.includes('phed') || v.includes('port')) return 'PHED';
  if (v.includes('jed') || v.includes('jos')) return 'JED';
  return raw.trim().toUpperCase();
}

function inferDataCategory(serviceId: string, rawCategory: string): string {
  const cat = rawCategory.trim();
  const combined = `${cat} ${serviceId}`.toLowerCase();
  if (combined.includes('sme')) return 'SME Data';
  if (combined.includes('corporate') || /\bcg\b|[_-]cg|\bc\.g\b/.test(combined)) return 'Corporate';
  if (combined.includes('gift') || combined.includes('direct')) return 'Gifting';
  if (cat.toLowerCase().includes('daily/weekly') || cat.toLowerCase().includes('daily & weekly')) return 'Daily/Weekly';
  if (cat.toLowerCase() === 'daily') return 'Daily';
  if (cat.toLowerCase() === 'weekly') return 'Weekly';
  if (cat.toLowerCase().includes('month')) return 'Monthly';
  if (cat) return cat;
  return 'Gifting';
}

function isMonthlyValidity(validity: string): boolean {
  const v = validity.trim().toLowerCase();
  if (!v) return false;
  if (v.includes('month') || v.includes('year') || v.includes('365')) return true;
  const match = v.match(/(\d+)\s*day/);
  const days = match ? Number(match[1]) : NaN;
  return Number.isFinite(days) && days >= 28;
}

function isDailyOrWeeklyValidity(validity: string): boolean {
  const v = validity.trim().toLowerCase();
  if (!v) return false;
  if (v.includes('month') || v.includes('year') || v.includes('365')) return false;
  if (v.includes('week') || v.includes('24 hr') || v.includes('48 hr') || v.includes('hr')) return true;
  const match = v.match(/(\d+)\s*day/);
  const days = match ? Number(match[1]) : NaN;
  return Number.isFinite(days) && days >= 1 && days <= 21;
}

export function dataPackageTabsFor(network: string, plans: DataPlan[]): string[] {
  const is9mobile = network.toLowerCase() === '9mobile';
  const tabs = is9mobile
    ? ['SME Data', 'Corporate', 'Gifting', 'Monthly', 'Daily']
    : ['SME Data', 'Corporate', 'Gifting', 'Monthly', 'Daily/Weekly'];
  for (const cat of Array.from(new Set(plans.map((p) => p.category.trim()).filter(Boolean)))) {
    const low = cat.toLowerCase();
    const covered =
      tabs.some((t) => t.toLowerCase() === low) ||
      low === 'sme' ||
      low === 'cg' ||
      low === 'corporate gifting' ||
      low === 'direct' ||
      (!is9mobile && (low === 'daily' || low === 'weekly'));
    if (!covered) tabs.push(cat);
  }
  return tabs;
}

export function filterDataPlansByTab(network: string, tab: string, plans: DataPlan[]): DataPlan[] {
  const t = tab.trim().toLowerCase();
  const is9mobile = network.toLowerCase() === '9mobile';
  if (t === 'corporate') {
    const corporatePlans = plans.filter((plan) => {
      const cat = plan.category.trim().toLowerCase();
      return cat === 'corporate' || cat === 'cg' || cat.includes('corporate');
    });
    if (corporatePlans.length > 0) return corporatePlans;
    // Fall back to the network's live SME Data plans (same plans, prices, service_id, and plan code).
    return plans.filter((plan) => {
      const cat = plan.category.trim().toLowerCase();
      return cat === 'sme data' || cat === 'sme' || cat.includes('sme');
    });
  }
  return plans.filter((plan) => {
    const cat = plan.category.trim().toLowerCase();
    if (t === 'sme data' || t === 'sme') return cat === 'sme data' || cat === 'sme' || cat.includes('sme');
    if (t === 'gifting') return cat === 'gifting' || cat === 'direct' || cat.includes('gift');
    if (t === 'monthly') return cat === 'monthly' || isMonthlyValidity(plan.validity);
    if (t === 'daily/weekly') {
      return cat === 'daily/weekly' || cat === 'daily' || cat === 'weekly' || isDailyOrWeeklyValidity(plan.validity);
    }
    // 9mobile Daily stays strictly matched to explicit Daily rows so missing rows show "No data plans available".
    if (t === 'daily') return is9mobile ? cat === 'daily' : cat === 'daily' || isDailyOrWeeklyValidity(plan.validity);
    return cat === t;
  });
}

export function networkAccentHex(code: string): string {
  switch (code.trim().toLowerCase()) {
    case 'mtn':
      return '#FFCC00';
    case 'airtel':
      return '#E60000';
    case 'glo':
      return '#28A745';
    case '9mobile':
      return '#006A4E';
    default:
      return '#2563EB';
  }
}

function readStr(obj: Record<string, unknown>, ...keys: string[]): string {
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

function readNumOrNull(obj: Record<string, unknown>, ...keys: string[]): number | null {
  for (const k of keys) {
    const v = obj[k];
    if (typeof v === 'number' && Number.isFinite(v)) return v;
    if (typeof v === 'string' && v.trim() && v.trim().toLowerCase() !== 'null') {
      const parsed = Number(v.trim());
      if (Number.isFinite(parsed)) return parsed;
    }
  }
  return null;
}

export function parseVtuPricesRows(raw: unknown): LiveVtuCatalog {
  if (!Array.isArray(raw)) {
    throw new Error('Invalid pricing response from server.');
  }
  const catalog: LiveVtuCatalog = {
    dataPlans: [],
    cablePlans: [],
    examProducts: [],
    airtimeRates: [],
    electricityRates: [],
  };

  for (const entry of raw) {
    if (!entry || typeof entry !== 'object' || Array.isArray(entry)) continue;
    const obj = entry as Record<string, unknown>;
    if (obj.active === false) continue;

    const serviceType = readStr(obj, 'service_type', 'serviceType').toLowerCase();
    const serviceId = readStr(obj, 'service_id', 'serviceId', 'provider');
    const plan = readStr(obj, 'plan', 'api_code', 'plan_code');
    const id = readStr(obj, 'id') || `${serviceId}:${plan}:${serviceType}`;
    const networkOrProvider = readStr(obj, 'network', 'provider');
    const label = readStr(obj, 'size_label', 'label', 'plan_name', 'name', 'title') || plan;
    const name = readStr(obj, 'name', 'label', 'plan_name', 'title') || label;
    const category = readStr(obj, 'category', 'plan_type', 'type');
    const validity = readStr(obj, 'validity', 'duration') || 'Live plan';
    const description = readStr(obj, 'description', 'details') || 'Instant exam PIN';
    const price = readNumOrNull(obj, 'price');
    const cashbackPercentRaw = readNumOrNull(obj, 'cashback_percent', 'cashbackPercent');
    const cashbackPercent = cashbackPercentRaw ?? 0;
    const minAmount = readNumOrNull(obj, 'min_amount', 'minAmount');

    if (serviceType === 'data') {
      if (price === null || !plan) continue;
      catalog.dataPlans.push({
        id,
        serviceId,
        plan,
        network: normalizeNetworkCode(networkOrProvider || serviceId),
        category: inferDataCategory(serviceId, category),
        sizeLabel: label,
        validity,
        price,
        cashbackPercent,
      });
    } else if (serviceType === 'cable' || serviceType === 'cable_tv') {
      if (price === null || !plan) continue;
      catalog.cablePlans.push({
        id,
        serviceId,
        plan,
        provider: normalizeCableProvider(networkOrProvider || serviceId),
        name,
        price,
        cashbackPercent,
      });
    } else if (serviceType === 'education') {
      if (price === null) continue;
      const code = normalizeExamCode(serviceId || networkOrProvider || plan);
      catalog.examProducts.push({
        id,
        serviceId,
        plan: plan || serviceId,
        code,
        name: name || code,
        description,
        price,
        cashbackPercent,
      });
    } else if (serviceType === 'airtime') {
      catalog.airtimeRates.push({
        id,
        serviceType: 'airtime',
        serviceId: serviceId.trim(),
        provider: (networkOrProvider || serviceId).trim(),
        cashbackPercent: cashbackPercentRaw,
        minAmount,
      });
    } else if (serviceType === 'electricity') {
      catalog.electricityRates.push({
        id,
        serviceType: 'electricity',
        serviceId: serviceId.trim(),
        provider: networkOrProvider || serviceId ? normalizeDiscoCode(networkOrProvider || serviceId) : '',
        cashbackPercent: cashbackPercentRaw,
        minAmount,
      });
    }
  }

  return catalog;
}

export function findAirtimeRate(rates: VariableServiceRate[], network: string): VariableServiceRate | null {
  const targetServiceId = airtimeServiceId(network);
  return rates.find((r) => r.serviceId.trim().toLowerCase() === targetServiceId) ?? null;
}

export function findElectricityRate(rates: VariableServiceRate[], disco: string): VariableServiceRate | null {
  const norm = normalizeDiscoCode(disco);
  return (
    rates.find(
      (r) =>
        r.provider.toLowerCase() === norm.toLowerCase() ||
        r.serviceId.toLowerCase() === disco.toLowerCase() ||
        normalizeDiscoCode(r.serviceId).toLowerCase() === norm.toLowerCase(),
    ) ??
    rates.find((r) => !r.provider || ['electricity', 'all'].includes(r.serviceId.toLowerCase())) ??
    rates[0] ??
    null
  );
}

export const DEFAULT_FORUM_TOPICS: ForumTopic[] = [
  {
    id: 'topic_1',
    title: 'Welcome to Dr Data Developer Hub & Webhook Best Practices',
    category: 'Announcements',
    author: 'Dr Data Core',
    body: 'Authenticate server-side calls to the Dr Data API with your Bearer API key and verify webhook signatures before crediting customer wallets.',
    likes: 24,
    isPinned: true,
    createdAt: 'Today',
    replies: [
      {
        id: 'r_1',
        author: 'Tunde A.',
        body: 'Idempotency on transaction reference made electricity retries super clean.',
        createdAt: '2h ago',
      },
    ],
  },
  {
    id: 'topic_2',
    title: 'Checking 5-digit prefixes (07025 / 07026) before 4-digit prefixes',
    category: 'Integrations',
    author: 'Chidinma O.',
    body: 'Always normalize +2340 and 00234 numbers to 11-digit local 0xxxxxxxxxx format before matching telecom prefixes.',
    likes: 15,
    createdAt: 'Yesterday',
    replies: [],
  },
];

export function badgeFor(code: string): ProviderBadgeMeta {
  const all = [...TELECOMS, ...DISCOS, ...CABLE_PROVIDERS, ...EXAM_PROVIDERS];
  return (
    all.find((p) => p.code.toLowerCase() === code.toLowerCase()) ?? {
      code,
      name: code,
      shortLabel: code.slice(0, 4).toUpperCase(),
      bg: '#2563EB',
      fg: '#FFFFFF',
    }
  );
}
