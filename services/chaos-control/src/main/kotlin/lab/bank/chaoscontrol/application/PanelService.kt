package lab.bank.chaoscontrol.application

import org.springframework.context.ApplicationEventPublisher
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.time.Clock

/**
 * 패널 장면을 3초마다 만들어 이벤트로 알린다 (받아서 SSE로 보내는 쪽: api/PanelStreamController).
 * 지난 장면은 최근 historySize개(기본 200개 = 10분)를 메모리에 둔다 → 패널을 중간에 열어도 차트가 비어 있지 않다
 * 화면이 Prometheus에 직접 묻지 않는 이유: Prometheus를 밖에 열지 않고, 브라우저가 몇 개든 질의는 여기서 한 번
 */
@Service
class PanelService(
    private val queries: PanelQueries,
    private val metrics: MetricsPort,
    private val load: LoadPort,
    private val events: ApplicationEventPublisher,
    private val props: ChaosControlProperties,
) {
    private val clock: Clock = Clock.systemUTC()
    private val history = ArrayDeque<PanelSnapshot>()

    @Synchronized
    fun history(): List<PanelSnapshot> = history.toList()

    @Scheduled(fixedDelayString = "\${chaos-control.tick-interval-ms:3000}")
    fun tick() {
        val snapshot = PanelSnapshot(
            at = clock.instant(),
            metrics = queries.metrics.mapValues { (_, promql) -> metrics.query(promql) },
            services = services(),
            load = load.status(),
        )
        synchronized(this) {
            history.addLast(snapshot)
            while (history.size > props.historySize) history.removeFirst()
        }
        events.publishEvent(snapshot)
    }

    private fun services(): List<ServiceHealth> {
        val ready = metrics.queryByLabel(queries.deploymentReady, "deployment")
        val desired = metrics.queryByLabel(queries.deploymentDesired, "deployment")
        val deployments = queries.deployments.map { ServiceHealth(it, ready[it]?.toInt(), desired[it]?.toInt()) }
        val kafka = ServiceHealth("kafka", metrics.query(queries.kafkaReady)?.toInt(), metrics.query(queries.kafkaDesired)?.toInt())
        return deployments + kafka
    }
}
