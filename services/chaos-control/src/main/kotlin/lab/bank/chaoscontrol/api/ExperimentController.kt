package lab.bank.chaoscontrol.api

import lab.bank.chaoscontrol.application.ExperimentService
import lab.bank.chaoscontrol.application.ScenarioCatalog
import lab.bank.chaoscontrol.application.UnknownScenarioException
import lab.bank.chaoscontrol.domain.Experiment
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.time.Duration

/**
 * 패널 버튼 뒤의 API (13주 차 web이 부른다). 지금은 클러스터 안에서만 (Ingress 없음, port-forward로 curl)
 *   POST /experiments {"scenario":"notification-down"} → 201 + 실험 (주문서 생성)
 *   GET  /experiments/{id}                              → 단계·관측값·회복 시간 (패널은 SSE로 바뀔 예정)
 */
@RestController
class ExperimentController(
    private val experiments: ExperimentService,
    private val catalog: ScenarioCatalog,
) {

    @GetMapping("/scenarios")
    fun scenarios(): List<ScenarioResponse> = catalog.all().map {
        ScenarioResponse(it.name, it.title, it.duration.seconds, it.recoveryTimeout.seconds, it.recovery.map { c -> c.name })
    }

    @PostMapping("/experiments")
    fun start(@RequestBody request: StartExperimentRequest): ResponseEntity<ExperimentResponse> {
        val duration = request.durationSeconds?.let { seconds(it, "durationSeconds") }
        val recoveryTimeout = request.recoveryTimeoutSeconds?.let { seconds(it, "recoveryTimeoutSeconds") }
        val experiment = experiments.start(request.scenario, duration, recoveryTimeout)
        return ResponseEntity.status(HttpStatus.CREATED).body(experiment.toResponse())
    }

    @GetMapping("/experiments")
    fun list(): List<ExperimentResponse> = experiments.all().map { it.toResponse() }

    @GetMapping("/experiments/{id}")
    fun get(@PathVariable id: String): ResponseEntity<ExperimentResponse> =
        experiments.find(id)?.let { ResponseEntity.ok(it.toResponse()) } ?: ResponseEntity.notFound().build()

    @ExceptionHandler(UnknownScenarioException::class)
    fun unknownScenario(e: UnknownScenarioException) =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponse(e.message ?: "없는 시나리오"))

    @ExceptionHandler(IllegalArgumentException::class)
    fun badRequest(e: IllegalArgumentException) =
        ResponseEntity.badRequest().body(ErrorResponse(e.message ?: "잘못된 요청"))

    /** 장애 시간·회복 대기는 10초~10분 (실수로 하루짜리 장애를 거는 것을 막는다) */
    private fun seconds(value: Long, field: String): Duration {
        require(value in 10..600) { "${field}는 10~600초: $value" }
        return Duration.ofSeconds(value)
    }

    private fun Experiment.toResponse(): ExperimentResponse {
        val values = observations()
        return ExperimentResponse(
            id = id,
            scenario = scenario.name,
            title = scenario.title,
            phase = phase.name,
            phaseLabel = phase.label,
            chaosName = chaosName,
            durationSeconds = duration.seconds,
            recoveryTimeoutSeconds = recoveryTimeout.seconds,
            startedAt = startedAt,
            injectedAt = injectedAt,
            releasedAt = releasedAt,
            recoveredAt = recoveredAt,
            finishedAt = finishedAt,
            recoverySeconds = recoverySeconds,
            observations = scenario.recovery.map { ObservationResponse(it.name, values[it.name], it.isMet(values[it.name]), it.promql) },
            overlappedWith = overlappedWith(),
            message = message,
        )
    }
}
