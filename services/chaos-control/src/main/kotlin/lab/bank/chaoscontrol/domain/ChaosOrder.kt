package lab.bank.chaoscontrol.domain

/**
 * 장애 주문서 = Chaos Mesh 문서의 종류 + spec. deploy/chaos 폴더 YAML의 spec 부분과 같은 모양이다.
 * duration은 넣지 않는다: 실험을 시작할 때 정해서 붙인다 (요청마다 바꿀 수 있게)
 */
data class ChaosOrder(
    val kind: ChaosKind,
    val spec: Map<String, Any>,
)
