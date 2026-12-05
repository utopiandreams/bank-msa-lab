import { useEffect, useState } from 'react'

/** 남은 시간·지난 시간 표시용 (서버 장면은 3초마다라 그 사이를 채운다) */
export function useNow(intervalMs = 500) {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), intervalMs)
    return () => clearInterval(id)
  }, [intervalMs])
  return now
}
