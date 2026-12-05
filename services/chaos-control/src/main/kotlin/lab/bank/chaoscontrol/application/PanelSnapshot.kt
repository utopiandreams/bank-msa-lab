package lab.bank.chaoscontrol.application

import java.time.Instant

/**
 * 패널 한 장면 (3초마다): 큰 숫자·차트용 지표 + 서비스 지도용 파드 상태.
 * 실험 상태는 여기 넣지 않는다: 실험은 지금 상태만 보내면 되고, 이건 차트용으로 지난 장면을 쌓아 두는 값이라서
 */
data class PanelSnapshot(
    val at: Instant,
    val metrics: Map<String, Double?>,
    val services: List<ServiceHealth>,
    val load: LoadStatus?,   // 부하 단계 (노트북 에이전트, 모르면 null)
)
