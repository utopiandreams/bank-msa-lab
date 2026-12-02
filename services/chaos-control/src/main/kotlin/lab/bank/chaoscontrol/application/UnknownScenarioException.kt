package lab.bank.chaoscontrol.application

class UnknownScenarioException(name: String) : RuntimeException("없는 시나리오: $name")
