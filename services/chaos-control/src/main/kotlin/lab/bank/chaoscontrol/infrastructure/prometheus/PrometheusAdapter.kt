package lab.bank.chaoscontrol.infrastructure.prometheus

import lab.bank.chaoscontrol.application.ChaosControlProperties
import lab.bank.chaoscontrol.application.MetricsPort
import org.slf4j.LoggerFactory
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.net.http.HttpClient
import java.time.Duration

/**
 * 회복 조건·패널 지표를 Prometheus에 묻는다 (GET /api/v1/query, 지금 시점 값).
 * 질의 결과는 그 지표를 마지막으로 긁은 값이다 → 회복 시간 정밀도는 수집 간격(15~30초)에 묶인다 (ADR-0007 결정 7)
 */
@Component
class PrometheusAdapter(props: ChaosControlProperties) : MetricsPort {

    private val client = RestClient.builder()
        .baseUrl(props.prometheusUrl)
        .requestFactory(
            JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build())
                .apply { setReadTimeout(Duration.ofSeconds(3)) },   // 외부 호출 타임아웃 (CLAUDE.md 7장)
        )
        .build()

    override fun query(promql: String): Double? =
        // 벡터 결과의 첫 시계열 값 ["<시각>", "<값>"]. 시계열이 없으면 모름(null) → 회복 조건 충족 아님
        fetch(promql)?.firstOrNull()?.number()

    override fun queryByLabel(promql: String, label: String): Map<String, Double> =
        fetch(promql).orEmpty().mapNotNull { series ->
            val key = series.metric?.get(label) ?: return@mapNotNull null
            series.number()?.let { key to it }
        }.toMap()

    private fun fetch(promql: String): List<PromSeries>? = try {
        client.get()
            .uri { it.path("/api/v1/query").queryParam("query", "{q}").build(promql) }
            .retrieve()
            .body<PromResponse>()
            ?.data?.result
    } catch (e: Exception) {
        log.warn("Prometheus 질의 실패 query={}: {}", promql, e.message)
        null
    }

    /** "NaN"(예: 요청 0건일 때 p99)도 모름으로 본다 */
    private fun PromSeries.number(): Double? = value?.getOrNull(1)?.toString()?.toDoubleOrNull()?.takeUnless { it.isNaN() }

    private data class PromResponse(val status: String?, val data: PromData?)
    private data class PromData(val resultType: String?, val result: List<PromSeries>?)
    private data class PromSeries(val metric: Map<String, String>?, val value: List<Any>?)

    companion object {
        private val log = LoggerFactory.getLogger(PrometheusAdapter::class.java)
    }
}
