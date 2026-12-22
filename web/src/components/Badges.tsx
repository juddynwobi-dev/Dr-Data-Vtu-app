import React from 'react';
import { badgeFor } from '../lib/catalog';

export const DrDataLogo: React.FC<{ size?: number }> = ({ size = 40 }) => (
  <img
    src="/dr-data-icon.png"
    alt="Dr Data Logo"
    style={{ width: size, height: size }}
    className="rounded-xl object-cover shrink-0 shadow-sm"
  />
);

export const ProviderBadge: React.FC<{ code: string; size?: 'sm' | 'md' | 'lg'; active?: boolean }> = ({
  code,
  size = 'md',
  active = false,
}) => {
  const meta = badgeFor(code);
  const dim = size === 'sm' ? 'w-8 h-8 text-[10px]' : size === 'lg' ? 'w-12 h-12 text-xs' : 'w-10 h-10 text-[11px]';
  const ring = active ? 'ring-2 ring-brand ring-offset-2 dark:ring-offset-navy-surface' : '';

  const isTelecomLogo = ['mtn', 'airtel', 'glo', '9mobile'].includes(meta.code.toLowerCase());

  if (meta.logoUrl && isTelecomLogo) {
    return (
      <div className={`${dim} rounded-xl shrink-0 overflow-hidden select-none ${ring}`}>
        <img
          src={meta.logoUrl}
          alt={`${meta.name} logo`}
          className="w-full h-full object-cover block"
        />
      </div>
    );
  }

  if (meta.logoUrl) {
    return (
      <div
        className={`${dim} rounded-xl bg-white border border-slate-200 p-0.5 flex items-center justify-center shrink-0 overflow-hidden select-none shadow-sm ${ring}`}
      >
        <img
          src={meta.logoUrl}
          alt={`${meta.name} logo`}
          className="w-full h-full object-contain rounded-[8px]"
        />
      </div>
    );
  }

  return (
    <div
      style={{ backgroundColor: meta.bg, color: meta.fg }}
      className={`${dim} rounded-xl font-bold flex items-center justify-center shrink-0 select-none ${ring}`}
    >
      {meta.shortLabel}
    </div>
  );
};

export const NetworkPill: React.FC<{ network: string | null }> = ({ network }) => {
  if (!network) return null;
  const meta = badgeFor(network);
  return (
    <span className="inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-semibold border border-slate-200 dark:border-navy-outline bg-white dark:bg-navy-card">
      {meta.logoUrl ? (
        <img
          src={meta.logoUrl}
          alt={`${meta.name} logo`}
          className="w-4 h-4 rounded-[4px] object-cover shrink-0 block"
        />
      ) : (
        <span className="w-2 h-2 rounded-full" style={{ backgroundColor: meta.bg }} />
      )}
      {network}
    </span>
  );
};

export const NetworkCircleLogo: React.FC<{ code: string; size?: number }> = ({ code, size = 44 }) => {
  const meta = badgeFor(code);
  if (meta.logoUrl) {
    return (
      <img
        src={meta.logoUrl}
        alt={`${meta.name} logo`}
        style={{ width: size, height: size }}
        className="rounded-full object-cover shrink-0 block"
      />
    );
  }
  return (
    <div
      style={{ width: size, height: size, backgroundColor: meta.bg, color: meta.fg }}
      className="rounded-full font-bold text-xs flex items-center justify-center shrink-0 select-none"
    >
      {meta.shortLabel.slice(0, 3)}
    </div>
  );
};
