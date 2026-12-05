import { CartesianGrid, Line, LineChart, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { clock, num } from '../format'

export type Series = { key: string; label: string; color: string }
export type Marker = { t: number; label: string }

/** 추이 차트 하나: 선 2px, 세로 마커(주입·해제·회복), 마우스를 올리면 그 시점 값 */
export function TrendChart({ data, series, markers, from, to, height = 170 }: {
  data: Record<string, number | null>[]
  series: Series[]
  markers: Marker[]
  from: number
  to: number
  height?: number
}) {
  return (
    <ResponsiveContainer width="100%" height={height}>
      <LineChart data={data} margin={{ top: 18, right: 12, bottom: 0, left: 0 }}>
        <CartesianGrid stroke="var(--color-hair)" vertical={false} />
        <XAxis dataKey="t" type="number" domain={[from, to]} scale="time" tickFormatter={(t) => clock(t).slice(0, 5)}
          stroke="var(--color-axis)" tick={{ fill: 'var(--color-ink-2)', fontSize: 11 }} tickCount={6} />
        <YAxis width={44} stroke="var(--color-axis)" tick={{ fill: 'var(--color-ink-2)', fontSize: 11 }} tickFormatter={(v) => num(v)} allowDecimals />
        <Tooltip
          isAnimationActive={false}
          contentStyle={{ background: '#0b0b0b', border: '1px solid var(--color-hair)', borderRadius: 6, fontSize: 12 }}
          labelStyle={{ color: 'var(--color-ink-2)' }}
          itemStyle={{ color: 'var(--color-ink)' }}
          labelFormatter={(t) => clock(t as number)}
          formatter={(v, name) => [num(v as number), series.find((s) => s.key === name)?.label ?? name]}
          cursor={{ stroke: 'var(--color-ink-2)', strokeWidth: 1 }}
        />
        {markers.filter((m) => m.t >= from && m.t <= to).map((m) => (
          <ReferenceLine key={m.label + m.t} x={m.t} stroke="var(--color-ink-2)"
            label={{ value: m.label, position: 'top', fill: 'var(--color-ink-2)', fontSize: 11 }} />
        ))}
        {series.map((s) => (
          <Line key={s.key} dataKey={s.key} stroke={s.color} strokeWidth={2} dot={false} isAnimationActive={false} connectNulls />
        ))}
      </LineChart>
    </ResponsiveContainer>
  )
}
