import type { Experiment } from '../api'
import { num } from '../format'
import { useNow } from '../useNow'
import { Card } from './Card'

const STEPS = [
  ['INJECTING', '① 장애 거는 중'],
  ['FAULT_ACTIVE', '② 장애 중'],
  ['RECOVERING', '③ 회복 확인 중'],
  ['RECOVERED', '④ 회복'],
] as const

const sec = (from: string, to: number) => (to - Date.parse(from)) / 1000

/** 지금 실험: 4단계 중 어디인가, 회복했나 (회복 시간 = 실험 수치, ADR-0007) */
export function ExperimentCard({ experiment: e }: { experiment?: Experiment }) {
  const now = useNow()
  if (!e) {
    return (
      <Card title="지금 실험">
        <p className="text-ink-2">아직 실험이 없어요. 왼쪽 시나리오를 누르면 여기서 단계와 회복 시간이 보여요.</p>
      </Card>
    )
  }
  const failed = e.phase === 'NOT_RECOVERED' || e.phase === 'FAILED'
  const order = STEPS.findIndex(([p]) => p === e.phase)
  const current = failed ? (e.releasedAt ? 2 : e.injectedAt ? 1 : 0) : order

  let label = '', big = ''
  if (e.phase === 'RECOVERED') { label = '회복 시간 (해제 → 조건 충족)'; big = e.recoverySeconds!.toFixed(1) + '초' }
  else if (e.phase === 'RECOVERING') { label = '해제 후 지난 시간'; big = sec(e.releasedAt!, now).toFixed(0) + '초' }
  else if (e.phase === 'FAULT_ACTIVE') { label = '장애 남은 시간 (예정)'; big = Math.max(0, e.durationSeconds - sec(e.injectedAt!, now)).toFixed(0) + '초' }
  else if (e.phase === 'INJECTING') { label = '장애 거는 중'; big = sec(e.startedAt, now).toFixed(0) + '초' }
  else { label = e.phaseLabel; big = e.phase === 'NOT_RECOVERED' ? '회복 실패' : '실험 실패' }

  const budgetUsed = e.releasedAt
    ? Math.min(1, ((e.recoveredAt ? Date.parse(e.recoveredAt) : e.finishedAt ? Date.parse(e.finishedAt) : now) - Date.parse(e.releasedAt)) / 1000 / e.recoveryTimeoutSeconds)
    : 0

  return (
    <Card title={'지금 실험 · ' + e.title}>
      <div className="flex flex-wrap items-center gap-3.5">
        <div className="flex min-w-[380px] flex-1 gap-1">
          {STEPS.map(([p, name], i) => {
            const isNow = i === current
            const color = isNow ? (failed ? 'border-crit text-ink' : 'border-accent text-ink') : i < current ? 'border-transparent text-ink-2' : 'border-transparent text-ink-3'
            return <div key={p} className={'flex-1 rounded-md border bg-surface-2 px-2 py-1.5 text-center text-xs ' + color}>{name}</div>
          })}
        </div>
        <div className="min-w-[150px]">
          <div className="text-xs text-ink-2">{label}</div>
          <div className={'text-[26px] font-semibold tabular-nums ' + (failed ? 'text-crit' : '')}>{big}</div>
        </div>
      </div>
      <div className="mt-2.5 text-xs text-ink-2">
        회복 조건:{' '}
        {e.observations.map((o, i) => (
          <span key={o.name}>
            {i > 0 && ' · '}
            {o.name} = 0{' '}
            {o.met ? <span className="text-good">✓</span> : <span className="text-warn">({num(o.value)})</span>}
          </span>
        ))}
        {e.observations.length === 0 && '장애 중 첫 관측을 기다리는 중'}
      </div>
      <div className="mt-1.5 h-1.5 overflow-hidden rounded-sm bg-surface-2" title="회복 대기 중 쓴 시간">
        <i className={'block h-full ' + (e.phase === 'RECOVERED' ? 'bg-good' : failed ? 'bg-crit' : 'bg-accent')} style={{ width: budgetUsed * 100 + '%' }} />
      </div>
      <div className="mt-1 text-xs text-ink-2">
        {e.message ?? '회복 대기 ' + e.recoveryTimeoutSeconds + '초 (해제 후 이 안에 조건을 못 채우면 "회복 실패")'}
        {e.overlappedWith.length > 0 && ' · 다른 실험과 겹침: ' + e.overlappedWith.join(', ')}
      </div>
    </Card>
  )
}
