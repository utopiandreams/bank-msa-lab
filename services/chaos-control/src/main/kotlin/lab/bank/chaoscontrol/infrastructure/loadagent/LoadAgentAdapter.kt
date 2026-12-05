package lab.bank.chaoscontrol.infrastructure.loadagent

import lab.bank.chaoscontrol.application.ChaosControlProperties
import lab.bank.chaoscontrol.application.LoadPort
import lab.bank.chaoscontrol.application.LoadStatus
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.net.http.HttpClient
import java.time.Duration
import java.time.Instant

/**
 * 노트북 bank-cp3의 평소 트래픽 조종 에이전트 (load-test/steady/cp3/steady-agent.py)를 부른다.
 * 부하를 클러스터 밖 기계에서 보내는 이유: 부하를 주는 쪽이 검사받는 시스템 안에 있으면 노드가 죽을 때 같이 죽고, 고객과 같은 길(Ingress)로 들어오게 (2026-12-05 개발자 결정)
 */
@Component
class LoadAgentAdapter(props: ChaosControlProperties) : LoadPort {

    private val client = RestClient.builder()
        .baseUrl(props.loadAgentUrl)
        .requestFactory(
            JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build())
                .apply { setReadTimeout(Duration.ofSeconds(3)) },
        )
        .build()

    override fun status(): LoadStatus? = try {
        client.get().uri("/level").retrieve().body<AgentLevel>()?.toStatus()
    } catch (e: Exception) {
        log.debug("부하 에이전트 응답 없음: {}", e.message)   // 노트북이 꺼져 있으면 3초마다 찍히므로 debug
        null
    }

    override fun change(level: String): LoadStatus =
        client.put().uri("/level")
            .contentType(MediaType.APPLICATION_JSON)
            .body(mapOf("level" to level))
            .retrieve()
            .body<AgentLevel>()
            ?.toStatus()
            ?: error("부하 에이전트 응답이 비어 있음")

    private data class AgentLevel(val level: String, val label: String, val perSecond: Int?, val until: Long?, val running: Boolean)

    private fun AgentLevel.toStatus() = LoadStatus(level, label, perSecond, until?.let { Instant.ofEpochSecond(it) }, running)

    companion object {
        private val log = LoggerFactory.getLogger(LoadAgentAdapter::class.java)
    }
}
