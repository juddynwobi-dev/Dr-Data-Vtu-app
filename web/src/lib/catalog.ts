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
  network: string;
  category: string;
  sizeLabel: string;
  validity: string;
  price: number;
  apiCode: string;
}

export interface CablePlan {
  id: string;
  provider: string;
  name: string;
  price: number;
}

export interface ExamProduct {
  code: string;
  name: string;
  description: string;
  price: number;
}

export interface TransactionRecord {
  id: string;
  reference: string;
  serviceType: 'AIRTIME' | 'DATA' | 'ELECTRICITY' | 'CABLE_TV' | 'EDUCATION' | 'WALLET_FUNDING';
  provider: string;
  recipient: string;
  amount: number;
  discountOrCashback: number;
  status: 'SUCCESS' | 'PENDING' | 'FAILED';
  tokenOrDetails?: string;
  customerName?: string;
  title: string;
  createdAt: string;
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
  { name: 'Moniepoint Business', short: 'MB', bg: '#0284C7', url: 'https://business.moniepoint.com/', logoUrl: '/assets/icons/ic_bank_moniepoint.png' },
  { name: 'GTWorld', short: 'GT', bg: '#D9480F', url: 'https://www.gtbank.com/', logoUrl: '/assets/icons/ic_bank_gtworld.png' },
  { name: 'Zenith', short: 'ZB', bg: '#C92A2A', url: 'https://www.zenithbank.com/', logoUrl: '/assets/icons/ic_bank_zenith.png' },
  { name: 'Access', short: 'AC', bg: '#F59E0B', url: 'https://www.accessbankplc.com/', logoUrl: '/assets/icons/ic_bank_access.png' },
  { name: 'FirstMobile', short: 'FB', bg: '#003366', url: 'https://www.firstbanknigeria.com/', logoUrl: '/assets/icons/ic_bank_firstbank.png' },
  { name: 'UBA', short: 'UB', bg: '#B91C1C', url: 'https://www.ubagroup.com/', logoUrl: '/assets/icons/ic_bank_uba.png' },
  { name: 'Stanbic IBTC', short: 'SB', bg: '#0033A1', url: 'https://www.stanbicibtc.com/', logoUrl: '/assets/icons/ic_bank_stanbic.png' },
];

export const DEFAULT_DATA_PLANS: DataPlan[] = [
  { id: 'mtn_sme_500', network: 'MTN', category: 'SME', sizeLabel: '500MB', validity: '30 days', price: 155, apiCode: 'mtn_sme_500mb' },
  { id: 'mtn_sme_1', network: 'MTN', category: 'SME', sizeLabel: '1GB', validity: '30 days', price: 285, apiCode: 'mtn_sme_1gb' },
  { id: 'mtn_sme_2', network: 'MTN', category: 'SME', sizeLabel: '2GB', validity: '30 days', price: 560, apiCode: 'mtn_sme_2gb' },
  { id: 'mtn_sme_5', network: 'MTN', category: 'SME', sizeLabel: '5GB', validity: '30 days', price: 1380, apiCode: 'mtn_sme_5gb' },
  { id: 'mtn_cg_1', network: 'MTN', category: 'Corporate', sizeLabel: '1GB', validity: '30 days', price: 310, apiCode: 'mtn_cg_1gb' },
  { id: 'mtn_cg_10', network: 'MTN', category: 'Corporate', sizeLabel: '10GB', validity: '30 days', price: 2950, apiCode: 'mtn_cg_10gb' },
  { id: 'air_cg_500', network: 'Airtel', category: 'Corporate', sizeLabel: '500MB', validity: '30 days', price: 160, apiCode: 'airtel_cg_500mb' },
  { id: 'air_cg_1', network: 'Airtel', category: 'Corporate', sizeLabel: '1GB', validity: '30 days', price: 295, apiCode: 'airtel_cg_1gb' },
  { id: 'air_cg_5', network: 'Airtel', category: 'Corporate', sizeLabel: '5GB', validity: '30 days', price: 1450, apiCode: 'airtel_cg_5gb' },
  { id: 'glo_cg_1', network: 'GLO', category: 'Corporate', sizeLabel: '1GB', validity: '30 days', price: 270, apiCode: 'glo_cg_1gb' },
  { id: 'glo_cg_2', network: 'GLO', category: 'Corporate', sizeLabel: '2GB', validity: '30 days', price: 540, apiCode: 'glo_cg_2gb' },
  { id: 'glo_cg_5', network: 'GLO', category: 'Corporate', sizeLabel: '5GB', validity: '30 days', price: 1320, apiCode: 'glo_cg_5gb' },
  { id: '9m_cg_1', network: '9mobile', category: 'Corporate', sizeLabel: '1GB', validity: '30 days', price: 260, apiCode: '9mobile_cg_1gb' },
  { id: '9m_cg_2', network: '9mobile', category: 'Corporate', sizeLabel: '2GB', validity: '30 days', price: 510, apiCode: '9mobile_cg_2gb' },
  { id: '9m_cg_5', network: '9mobile', category: 'Corporate', sizeLabel: '5GB', validity: '30 days', price: 1260, apiCode: '9mobile_cg_5gb' },
];

export const DEFAULT_CABLE_PLANS: CablePlan[] = [
  { id: 'dstv_padi', provider: 'DStv', name: 'DStv Padi', price: 3600 },
  { id: 'dstv_yanga', provider: 'DStv', name: 'DStv Yanga', price: 5100 },
  { id: 'dstv_confam', provider: 'DStv', name: 'DStv Confam', price: 9300 },
  { id: 'dstv_compact', provider: 'DStv', name: 'DStv Compact', price: 15700 },
  { id: 'gotv_smallie', provider: 'GOtv', name: 'GOtv Smallie', price: 1575 },
  { id: 'gotv_jinja', provider: 'GOtv', name: 'GOtv Jinja', price: 3300 },
  { id: 'gotv_jolli', provider: 'GOtv', name: 'GOtv Jolli', price: 4850 },
  { id: 'gotv_max', provider: 'GOtv', name: 'GOtv Max', price: 7200 },
  { id: 'show_mobile', provider: 'Showmax', name: 'Showmax Mobile', price: 1600 },
  { id: 'show_ent', provider: 'Showmax', name: 'Showmax Entertainment', price: 3500 },
  { id: 'star_nova', provider: 'StarTimes', name: 'Nova Bouquet', price: 1900 },
  { id: 'star_basic', provider: 'StarTimes', name: 'Basic Bouquet', price: 3300 },
];

export const DEFAULT_EXAM_PRODUCTS: ExamProduct[] = [
  { code: 'WAEC', name: 'WAEC Result Checker', description: 'Instant scratch card PIN & Serial', price: 3450 },
  { code: 'NECO', name: 'NECO Result Token', description: 'Instant 12-digit verification token', price: 1250 },
  { code: 'JAMB', name: 'JAMB e-PIN (UTME)', description: 'Profile code e-PIN without mock', price: 7700 },
  { code: 'NABTEB', name: 'NABTEB Result PIN', description: 'Result checker PIN & Serial', price: 1100 },
];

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
