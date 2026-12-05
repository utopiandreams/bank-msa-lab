package lab.bank.chaoscontrol.api

import lab.bank.chaoscontrol.application.ExperimentService
import lab.bank.chaoscontrol.application.PanelService
import lab.bank.chaoscontrol.application.PanelSnapshot
import lab.bank.chaoscontrol.application.ServiceHealth
import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 패널 화면으로 가는 통로 (SSE, 2026-12-05). 브라우저가 GET /stream 연결을 열어 두면
 *   연결 직후: "history" 한 번 (지난 10분 장면, 차트 채우기)
 *   그 뒤 3초마다: "snapshot" (지표 + 파드 상태 + 지금 실험들)
 * SSE를 고른 이유: 서버 → 화면 한 방향이면 충분하고(버튼은 따로 POST), 그냥 HTTP라 Ingress·프록시를 그대로 지나며 끊기면 브라우저가 알아서 다시 붙는다.
 * WebSocket은 양방향이 필요할 때. 3초 폴링도 되지만 화면이 여러 개면 매번 전체를 다시 묻는다
 */
@RestController
class PanelStreamController(
    private val panel: PanelService,
    private val experiments: ExperimentService,
) {
    private val emitters = CopyOnWriteArrayList<SseEmitter>()

    @GetMapping("/stream", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun stream(): SseEmitter {
        val emitter = SseEmitter(0L)   // 0 = 시간 제한 없음. 3초마다 보내므로 중간 프록시가 "놀고 있는 연결"로 끊지 않는다
        emitter.onCompletion { emitters.remove(emitter) }
        emitter.onTimeout { emitters.remove(emitter) }
        emitter.onError { emitters.remove(emitter) }
        val history = PanelHistoryEvent(panel.history().map { it.toResponse() })
        if (send(emitter, "history", history)) emitters += emitter   // history를 먼저 보내고 나서 방송 대상에 넣는다 (순서 보장)
        return emitter
    }

    /** PanelService가 장면을 만들 때마다 (스케줄러 스레드). 끊긴 화면은 보내다 실패하면 뺀다 */
    @EventListener
    fun onSnapshot(snapshot: PanelSnapshot) {
        if (emitters.isEmpty()) return
        val event = PanelEvent(
            at = snapshot.at,
            metrics = snapshot.metrics,
            services = snapshot.services.map { it.toResponse() },
            load = snapshot.load,
            experiments = experiments.all().take(RECENT_EXPERIMENTS).map { it.toResponse() },
        )
        emitters.forEach { if (!send(it, "snapshot", event)) emitters.remove(it) }
    }

    private fun send(emitter: SseEmitter, name: String, data: Any): Boolean = try {
        emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON))
        true
    } catch (e: Exception) {
        log.debug("패널 연결 끊김: {}", e.message)
        emitter.completeWithError(e)
        false
    }

    private fun PanelSnapshot.toResponse() = PanelSnapshotResponse(at, metrics, services.map { it.toResponse() }, load)
    private fun ServiceHealth.toResponse() = ServiceResponse(name, ready, desired)

    companion object {
        private val log = LoggerFactory.getLogger(PanelStreamController::class.java)
        private const val RECENT_EXPERIMENTS = 20
    }
}
