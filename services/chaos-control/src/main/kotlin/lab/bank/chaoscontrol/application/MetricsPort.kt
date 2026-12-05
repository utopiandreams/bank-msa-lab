package lab.bank.chaoscontrol.application

/** 지표 질의 (구현: infrastructure/prometheus/PrometheusAdapter). null = 모름 (질의 실패·시계열 없음) */
interface MetricsPort {
    fun query(promql: String): Double?

    /** 시계열이 여러 개인 질의: 라벨 값 → 값 (예: deployment별 준비된 파드 수). 실패하면 빈 맵 */
    fun queryByLabel(promql: String, label: String): Map<String, Double>
}
