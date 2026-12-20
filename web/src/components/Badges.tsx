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
  return (
    <div
      style={{ backgroundColor: meta.bg, color: meta.fg }}
      className={`${dim} rounded-xl font-bold flex items-center justify-center shrink-0 select-none ${
        active ? 'ring-2 ring-brand ring-offset-2 dark:ring-offset-navy-surface' : ''
      }`}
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
      <span className="w-2 h-2 rounded-full" style={{ backgroundColor: meta.bg }} />
      {network}
    </span>
  );
};
