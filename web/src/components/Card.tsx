import type { ReactNode } from 'react'

export function Card({ title, tag, children, className = '' }: { title: string; tag?: string; children: ReactNode; className?: string }) {
  return (
    <section className={'rounded-[10px] border border-white/8 bg-surface p-3.5 ' + className}>
      <h2 className="mb-2.5 flex items-center gap-1.5 text-xs font-semibold text-ink-2">
        {title}
        {tag && <WeekTag>{tag}</WeekTag>}
      </h2>
      {children}
    </section>
  )
}

/** 아직 없는 칸: 몇 주 차에 채워지는지 */
export function WeekTag({ children }: { children: ReactNode }) {
  return <span className="whitespace-nowrap rounded border border-hair px-1.5 py-px text-[10.5px] font-normal text-ink-2">{children}</span>
}
