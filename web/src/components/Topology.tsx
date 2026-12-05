import type { Service } from '../api'
import { num } from '../format'
import { STATUS, type Status } from '../status'
import { Card } from './Card'

const W = 140, H = 46
const NODES: Record<string, { x: number; y: number }> = {
  gateway: { x: 10, y: 127 }, transfer: { x: 190, y: 127 },
  core: { x: 360, y: 20 }, 'bank-mock': { x: 360, y: 127 },
  kafka: { x: 360, y: 234 }, notification: { x: 530, y: 234 },
  reconciliation: { x: 530, y: 20 },
}
const EDGES = [['gateway', 'transfer'], ['transfer', 'core'], ['transfer', 'bank-mock'], ['transfer', 'kafka'], ['kafka', 'notification']]

function statusOf(s: Service | undefined, name: string, lag: number): { status: Status; label: string } {
  if (!s || s.ready == null || s.desired == null) return { status: 'idle', label: '모름' }
  if (s.ready === 0 && s.desired > 0) return { status: 'crit', label: '장애' }
  if (s.ready < s.desired) return { status: 'warn', label: '일부 장애' }
  if (lag > 0 && name === 'kafka') return { status: 'warn', label: '줄 쌓임' }
  if (lag > 0 && name === 'notification') return { status: 'warn', label: '따라잡는 중' }
  return { status: 'good', label: '정상' }
}

/** 서비스 지도: 어디가 아픈가. 파드 준비 수는 Prometheus(kube-state-metrics), 15~30초 늦게 보일 수 있다 */
export function Topology({ services, lag }: { services: Service[]; lag: number }) {
  const byName = Object.fromEntries(services.map((s) => [s.name, s]))
  return (
    <Card title="서비스 지도">
      <svg viewBox="0 0 680 300" width="100%" style={{ maxHeight: 300 }} role="img" aria-label="서비스 토폴로지">
        {EDGES.map(([a, b]) => {
          const A = NODES[a], B = NODES[b]
          const x1 = A.x + W, y1 = A.y + H / 2, x2 = B.x, y2 = B.y + H / 2, mx = (x1 + x2) / 2
          return <path key={a + b} d={`M${x1} ${y1} C${mx} ${y1} ${mx} ${y2} ${x2} ${y2}`} fill="none" stroke="var(--color-axis)" strokeWidth={2} />
        })}
        {lag > 0 && (
          <text x={NODES.kafka.x + W + 15} y={NODES.kafka.y + H + 20} fill="var(--color-ink)" fontSize={12}>랙 {num(lag)}</text>
        )}
        {Object.entries(NODES).map(([name, n]) => {
          const s = byName[name]
          const { status, label } = statusOf(s, name, lag)
          const st = STATUS[status]
          const pods = name === 'reconciliation' ? '배치' : (name === 'kafka' ? '브로커 ' : '파드 ') + (s?.ready ?? '?') + '/' + (s?.desired ?? '?')
          return (
            <g key={name}>
              <rect x={n.x} y={n.y} width={W} height={H} rx={8} fill="var(--color-surface-2)" stroke={st.color} strokeWidth={status === 'good' ? 1.5 : 2.5}
                style={{ transition: 'stroke 300ms' }} />
              <text x={n.x + 10} y={n.y + 19} fill="var(--color-ink)" fontSize={13} fontWeight={600}>{name === 'kafka' ? 'Kafka' : name}</text>
              <text x={n.x + 10} y={n.y + 36} fill="var(--color-ink-2)" fontSize={11}>
                <tspan fill={st.color}>{st.icon}</tspan> {label} · {pods}
              </text>
            </g>
          )
        })}
      </svg>
    </Card>
  )
}
