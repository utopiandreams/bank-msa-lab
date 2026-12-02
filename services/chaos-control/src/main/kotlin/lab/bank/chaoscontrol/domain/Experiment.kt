package lab.bank.chaoscontrol.domain

import java.time.Duration
import java.time.Instant

/**
 * 실험 한 번. 상태 변경은 이 메서드들로만 한다 (HTTP 스레드와 스케줄러 스레드가 같이 만지므로 @Synchronized).
 * 메모리에만 있다 (ADR-0007 결정 7)
 */
class Experiment(
    val id: String,
    val scenario: Scenario,
    val duration: Duration,
    val recoveryTimeout: Duration,
    val startedAt: Instant,
) {
    /** 쿠버네티스 문서 이름 (소문자·숫자·-, 63자 이하). 실험마다 달라야 동시에 같은 시나리오를 돌릴 수 있다 */
    val chaosName: String = "exp-$id-${scenario.name}".take(63)

    var phase: ExperimentPhase = ExperimentPhase.INJECTING
        private set
    var injectedAt: Instant? = null
        private set
    var releasedAt: Instant? = null
        private set
    var recoveredAt: Instant? = null
        private set
    var finishedAt: Instant? = null
        private set
    var message: String? = null
        private set

    private val latest = linkedMapOf<String, Double?>()
    private val overlapped = linkedSetOf<String>()

    /** 해제부터 회복까지 (실험 수치). 정밀도는 Prometheus 수집 간격에 묶인다 */
    val recoverySeconds: Double?
        get() {
            val released = releasedAt ?: return null
            val recovered = recoveredAt ?: return null
            return Duration.between(released, recovered).toMillis() / 1000.0
        }

    @Synchronized fun observations(): Map<String, Double?> = LinkedHashMap(latest)

    @Synchronized fun overlappedWith(): Set<String> = LinkedHashSet(overlapped)

    @Synchronized
    fun markInjected(at: Instant) {
        if (phase != ExperimentPhase.INJECTING) return
        injectedAt = at
        phase = ExperimentPhase.FAULT_ACTIVE
    }

    @Synchronized
    fun markReleased(at: Instant) {
        if (phase != ExperimentPhase.FAULT_ACTIVE) return
        releasedAt = at
        phase = ExperimentPhase.RECOVERING
    }

    /** 장애 중 관측값만 기록한다 (랙이 오르는 모습을 보여 주려고). 판정은 하지 않는다 */
    @Synchronized
    fun record(values: Map<String, Double?>) {
        if (phase == ExperimentPhase.FAULT_ACTIVE) latest.putAll(values)
    }

    /** 회복 조건 질의 결과를 반영. 전부 충족이면 회복, 아니면 기다릴 시간을 넘었는지 본다 */
    @Synchronized
    fun observe(values: Map<String, Double?>, now: Instant) {
        if (phase != ExperimentPhase.RECOVERING) return
        latest.putAll(values)
        val allMet = scenario.recovery.all { it.isMet(values[it.name]) }
        if (allMet) {
            recoveredAt = now
            finish(ExperimentPhase.RECOVERED, now, null)
        } else if (now.isAfter(releasedAt!!.plus(recoveryTimeout))) {
            val unmet = scenario.recovery.filterNot { it.isMet(values[it.name]) }
                .joinToString { "${it.name}=${values[it.name] ?: "모름"}" }
            finish(ExperimentPhase.NOT_RECOVERED, now, "${recoveryTimeout.seconds}초 안에 회복 안 됨 ($unmet)")
        }
    }

    @Synchronized
    fun fail(reason: String, now: Instant) {
        if (phase.finished) return
        finish(ExperimentPhase.FAILED, now, reason)
    }

    /** 같은 시간에 돈 다른 실험 (ADR-0007 결정 4): 서로 영향을 줬을 수 있어 전후 비교에서 뺀다 */
    @Synchronized
    fun overlap(otherId: String) {
        overlapped += otherId
    }

    private fun finish(to: ExperimentPhase, now: Instant, reason: String?) {
        phase = to
        finishedAt = now
        message = reason
    }
}
