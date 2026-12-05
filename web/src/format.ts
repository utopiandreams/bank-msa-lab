/** 숫자 표시: 1,234 / 12 / 0.6. 모름(null)은 — */
export function num(v: number | null | undefined): string {
  if (v == null) return '—'
  if (v >= 1000) return Math.round(v).toLocaleString()
  if (v >= 10) return Math.round(v).toString()
  return v === 0 ? '0' : v.toFixed(1)
}

export function ms(seconds: number | null | undefined): string {
  if (seconds == null) return '—'
  return seconds >= 1 ? seconds.toFixed(2) + 's' : Math.round(seconds * 1000) + 'ms'
}

export function pct(ratio: number | null | undefined): string {
  return ratio == null ? '—' : (ratio * 100).toFixed(1) + '%'
}

/** 14:02:10 */
export function clock(t: number | string): string {
  const d = new Date(t)
  return [d.getHours(), d.getMinutes(), d.getSeconds()].map((n) => String(n).padStart(2, '0')).join(':')
}
