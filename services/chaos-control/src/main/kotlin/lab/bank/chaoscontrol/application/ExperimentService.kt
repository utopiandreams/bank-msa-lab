package lab.bank.chaoscontrol.application

import lab.bank.chaoscontrol.domain.Experiment
import lab.bank.chaoscontrol.domain.ExperimentPhase
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 실험 지휘 (ADR-0007): 시작하면 주문서를 넣고, 스케줄러가 3초마다 진행 중인 실험을 한 단계씩 민다.
 *   INJECTING/FAULT_ACTIVE: 주문서에 Chaos Mesh가 적은 기록(걸었나·풀었나)을 본다
 *   FAULT_ACTIVE: 장애 중에도 지켜볼 숫자를 Prometheus에 물어 기록 (판정은 안 함)
 *   RECOVERING: 회복 조건을 Prometheus에 묻고 판정한다
 * 실험마다 스레드를 두지 않고 한 곳(tick)에서 미는 이유: 상태 머신이 한 군데서만 움직여 읽기 쉽고, 실험 수와 상관없이 스레드 하나
 */
@Service
class ExperimentService(
    private val catalog: ScenarioCatalog,
    private val chaos: ChaosPort,
    private val metrics: MetricsPort,
    private val props: ChaosControlProperties,
) {
    private val clock: Clock = Clock.systemUTC()
    private val experiments = ConcurrentHashMap<String, Experiment>()

    /** 동시 실행 허용 (ADR-0007 결정 4). 진행 중인 실험과 서로 "겹침"을 남긴다 */
    @Synchronized
    fun start(scenarioName: String, duration: Duration?, recoveryTimeout: Duration?): Experiment {
        val scenario = catalog.find(scenarioName)
        val now = clock.instant()
        val experiment = Experiment(
            id = UUID.randomUUID().toString().take(8),
            scenario = scenario,
            duration = duration ?: scenario.duration,
            recoveryTimeout = recoveryTimeout ?: scenario.recoveryTimeout,
            startedAt = now,
        )
        experiments.values.filterNot { it.phase.finished }.forEach {
            it.overlap(experiment.id)
            experiment.overlap(it.id)
        }
        experiments[experiment.id] = experiment
        trimFinished()
        try {
            chaos.create(experiment.chaosName, scenario.chaos, experiment.duration)
            log.info("실험 시작 id={} scenario={} chaos={} duration={}s", experiment.id, scenario.name, experiment.chaosName, experiment.duration.seconds)
        } catch (e: Exception) {
            experiment.fail("주문서 생성 실패: ${e.message}", now)
            log.warn("실험 시작 실패 id={} scenario={}: {}", experiment.id, scenario.name, e.message)
        }
        return experiment
    }

    fun find(id: String): Experiment? = experiments[id]

    fun all(): List<Experiment> = experiments.values.sortedByDescending { it.startedAt }

    @Scheduled(fixedDelayString = "\${chaos-control.tick-interval-ms:3000}")
    fun tick() {
        experiments.values.filterNot { it.phase.finished }.forEach { experiment ->
            try {
                advance(experiment)
            } catch (e: Exception) {
                log.warn("실험 진행 확인 실패 id={} (다음 회차에 다시): {}", experiment.id, e.message)
            }
        }
    }

    private fun advance(experiment: Experiment) {
        val now = clock.instant()
        val before = experiment.phase
        when (before) {
            ExperimentPhase.INJECTING -> followChaos(experiment, now)
            ExperimentPhase.FAULT_ACTIVE -> {
                experiment.record(observe(experiment))   // 장애 중에도 지켜볼 숫자를 남긴다 (판정은 해제 뒤)
                followChaos(experiment, now)
            }
            ExperimentPhase.RECOVERING -> experiment.observe(observe(experiment), now)
            else -> return
        }
        if (experiment.phase != before) {
            log.info("실험 id={} {} → {}{}", experiment.id, before, experiment.phase,
                experiment.recoverySeconds?.let { " (회복 ${it}초)" } ?: experiment.message?.let { " ($it)" } ?: "")
        }
        if (experiment.phase.finished) cleanUp(experiment)
    }

    private fun observe(experiment: Experiment): Map<String, Double?> =
        experiment.scenario.recovery.associate { it.name to metrics.query(it.promql) }

    /** 주문서에 Chaos Mesh가 적은 기록을 따라간다. 기한 안에 안 걸리거나 안 풀리면 실험 실패 */
    private fun followChaos(experiment: Experiment, now: Instant) {
        val status = chaos.status(experiment.chaosName, experiment.scenario.chaos.kind)
        if (status == null) {
            experiment.fail("주문서가 사라짐 (누가 지웠나?)", now)
            return
        }
        status.injectedAt?.let { experiment.markInjected(it) }
        val injected = experiment.injectedAt
        val recovered = status.recoveredAt
        if (injected != null && recovered != null && !recovered.isBefore(injected)) {
            experiment.markReleased(recovered)
        }
        when (experiment.phase) {
            ExperimentPhase.INJECTING ->
                if (now.isAfter(experiment.startedAt.plus(props.injectTimeout))) {
                    experiment.fail("${props.injectTimeout.seconds}초 안에 장애가 걸리지 않음 (대상 파드가 없나?)", now)
                }
            ExperimentPhase.FAULT_ACTIVE ->
                if (now.isAfter(injected!!.plus(experiment.duration).plus(props.releaseGrace))) {
                    experiment.fail("duration이 지났는데 해제가 안 보임 → 주문서를 지워 강제로 푼다", now)
                }
            else -> Unit
        }
    }

    /** 끝난 실험의 주문서를 지운다 (지우면 Chaos Mesh가 아직 걸린 장애도 푼다). 실패해도 duration이 지나면 풀려 있다 */
    private fun cleanUp(experiment: Experiment) {
        try {
            chaos.delete(experiment.chaosName, experiment.scenario.chaos.kind)
        } catch (e: Exception) {
            log.warn("주문서 삭제 실패 id={} chaos={}: {}", experiment.id, experiment.chaosName, e.message)
        }
    }

    /** 메모리에 무한히 쌓이지 않게: 끝난 실험은 최근 MAX_KEPT개만 */
    private fun trimFinished() {
        val finished = experiments.values.filter { it.phase.finished }.sortedBy { it.startedAt }
        finished.take((finished.size - MAX_KEPT).coerceAtLeast(0)).forEach { experiments.remove(it.id) }
    }

    companion object {
        private val log = LoggerFactory.getLogger(ExperimentService::class.java)
        private const val MAX_KEPT = 100
    }
}
