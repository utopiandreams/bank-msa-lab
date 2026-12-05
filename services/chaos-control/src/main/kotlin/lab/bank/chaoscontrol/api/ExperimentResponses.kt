package lab.bank.chaoscontrol.api

import lab.bank.chaoscontrol.domain.Experiment

/** 실험 → 응답 (REST 응답과 SSE 장면이 같은 모양을 쓴다) */
fun Experiment.toResponse(): ExperimentResponse {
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
