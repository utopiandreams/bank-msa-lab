package lab.bank.chaoscontrol.application

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

// application.yaml chaos-control.* (값의 뜻은 거기 주석)
@ConfigurationProperties("chaos-control")
data class ChaosControlProperties(
    val namespace: String = "bank",
    val prometheusUrl: String = "http://kps-prometheus.monitoring:9090",
    val tickIntervalMs: Long = 3000,
    val injectTimeout: Duration = Duration.ofSeconds(30),
    val releaseGrace: Duration = Duration.ofSeconds(60),
    val historySize: Int = 200,
    val loadAgentUrl: String = "http://172.30.1.202:6566",
)
