const MTN_5 = ['07025', '07026'];
const MTN_4 = [
  '0703', '0704', '0706', '0707',
  '0803', '0806', '0810', '0813', '0814', '0816',
  '0903', '0906', '0913', '0916',
];
const AIRTEL_4 = [
  '0701', '0708', '0802', '0808', '0812',
  '0901', '0902', '0904', '0907', '0911', '0912',
];
const GLO_4 = ['0705', '0805', '0807', '0811', '0815', '0905', '0915'];
const NINE_MOBILE_4 = ['0809', '0817', '0818', '0908', '0909'];

export function normalizeNigerianPhone(raw: string): string {
  const stripped = raw.trim().replace(/[\s\-()]/g, '');
  if (!stripped) return '';

  let digits = stripped;
  if (stripped.startsWith('+2340')) digits = '0' + stripped.slice(5);
  else if (stripped.startsWith('+234')) digits = '0' + stripped.slice(4);
  else if (stripped.startsWith('002340')) digits = '0' + stripped.slice(6);
  else if (stripped.startsWith('00234')) digits = '0' + stripped.slice(5);
  else if (stripped.startsWith('2340')) digits = '0' + stripped.slice(4);
  else if (stripped.startsWith('234')) digits = '0' + stripped.slice(3);

  digits = digits.replace(/\D/g, '');
  if (digits.length === 10 && ['7', '8', '9'].includes(digits[0])) {
    digits = '0' + digits;
  }
  return digits.length > 11 ? digits.slice(0, 11) : digits;
}

export function detectNetworkFromPhone(raw: string): 'MTN' | 'Airtel' | 'GLO' | '9mobile' | null {
  const normalized = normalizeNigerianPhone(raw);
  if (normalized.length < 4) return null;

  // Always check 5-digit prefixes before 4-digit prefixes
  if (normalized.length >= 5) {
    const p5 = normalized.slice(0, 5);
    if (MTN_5.includes(p5)) return 'MTN';
  }

  const p4 = normalized.slice(0, 4);
  if (MTN_4.includes(p4)) return 'MTN';
  if (AIRTEL_4.includes(p4)) return 'Airtel';
  if (GLO_4.includes(p4)) return 'GLO';
  if (NINE_MOBILE_4.includes(p4)) return '9mobile';
  return null;
}

export function isValidNigerianPhone(raw: string): boolean {
  const n = normalizeNigerianPhone(raw);
  return n.length === 11 && n.startsWith('0') && ['7', '8', '9'].includes(n[1]);
}

export function formatNaira(amount: number): string {
  return `₦${amount.toLocaleString('en-NG', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
}

export const SUPPORT_INFO = {
  email: 'juddynwobi@gmail.com',
  emailSubject: 'Dr Data App Support Request',
  phoneDisplay: '07025070367',
  phoneIntl: '+2347025070367',
  whatsappUrl:
    'https://wa.me/2347025070367?text=Hello%20Dr%20Data%20Support%2C%20I%20need%20assistance.',
  telegramUrl: 'https://t.me/+2347025070367',
  footer: 'Dr Data • Version 20.0.0',
};
