package lab.bank.chaoscontrol.application

/** 서비스 지도의 노드 하나: 준비된 파드 / 원하는 파드. null = 모름 (Prometheus에 아직 없음) */
data class ServiceHealth(
    val name: String,
    val ready: Int?,
    val desired: Int?,
)
