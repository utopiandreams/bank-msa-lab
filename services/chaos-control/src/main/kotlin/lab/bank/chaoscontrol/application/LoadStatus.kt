package lab.bank.chaoscontrol.application

import java.time.Instant

/**
 * 평소 트래픽 발생기(집 노트북 bank-cp3의 k6)의 지금 단계 (2026-12-05).
 * level: normal | 1 | 2 | 3, perSecond: 고정 단계의 초당 건수 (평상시는 시간대별이라 null), until: 평상시로 자동 복귀하는 시각
 */
data class LoadStatus(
    val level: String,
    val label: String,
    val perSecond: Int?,
    val until: Instant?,
    val running: Boolean,
)
