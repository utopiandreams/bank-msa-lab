package lab.bank.chaoscontrol.application

/** 부하 단계 조종 (구현: infrastructure/loadagent/LoadAgentAdapter → 노트북 steady-agent.py). 모르면 null */
interface LoadPort {
    fun status(): LoadStatus?

    /** 단계 바꾸기. 실패하면 예외 (버튼을 누른 사람에게 바로 보여야 해서) */
    fun change(level: String): LoadStatus
}
