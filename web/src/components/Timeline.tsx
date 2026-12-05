import type { Experiment, Snapshot } from '../api'
import { clock } from '../format'
import { STATUS, type Status } from '../status'
import { Card } from './Card'

type Entry = { t: number; status: Status; text: string }

/**
 * 무슨 일이 몇 시에: 실험 기록(주입·해제·회복) + 파드 준비 수가 바뀐 순간(장면끼리 비교).
 * 최근 것이 위
 */
export function Timeline({ experiments, snapshots }: { experiments: Experiment[]; snapshots: Snapshot[] }) {
  const entries: Entry[] = []
  for (const e of experiments) {
    entries.push({ t: Date.parse(e.startedAt), status: 'idle', text: '실험 시작: ' + e.title })
    if (e.injectedAt) entries.push({ t: Date.parse(e.injectedAt), status: 'crit', text: '장애 적용 (Chaos Mesh)' })
    if (e.releasedAt) entries.push({ t: Date.parse(e.releasedAt), status: 'idle', text: '장애 해제 → 회복 확인 시작' })
    if (e.phase === 'RECOVERED' && e.recoveredAt) entries.push({ t: Date.parse(e.recoveredAt), status: 'good', text: '회복: ' + e.recoverySeconds!.toFixed(1) + '초' })
    if ((e.phase === 'NOT_RECOVERED' || e.phase === 'FAILED') && e.finishedAt) entries.push({ t: Date.parse(e.finishedAt), status: 'crit', text: e.phaseLabel + ': ' + (e.message ?? '') })
  }
  for (let i = 1; i < snapshots.length; i++) {
    const before = snapshots[i - 1].load, after = snapshots[i].load
    if (before && after && before.level !== after.level) {
      entries.push({ t: Date.parse(snapshots[i].at), status: after.level === 'normal' ? 'idle' : 'warn', text: '부하 → ' + after.label + (after.perSecond ? ' (' + after.perSecond + '건/초)' : '') })
    }
    const prev = Object.fromEntries(snapshots[i - 1].services.map((s) => [s.name, s]))
    for (const s of snapshots[i].services) {
      const p = prev[s.name]
      if (!p || p.ready == null || s.ready == null || p.ready === s.ready) continue
      const down = s.desired != null && s.ready < s.desired
      entries.push({ t: Date.parse(snapshots[i].at), status: down ? 'crit' : 'good', text: s.name + ' 파드 준비 ' + s.ready + '/' + (s.desired ?? '?') })
    }
  }
  entries.sort((a, b) => b.t - a.t)

  return (
    <Card title="타임라인">
      <div className="max-h-[260px] overflow-auto tabular-nums">
        {entries.length === 0 && <p className="text-ink-3">아직 기록이 없어요.</p>}
        {entries.slice(0, 50).map((e, i) => (
          <div key={i} className="flex gap-2.5 border-b border-hair py-1.5 last:border-b-0">
            <time className="flex-none text-ink-2">{clock(e.t)}</time>
            <span className="w-3.5 flex-none text-center" style={{ color: STATUS[e.status].color }}>{STATUS[e.status].icon}</span>
            <span>{e.text}</span>
          </div>
        ))}
      </div>
    </Card>
  )
}
