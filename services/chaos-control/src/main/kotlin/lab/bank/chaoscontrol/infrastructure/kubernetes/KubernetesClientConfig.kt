package lab.bank.chaoscontrol.infrastructure.kubernetes

import io.fabric8.kubernetes.client.Config
import io.fabric8.kubernetes.client.KubernetesClient
import io.fabric8.kubernetes.client.KubernetesClientBuilder
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * 쿠버네티스 API 서버 클라이언트 (fabric8, ADR-0007 결정 5).
 * Config.autoConfigure: 파드 안이면 ServiceAccount 토큰·클러스터 CA(/var/run/secrets/kubernetes.io/serviceaccount)를,
 * 맥북이면 ~/.kube/config를 알아서 쓴다 → 같은 코드로 로컬 실행·클러스터 배포 둘 다
 */
@Configuration
class KubernetesClientConfig {

    @Bean(destroyMethod = "close")
    fun kubernetesClient(): KubernetesClient {
        val config = Config.autoConfigure(null).apply {
            // 외부 호출엔 반드시 타임아웃 (CLAUDE.md 7장). 기본값(10초)이면 API 서버가 멈출 때 스케줄러가 10초씩 묶인다
            connectionTimeout = 3_000
            requestTimeout = 5_000
        }
        return KubernetesClientBuilder().withConfig(config).build()
    }
}
