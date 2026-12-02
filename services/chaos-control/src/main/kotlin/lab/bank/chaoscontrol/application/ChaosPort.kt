package lab.bank.chaoscontrol.application

import lab.bank.chaoscontrol.domain.ChaosKind
import lab.bank.chaoscontrol.domain.ChaosOrder
import java.time.Duration

/** 장애 주문서를 넣고·보고·지우는 곳 (구현: infrastructure/kubernetes/ChaosMeshAdapter, 쿠버네티스 API 서버) */
interface ChaosPort {
    fun create(name: String, order: ChaosOrder, duration: Duration)

    /** null = 주문서가 없음 */
    fun status(name: String, kind: ChaosKind): ChaosStatus?

    fun delete(name: String, kind: ChaosKind)
}
