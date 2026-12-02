package lab.bank.chaoscontrol.domain

// Chaos Mesh 주문서 종류. kind = 문서 안의 kind, plural = API 경로 (/apis/chaos-mesh.org/v1alpha1/namespaces/bank/<plural>)
// RBAC Role(deploy/apps/chaos-control/values.yaml)의 resources와 맞춘다
enum class ChaosKind(val kind: String, val plural: String) {
    POD_CHAOS("PodChaos", "podchaos"),
    NETWORK_CHAOS("NetworkChaos", "networkchaos"),
}
