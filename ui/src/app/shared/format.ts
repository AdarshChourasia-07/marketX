import { Pipe, PipeTransform } from '@angular/core';

const inr = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', minimumFractionDigits: 2, maximumFractionDigits: 2 });
const inr0 = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 0 });
const num = new Intl.NumberFormat('en-IN');
const num2 = new Intl.NumberFormat('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

export function formatInr(v: number | null | undefined, whole = false): string {
  if (v === null || v === undefined || isNaN(Number(v))) return '-';
  return (whole ? inr0 : inr).format(Number(v));
}

/** Indian short form: 1.2 K, 4.5 L (lakh), 3.1 Cr (crore). */
export function compactInr(v: number | null | undefined): string {
  if (v === null || v === undefined) return '-';
  const n = Math.abs(Number(v));
  const sign = Number(v) < 0 ? '-' : '';
  if (n >= 1e7) return `${sign}₹${(n / 1e7).toFixed(2)} Cr`;
  if (n >= 1e5) return `${sign}₹${(n / 1e5).toFixed(2)} L`;
  if (n >= 1e3) return `${sign}₹${(n / 1e3).toFixed(1)} K`;
  return `${sign}₹${n.toFixed(2)}`;
}

export function compactNum(v: number | null | undefined): string {
  if (v === null || v === undefined) return '-';
  const n = Number(v);
  if (n >= 1e7) return `${(n / 1e7).toFixed(2)} Cr`;
  if (n >= 1e5) return `${(n / 1e5).toFixed(2)} L`;
  if (n >= 1e3) return `${(n / 1e3).toFixed(1)} K`;
  return num.format(n);
}

@Pipe({ name: 'inr' })
export class InrPipe implements PipeTransform {
  transform(v: number | null | undefined, whole = false) { return formatInr(v, whole); }
}

@Pipe({ name: 'cinr' })
export class CompactInrPipe implements PipeTransform {
  transform(v: number | null | undefined) { return compactInr(v); }
}

@Pipe({ name: 'cnum' })
export class CompactNumPipe implements PipeTransform {
  transform(v: number | null | undefined) { return compactNum(v); }
}

@Pipe({ name: 'qty' })
export class QtyPipe implements PipeTransform {
  transform(v: number | null | undefined) { return v === null || v === undefined ? '-' : num.format(v); }
}

/** +1.27% / -0.40% */
@Pipe({ name: 'pct' })
export class PctPipe implements PipeTransform {
  transform(v: number | null | undefined) {
    if (v === null || v === undefined) return '-';
    const n = Number(v);
    return `${n > 0 ? '+' : ''}${num2.format(n)}%`;
  }
}

/** +₹18.20 / -₹4.10 */
@Pipe({ name: 'signed' })
export class SignedInrPipe implements PipeTransform {
  transform(v: number | null | undefined) {
    if (v === null || v === undefined) return '-';
    const n = Number(v);
    return `${n > 0 ? '+' : n < 0 ? '-' : ''}${inr.format(Math.abs(n))}`;
  }
}

export function tone(v: number | null | undefined): string {
  if (!v) return '';
  return Number(v) > 0 ? 'gain' : 'loss';
}

@Pipe({ name: 'tone' })
export class TonePipe implements PipeTransform {
  transform(v: number | null | undefined) { return tone(v); }
}

export const FORMAT = [InrPipe, CompactInrPipe, CompactNumPipe, QtyPipe, PctPipe, SignedInrPipe, TonePipe] as const;
