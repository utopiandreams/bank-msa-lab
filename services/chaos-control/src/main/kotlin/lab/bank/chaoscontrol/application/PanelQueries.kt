package lab.bank.chaoscontrol.application

import org.springframework.stereotype.Component

/**
 * 패널이 3초마다 Prometheus에 묻는 것 (2026-12-05, 이름은 화면 web이 그대로 쓴다).
 * rate 창은 대시보드(bank-red.json)와 같은 1분: 짧게 하면 수집 간격(15초) 때문에 값이 비거나 튄다.
 * 그래서 장애 직후 소비량이 0으로 내려가는 데 최대 1분 걸린다. 랙·파드 수는 rate가 아니라 바로 보인다
 */
@Component
class PanelQueries(props: ChaosControlProperties) {
    private val ns = props.namespace

    val metrics: Map<String, String> = linkedMapOf(
        // 송금 쪽 (고객이 피해를 보나): notification이 죽어도 이 셋은 그대로여야 한다
        "transferTps" to """sum(rate(http_server_requests_seconds_count{application="transfer",uri="/transfers",method="POST"}[1m]))""",
        "transferP99Seconds" to """histogram_quantile(0.99, sum by (le) (rate(http_server_requests_seconds_bucket{application="transfer",uri="/transfers",method="POST"}[1m])))""",
        "transferErrorRatio" to """application:http_server_requests_5xx:ratio_rate1m{application="transfer"}""",
        "transferUnresolved" to """sum(transfer_unresolved) or vector(0)""",   // 결과 불명 송금 수. 0건이면 시계열이 없어 비므로 0으로 채운다
        // 비동기 쪽 (이벤트가 쌓이나): 발행은 transfer Outbox 릴레이, 소비는 notification 리스너
        "consumerLag" to """sum(kafka_consumergroup_lag{consumergroup="notification"})""",
        "eventsPublished" to """sum(rate(spring_kafka_template_seconds_count{application="transfer"}[1m]))""",
        "eventsConsumed" to """sum(rate(spring_kafka_listener_seconds_count{application="notification"}[1m]))""",
    )

    /** 서비스 지도에 그릴 Deployment (순서 = 화면에 보내는 순서) */
    val deployments = listOf("gateway", "transfer", "core", "bank-mock", "notification", "reconciliation")
    val deploymentReady = """kube_deployment_status_replicas_available{namespace="$ns"}"""
    val deploymentDesired = """kube_deployment_spec_replicas{namespace="$ns"}"""

    /** Kafka 브로커는 Deployment가 아니라 Strimzi가 직접 만드는 파드라 파드 준비 상태로 센다 */
    val kafkaReady = """sum(kube_pod_status_ready{namespace="$ns",pod=~"bank-kafka-dual-role-.*",condition="true"})"""
    val kafkaDesired = """count(kube_pod_status_ready{namespace="$ns",pod=~"bank-kafka-dual-role-.*",condition="true"})"""
}
