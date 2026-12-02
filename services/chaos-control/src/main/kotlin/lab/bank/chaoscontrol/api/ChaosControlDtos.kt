package lab.bank.chaoscontrol.api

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

data class ErrorResponse(val message: String)
