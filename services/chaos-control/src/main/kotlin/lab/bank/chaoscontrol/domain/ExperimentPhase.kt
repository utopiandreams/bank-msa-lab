package lab.bank.chaoscontrol.domain

// 실험 단계 (ADR-0007 결정 2). 뒤의 셋이 끝 상태
enum class ExperimentPhase(val label: String, val finished: Boolean) {
    INJECTING("장애 주입 중", false),        // 주문서를 만들었고 Chaos Mesh가 걸었는지 확인 중
    FAULT_ACTIVE("장애 걸림", false),        // duration 동안. 끝나면 Chaos Mesh가 해제
    RECOVERING("회복 확인 중", false),       // 해제됨. 회복 조건을 질의하며 기다림
    RECOVERED("회복", true),                 // 조건 전부 충족. 해제부터 걸린 시간이 실험 수치
    NOT_RECOVERED("회복 실패", true),        // 기다릴 시간 초과. 이것도 실험 결과
    FAILED("실험 실패", true),               // 주문서 생성·주입·해제가 안 됨 (실험 자체가 성립 안 함)
}
