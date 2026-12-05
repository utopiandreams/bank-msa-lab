package lab.bank.chaoscontrol.api

import lab.bank.chaoscontrol.application.LoadStatus
import java.time.Instant

data class StartExperimentRequest(
    val scenario: String,
    val durationSeconds: Long? = null,          // 비우면 시나리오 기본값
    val recoveryTimeoutSeconds: Long? = null,   // 비우면 시나리오 기본값 (1분)
)

data class ExperimentResponse(
    val id: String,
    val scenario: String,
    val title: String,
    val phase: String,
    val phaseLabel: String,
    val chaosName: String,
    val durationSeconds: Long,
    val recoveryTimeoutSeconds: Long,
    val startedAt: Instant,
    val injectedAt: Instant?,
    val releasedAt: Instant?,
    val recoveredAt: Instant?,
    val finishedAt: Instant?,
    val recoverySeconds: Double?,
    val observations: List<ObservationResponse>,
    val overlappedWith: Set<String>,
    val message: String?,
)

data class ObservationResponse(
    val name: String,
    val value: Double?,
    val met: Boolean,
    val promql: String,
)

data class ScenarioResponse(
    val name: String,
    val title: String,
    val durationSeconds: Long,
    val recoveryTimeoutSeconds: Long,
    val recovery: List<String>,
)

/** SSE "snapshot" 이벤트 (3초마다): 지표 + 서비스 파드 상태 + 지금 실험들 */
data class PanelEvent(
    val at: Instant,
    val metrics: Map<String, Double?>,          // 이름은 application/PanelQueries. null = 모름
    val services: List<ServiceResponse>,
    val load: LoadStatus?,                      // 부하 단계 (모르면 null)
    val experiments: List<ExperimentResponse>,  // 최근 것부터
)

/** SSE "history" 이벤트 (연결 직후 한 번): 차트를 채울 지난 장면들 (오래된 것부터) */
data class PanelHistoryEvent(
    val snapshots: List<PanelSnapshotResponse>,
)

data class PanelSnapshotResponse(
    val at: Instant,
    val metrics: Map<String, Double?>,
    val services: List<ServiceResponse>,
    val load: LoadStatus?,
)

data class ChangeLoadRequest(val level: String)   // normal | 1 | 2 | 3

data class ServiceResponse(
    val name: String,
    val ready: Int?,     // 준비된 파드
    val desired: Int?,   // 원하는 파드
)

data class ErrorResponse(val message: String)
