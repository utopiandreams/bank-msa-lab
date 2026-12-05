import type { Snapshot } from '../api'
import { ms, num, pct } from '../format'
import { STATUS, type Status } from '../status'
import { Card } from './Card'

function Tile({ label, value, status, note }: { label: string; value: string; status: Status; note?: string }) {
  const st = STATUS[status]
  return (
    <div className="rounded-lg bg-surface-2 px-3 py-2.5">
      <div className="text-xs text-ink-2">{label}</div>
      <div className="mt-1 mb-0.5 text-2xl font-semibold tabular-nums">{value}</div>
      <span className="inline-flex items-center gap-1.5 text-[11.5px] text-ink-2">
        <i className="inline-block size-2 rounded-full" style={{ background: st.color }} />
        {note ?? st.label}
      </span>
    </div>
  )
}

/** 큰 숫자: 고객이 피해를 보나(송금 쪽) + 이벤트가 쌓이나(비동기 쪽) */
export function Tiles({ latest }: { latest?: Snapshot }) {
  const m = latest?.metrics ?? {}
  const noti = latest?.services.find((s) => s.name === 'notification')
  const lag = m.consumerLag ?? null
  const notReady = noti && noti.ready != null && noti.desired != null && noti.ready < noti.desired
  const err = m.transferErrorRatio ?? null
  return (
    <Card title="한눈에 보는 숫자">
      <div className="grid grid-cols-2 gap-2">
        <Tile label="송금 TPS" value={num(m.transferTps)} status={m.transferTps == null ? 'idle' : 'good'} note="건/초 (1분 평균)" />
        <Tile label="송금 p99" value={ms(m.transferP99Seconds)} status={m.transferP99Seconds == null ? 'idle' : m.transferP99Seconds > 1 ? 'warn' : 'good'} />
        <Tile label="송금 에러율 (5xx)" value={pct(err)} status={err == null ? 'idle' : err > 0.01 ? 'crit' : 'good'} />
        <Tile label="결과 불명 송금" value={num(m.transferUnresolved)} status={m.transferUnresolved == null ? 'idle' : m.transferUnresolved > 0 ? 'warn' : 'good'} note={m.transferUnresolved ? '해소 대기' : undefined} />
        <Tile label="컨슈머 랙" value={num(lag)} status={lag == null ? 'idle' : lag === 0 ? 'good' : notReady ? 'crit' : 'warn'}
          note={lag == null ? undefined : lag === 0 ? '정상' : notReady ? '쌓이는 중' : '따라잡는 중'} />
        <Tile label="notification 파드" value={noti ? (noti.ready ?? '?') + '/' + (noti.desired ?? '?') : '—'} status={!noti ? 'idle' : notReady ? 'crit' : 'good'} note={notReady ? '준비 안 됨' : undefined} />
      </div>
      <p className="mt-2 text-xs leading-relaxed text-ink-2">
        위 네 칸은 <b>송금 쪽</b> 숫자예요. notification이 죽어도 송금은 계속 되는지가 여기서 보여요. 잔액 정합성 칸은 13주 차에 추가해요.
      </p>
    </Card>
  )
}
