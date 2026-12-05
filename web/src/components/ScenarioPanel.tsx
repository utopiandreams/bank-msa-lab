import { useEffect, useState } from 'react'
import { fetchScenarios, startExperiment, type Experiment, type Scenario } from '../api'
import type { Connection } from '../useStream'
import { Card, WeekTag } from './Card'

/** 아직 없는 시나리오: 로드맵 주차 (CLAUDE.md 5장) */
const UPCOMING = [
  { title: '외부 은행 3초 지연', sub: 'NetworkChaos delay', week: '12주' },
  { title: '동시 출금 폭격', sub: 'k6 + 락 전략 스위치', week: '13주' },
  { title: '게이트웨이 느린 다운스트림', sub: 'MVC / 가상 스레드 / WebFlux', week: '14주' },
  { title: '핫 파티션 · 컨슈머 죽이기', sub: 'KEDA 오토스케일', week: '16주' },
  { title: 'DB 다운 · Redis 페일오버', sub: '정합성 확인', week: '17주' },
]

export function ScenarioPanel({ experiments, connection }: { experiments: Experiment[]; connection: Connection }) {
  const [scenarios, setScenarios] = useState<Scenario[]>([])
  const [busy, setBusy] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  // 처음 열 때 + chaos-control에 다시 붙을 때마다 목록을 받는다 (꺼져 있다 살아나도 버튼이 생기게)
  useEffect(() => {
    if (connection === 'retrying') return
    let cancelled = false
    fetchScenarios()
      .then((s) => { if (!cancelled) { setScenarios(s); setError(null) } })
      .catch((e) => { if (!cancelled) setError(e.message) })
    return () => { cancelled = true }
  }, [connection])

  const run = async (name: string) => {
    setBusy(name)
    setError(null)
    try {
      await startExperiment(name)
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(null)
    }
  }

  return (
    <div className="flex flex-col gap-3">
      <Card title="시나리오">
        {scenarios.map((s) => {
          const running = experiments.some((e) => e.scenario === s.name && !['RECOVERED', 'NOT_RECOVERED', 'FAILED'].includes(e.phase))
          return (
            <button
              key={s.name}
              onClick={() => run(s.name)}
              disabled={busy !== null}
              className={'mb-2 flex w-full cursor-pointer items-center gap-2 rounded-lg border bg-surface-2 px-3 py-2.5 text-left hover:border-accent disabled:cursor-wait ' +
                (running ? 'border-accent shadow-[inset_3px_0_0_var(--color-accent)]' : 'border-hair')}
            >
              <span className="flex-1">
                {s.title}
                <small className="mt-0.5 block text-ink-2">
                  장애 {s.durationSeconds}초 · 회복 대기 {s.recoveryTimeoutSeconds}초{running ? ' · 진행 중 (또 누르면 겹쳐서 실행)' : ''}
                </small>
              </span>
              <span className="text-accent">▶</span>
            </button>
          )
        })}
        {UPCOMING.map((s) => (
          <div key={s.title} className="mb-2 flex items-center gap-2 rounded-lg border border-hair bg-surface-2 px-3 py-2.5 opacity-45">
            <span className="flex-1">
              {s.title}
              <small className="mt-0.5 block text-ink-2">{s.sub}</small>
            </span>
            <WeekTag>{s.week}</WeekTag>
          </div>
        ))}
        {error && <p className="mt-1 text-crit">✕ {error}</p>}
      </Card>
      <Card title="부하">
        <div className="flex items-center gap-2 opacity-45">
          <span className="flex-1">
            k6 부하 같이 걸기
            <span className="block text-xs text-ink-2">집 노트북(bank-cp3)에서 송금 200건/초</span>
          </span>
          <WeekTag>다음 조각</WeekTag>
        </div>
      </Card>
      <Card title="실험 스위치">
        {[
          ['락 전략', '13주'],
          ['멱등 처리', '13주'],
          ['게이트웨이 모드', '14주'],
          ['서킷 브레이커', '15주'],
        ].map(([name, week]) => (
          <div key={name} className="my-2 flex items-center gap-2 opacity-45">
            <span className="flex-1">{name}</span>
            <WeekTag>{week}</WeekTag>
          </div>
        ))}
      </Card>
    </div>
  )
}
