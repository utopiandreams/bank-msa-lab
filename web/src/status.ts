// 상태는 색 + 기호 + 말 세 가지로 (색만으로 구분하지 않는다). SVG 속성에도 쓰므로 hex로
export type Status = 'good' | 'warn' | 'crit' | 'idle'

export const STATUS: Record<Status, { label: string; color: string; icon: string }> = {
  good: { label: '정상', color: '#0aac23', icon: '●' },
  warn: { label: '저하', color: '#fbb315', icon: '▲' },
  crit: { label: '장애', color: '#dc3c3d', icon: '✕' },
  idle: { label: '모름', color: '#9c9c9c', icon: '○' },
}
