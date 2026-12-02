package lab.bank.chaoscontrol.infrastructure.kubernetes

import io.fabric8.kubernetes.api.model.GenericKubernetesResource
import io.fabric8.kubernetes.api.model.ObjectMetaBuilder
import io.fabric8.kubernetes.client.KubernetesClient
import io.fabric8.kubernetes.client.dsl.base.ResourceDefinitionContext
import lab.bank.chaoscontrol.application.ChaosControlProperties
import lab.bank.chaoscontrol.application.ChaosPort
import lab.bank.chaoscontrol.application.ChaosStatus
import lab.bank.chaoscontrol.domain.ChaosKind
import lab.bank.chaoscontrol.domain.ChaosOrder
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.Instant

/**
 * Chaos Mesh 주문서를 쿠버네티스 API 서버에 넣고·읽고·지운다. Chaos Mesh에 직접 요청하지 않는다:
 * 문서를 만들면 Chaos Mesh 컨트롤러가 지켜보다가 장애를 건다 (오퍼레이터 패턴). kubectl apply와 같은 요청이다
 *   POST /apis/chaos-mesh.org/v1alpha1/namespaces/bank/podchaos
 * Chaos Mesh 타입 클래스 없이 GenericKubernetesResource(문서 = 맵)로 다룬다 (ADR-0007 결정 5)
 */
@Component
class ChaosMeshAdapter(
    private val client: KubernetesClient,
    private val props: ChaosControlProperties,
) : ChaosPort {

    override fun create(name: String, order: ChaosOrder, duration: Duration) {
        val document = GenericKubernetesResource().apply {
            apiVersion = "$GROUP/$VERSION"
            kind = order.kind.kind
            metadata = ObjectMetaBuilder()
                .withName(name)
                .addToLabels("app.kubernetes.io/managed-by", "chaos-control")   // 누가 만든 장애인지 (kubectl get podchaos -l ...)
                .build()
            // duration을 주문서에 적는다: chaos-control이 죽어도 Chaos Mesh가 이 시간 뒤에 푼다 (ADR-0007 결정 2)
            setAdditionalProperty("spec", order.spec + ("duration" to "${duration.seconds}s"))
        }
        resources(order.kind).resource(document).create()
    }

    /**
     * Chaos Mesh가 주문서 status에 남기는 기록:
     *   status.experiment.containerRecords[].events[] = {operation: Apply|Recover, type: Succeeded|Failed, timestamp}
     * (2026-12-02 첫 실험에서 확인: Apply 16:45:18 → Recover 16:46:18)
     */
    override fun status(name: String, kind: ChaosKind): ChaosStatus? {
        val document = resources(kind).withName(name).get() ?: return null
        val records = (((document.additionalProperties["status"] as? Map<*, *>)
            ?.get("experiment") as? Map<*, *>)
            ?.get("containerRecords") as? List<*>).orEmpty()
        val succeeded = records
            .flatMap { ((it as? Map<*, *>)?.get("events") as? List<*>).orEmpty() }
            .mapNotNull { it as? Map<*, *> }
            .filter { it["type"] == "Succeeded" }
        fun last(operation: String): Instant? = succeeded
            .filter { it["operation"] == operation }
            .mapNotNull { (it["timestamp"] as? String)?.let(Instant::parse) }
            .maxOrNull()
        return ChaosStatus(injectedAt = last("Apply"), recoveredAt = last("Recover"))
    }

    override fun delete(name: String, kind: ChaosKind) {
        resources(kind).withName(name).delete()
    }

    private fun resources(kind: ChaosKind) =
        client.genericKubernetesResources(context(kind)).inNamespace(props.namespace)

    private fun context(kind: ChaosKind): ResourceDefinitionContext =
        ResourceDefinitionContext.Builder()
            .withGroup(GROUP)
            .withVersion(VERSION)
            .withKind(kind.kind)
            .withPlural(kind.plural)
            .withNamespaced(true)
            .build()

    companion object {
        private const val GROUP = "chaos-mesh.org"
        private const val VERSION = "v1alpha1"
    }
}
