package lab.bank.chaoscontrol.application

import lab.bank.chaoscontrol.domain.ChaosKind
import lab.bank.chaoscontrol.domain.ChaosOrder
import lab.bank.chaoscontrol.domain.RecoveryCondition
import lab.bank.chaoscontrol.domain.Scenario
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * 시나리오 목록 = 패널 버튼 목록. 버튼을 늘릴 때는 여기에 하나 추가한다 (+ load-test·실험 기록, CLAUDE.md 9장 "한 세트").
 * 코드에 둔 이유: 아직 하나라서. 늘어나서 배포 없이 바꾸고 싶어지면 ConfigMap(YAML)으로 옮긴다
 */
@Component
class ScenarioCatalog(props: ChaosControlProperties) {

    private val ns = props.namespace

    private val scenarios: Map<String, Scenario> = listOf(
        // 2026-12-02 손으로 한 첫 장애 주입과 같다 (deploy/chaos/notification-pod-failure.yaml)
        // pod-failure: 파드를 지우지 않고 컨테이너를 pause로 바꿔치기 → duration 동안 소비가 멈춘다 (pod-kill은 몇 초 만에 새 파드가 떠서 장면이 짧다)
        Scenario(
            name = "notification-down",
            title = "notification 죽이기",
            chaos = ChaosOrder(
                kind = ChaosKind.POD_CHAOS,
                spec = mapOf(
                    "action" to "pod-failure",
                    "mode" to "one",
                    "selector" to mapOf(
                        "namespaces" to listOf(ns),
                        "labelSelectors" to mapOf("app.kubernetes.io/name" to "notification"),
                    ),
                ),
            ),
            duration = Duration.ofSeconds(60),
            recovery = listOf(
                // 밀린 알림이 다 처리됐나 (Strimzi kafka-exporter)
                RecoveryCondition("컨슈머 랙", """sum(kafka_consumergroup_lag{consumergroup="notification"})"""),
                // 파드가 다시 Ready인가 (kube-state-metrics). pod-failure는 파드 수는 그대로, Ready만 0/1이 된다
                RecoveryCondition("준비 안 된 파드", """sum(kube_deployment_status_replicas_unavailable{namespace="$ns",deployment="notification"})"""),
            ),
            recoveryTimeout = Duration.ofSeconds(60),
        ),
    ).associateBy { it.name }

    fun all(): List<Scenario> = scenarios.values.toList()

    fun find(name: String): Scenario = scenarios[name] ?: throw UnknownScenarioException(name)
}
