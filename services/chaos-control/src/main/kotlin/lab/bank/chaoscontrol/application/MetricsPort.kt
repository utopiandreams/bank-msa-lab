package lab.bank.chaoscontrol.application

/** 지표 질의 (구현: infrastructure/prometheus/PrometheusAdapter). null = 모름 (질의 실패·시계열 없음) */
interface MetricsPort {
    fun query(promql: String): Double?
}
