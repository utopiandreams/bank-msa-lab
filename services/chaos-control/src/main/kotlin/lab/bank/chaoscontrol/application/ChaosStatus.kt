package lab.bank.chaoscontrol.application

import java.time.Instant

/** 주문서에 Chaos Mesh가 적어 둔 기록: 마지막으로 건 시각, 마지막으로 푼 시각 (아직이면 null) */
data class ChaosStatus(
    val injectedAt: Instant?,
    val recoveredAt: Instant?,
)
