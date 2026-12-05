import { useState } from 'react'
import { changeLoad, type Load } from '../api'
import { STATUS } from '../status'
import { useNow } from '../useNow'
import { Card } from './Card'

const LEVELS: { level: Load['level']; name: string; sub: string }[] = [
  { level: 'normal', name: '평상시', sub: '0.2~1.5/초' },
  { level: '1', name: '1단계', sub: '30/초 · 60분' },
  { level: '2', name: '2단계', sub: '150/초 · 30분' },
  { level: '3', name: '3단계', sub: '800/초 · 10분' },
]

/**
 * 부하: 집 노트북 bank-cp3의 k6가 고객 입구(gateway Ingress)로 송금을 보낸다.
 * 1~3단계는 정한 시간이 지나면 노트북이 알아서 평상시로 (켜 둔 채 잊어도 DB가 차지 않게)
 */
export function LoadCard({ load }: { load: Load | null | undefined }) {
  const now = useNow(1000)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const change = async (level: Load['level']) => {
    if (level === '3' && !window.confirm('3단계(800건/초)는 transfer·gateway가 OOMKilled로 죽을 수 있어요 (5주 차 측정). 걸까요?')) return
    setBusy(true)
    setError(null)
    try {
      await changeLoad(level)
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(false)
    }
  }

  const left = load?.until ? Math.max(0, Math.round((Date.parse(load.until) - now) / 60000)) : null
  const st = !load ? STATUS.idle : !load.running ? STATUS.warn : load.level === 'normal' ? STATUS.good : load.level === '3' ? STATUS.crit : STATUS.warn

  return (
    <Card title="부하 (집 노트북의 k6 → 고객 입구)">
      <div className="mb-2 flex items-center gap-1.5 text-xs text-ink-2">
        <span style={{ color: st.color }}>{st.icon}</span>
        {!load ? '노트북(bank-cp3) 응답 없음' : (
          <span>
            {load.label}
            {load.perSecond != null && ' · ' + load.perSecond + '건/초'}
            {left != null && ' · 약 ' + left + '분 뒤 평상시'}
            {!load.running && ' · k6 재시작 중'}
          </span>
        )}
      </div>
      <div className="grid grid-cols-4 gap-1">
        {LEVELS.map((l) => {
          const on = load?.level === l.level
          return (
            <button key={l.level} onClick={() => change(l.level)} disabled={busy || !load || on}
              className={'cursor-pointer rounded-md border px-1 py-1.5 text-center disabled:cursor-default ' +
                (on ? 'border-accent bg-surface-2 text-ink' : 'border-hair text-ink-2 hover:border-accent disabled:opacity-45')}>
              <div className="text-xs">{l.name}</div>
              <div className="text-[10.5px] text-ink-3">{l.sub}</div>
            </button>
          )
        })}
      </div>
      {error && <p className="mt-1.5 text-xs text-crit">✕ {error}</p>}
      <p className="mt-2 text-xs leading-relaxed text-ink-2">부하만, 장애만, 둘 다를 버튼 조합으로 비교해요. 숫자 칸·차트에 반영되기까지 15~60초 걸려요.</p>
    </Card>
  )
}
