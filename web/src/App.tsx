import { useMemo } from 'react'
import { Card } from './components/Card'
import { ExperimentCard } from './components/ExperimentCard'
import { ScenarioPanel } from './components/ScenarioPanel'
import { Tiles } from './components/Tiles'
import { Timeline } from './components/Timeline'
import { Topology } from './components/Topology'
import { TrendChart, type Marker } from './components/TrendChart'
import { clock } from './format'
import { useNow } from './useNow'
import { useStream } from './useStream'

const WINDOW_MS = 10 * 60 * 1000

export default function App() {
  const { snapshots, experiments, connection, latest } = useStream()
  const now = useNow(1000)

  const data = useMemo(() => snapshots.map((s) => ({
    t: Date.parse(s.at),
    lag: s.metrics.consumerLag ?? null,
    pub: s.metrics.eventsPublished ?? null,
    cons: s.metrics.eventsConsumed ?? null,
  })), [snapshots])

  const markers: Marker[] = experiments.flatMap((e) => [
    e.injectedAt && { t: Date.parse(e.injectedAt), label: '주입' },
    e.releasedAt && { t: Date.parse(e.releasedAt), label: '해제' },
    e.recoveredAt && { t: Date.parse(e.recoveredAt), label: '회복' },
  ].filter(Boolean) as Marker[]).concat(snapshots.flatMap((s, i) => {
    const before = snapshots[i - 1]?.load, after = s.load
    return before && after && before.level !== after.level ? [{ t: Date.parse(s.at), label: after.level === 'normal' ? '부하↓' : '부하 ' + after.level }] : []
  }))

  const from = now - WINDOW_MS
  const conn = connection === 'open' ? ['var(--color-good)', '연결됨'] : connection === 'connecting' ? ['var(--color-ink-2)', '연결 중'] : ['var(--color-warn)', '다시 연결 중']

  return (
    <div className="min-h-screen">
      <header className="flex items-center gap-4 border-b border-hair px-5 py-3">
        <h1 className="text-[15px] font-semibold">Bank Chaos Panel</h1>
        <span className="inline-flex items-center gap-1.5 text-xs text-ink-2">
          <i className="inline-block size-2 rounded-full" style={{ background: conn[0] }} />
          {conn[1]}
        </span>
        <span className="flex-1" />
        <span className="tabular-nums text-ink-2">{clock(now)}</span>
      </header>
      <main className="grid grid-cols-[270px_1fr_330px] gap-3 px-5 pt-3 pb-5">
        <ScenarioPanel experiments={experiments} connection={connection} load={latest?.load} />
        <div className="flex flex-col gap-3">
          <ExperimentCard experiment={experiments[0]} />
          <Topology services={latest?.services ?? []} lag={latest?.metrics.consumerLag ?? 0} />
          <div className="grid grid-cols-2 gap-3">
            <Card title="컨슈머 랙 (notification이 아직 못 읽은 이벤트 수)">
              <TrendChart data={data} series={[{ key: 'lag', label: '랙', color: 'var(--color-accent)' }]} markers={markers} from={from} to={now} />
            </Card>
            <Card title="이벤트 흐름 (건/초, 1분 평균)">
              <div className="-mt-1 mb-1 flex gap-3 text-xs text-ink-2">
                <span><i className="mr-1.5 inline-block h-0.5 w-3 align-middle bg-accent" />발행 (transfer → Kafka)</span>
                <span><i className="mr-1.5 inline-block h-0.5 w-3 align-middle bg-series-2" />소비 (Kafka → notification)</span>
              </div>
              <TrendChart data={data} height={150} markers={markers} from={from} to={now} series={[
                { key: 'pub', label: '발행', color: 'var(--color-accent)' },
                { key: 'cons', label: '소비', color: 'var(--color-series-2)' },
              ]} />
            </Card>
          </div>
        </div>
        <div className="flex flex-col gap-3">
          <Tiles latest={latest} />
          <Timeline experiments={experiments} snapshots={snapshots} />
          <Card title="Grafana" tag="13주">
            <p className="text-xs leading-relaxed text-ink-2">자세히 볼 때는 "Bank · 서비스 RED" 대시보드를 실험 시간 범위로 바로 열어요 (iframe 임베드 자리).</p>
          </Card>
        </div>
      </main>
    </div>
  )
}
