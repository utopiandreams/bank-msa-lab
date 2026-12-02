package lab.bank.chaoscontrol.domain

import java.time.Duration

/**
 * 시나리오 = 장애 주문서 + 지켜볼 지표(회복 조건) + 장애 시간 + 회복을 기다릴 시간 (ADR-0007 결정 1, 개발자 설계).
 * 패널 버튼 하나에 하나. 회복 조건이 곧 "이 실험에서 지켜볼 숫자"다
 */
data class Scenario(
    val name: String,
    val title: String,
    val chaos: ChaosOrder,
    val duration: Duration,
    val recovery: List<RecoveryCondition>,
    val recoveryTimeout: Duration,
)
