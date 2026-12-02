package lab.bank.chaoscontrol.domain

/**
 * 회복 조건 하나 = Prometheus 질의 결과가 기준값 이하 (ADR-0007 결정 1).
 * 예: 컨슈머 랙 합계 <= 0, 준비 안 된 파드 수 <= 0. 값을 모르면(질의 실패·시계열 없음) 충족 아님
 */
data class RecoveryCondition(
    val name: String,
    val promql: String,
    val threshold: Double = 0.0,
) {
    fun isMet(value: Double?): Boolean = value != null && value <= threshold
}
