import { useEffect, useState } from 'react'
import type { Experiment, Snapshot } from './api'

const MAX = 200 // 3초 × 200 = 10분 (chaos-control history-size와 같게)

export type Connection = 'connecting' | 'open' | 'retrying'

/**
 * chaos-control GET /stream (SSE). 연결 직후 "history"로 지난 장면을 받고, 그 뒤 3초마다 "snapshot".
 * 끊기면 EventSource가 알아서 다시 붙고, 다시 붙으면 history가 또 와서 통째로 바꾼다 (빈 구간 없이)
 */
export function useStream() {
  const [snapshots, setSnapshots] = useState<Snapshot[]>([])
  const [experiments, setExperiments] = useState<Experiment[]>([])
  const [connection, setConnection] = useState<Connection>('connecting')

  useEffect(() => {
    const es = new EventSource('/api/stream')
    es.onopen = () => setConnection('open')
    es.onerror = () => setConnection('retrying')
    es.addEventListener('history', (e) => {
      const data = JSON.parse((e as MessageEvent).data) as { snapshots: Snapshot[] }
      setSnapshots(data.snapshots.slice(-MAX))
    })
    es.addEventListener('snapshot', (e) => {
      const data = JSON.parse((e as MessageEvent).data) as Snapshot & { experiments: Experiment[] }
      setSnapshots((prev) => [...prev, { at: data.at, metrics: data.metrics, services: data.services, load: data.load }].slice(-MAX))
      setExperiments(data.experiments)
    })
    return () => es.close()
  }, [])

  return { snapshots, experiments, connection, latest: snapshots[snapshots.length - 1] }
}
