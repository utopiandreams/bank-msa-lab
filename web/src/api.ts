// chaos-control과 주고받는 모양 (services/chaos-control/.../api/ChaosControlDtos.kt)

export type Metrics = {
  transferTps?: number | null
  transferP99Seconds?: number | null
  transferErrorRatio?: number | null
  transferUnresolved?: number | null
  consumerLag?: number | null
  eventsPublished?: number | null
  eventsConsumed?: number | null
}

export type Service = { name: string; ready: number | null; desired: number | null }

export type Snapshot = { at: string; metrics: Metrics; services: Service[] }

export type Phase = 'INJECTING' | 'FAULT_ACTIVE' | 'RECOVERING' | 'RECOVERED' | 'NOT_RECOVERED' | 'FAILED'

export type Observation = { name: string; value: number | null; met: boolean; promql: string }

export type Experiment = {
  id: string
  scenario: string
  title: string
  phase: Phase
  phaseLabel: string
  durationSeconds: number
  recoveryTimeoutSeconds: number
  startedAt: string
  injectedAt: string | null
  releasedAt: string | null
  recoveredAt: string | null
  finishedAt: string | null
  recoverySeconds: number | null
  observations: Observation[]
  overlappedWith: string[]
  message: string | null
}

export type Scenario = { name: string; title: string; durationSeconds: number; recoveryTimeoutSeconds: number; recovery: string[] }

export async function fetchScenarios(): Promise<Scenario[]> {
  const res = await fetch('/api/scenarios')
  if (!res.ok) throw new Error('시나리오 목록을 못 받음 (' + res.status + ')')
  return res.json()
}

export async function startExperiment(scenario: string): Promise<Experiment> {
  const res = await fetch('/api/experiments', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ scenario }),
  })
  if (!res.ok) throw new Error((await res.json().catch(() => null))?.message ?? '실험 시작 실패 (' + res.status + ')')
  return res.json()
}
