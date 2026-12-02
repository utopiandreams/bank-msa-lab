package lab.bank.chaoscontrol

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication
@EnableScheduling            // ExperimentService.tick: 진행 중인 실험을 3초마다 한 단계씩
@ConfigurationPropertiesScan
class ChaosControlApplication

fun main(args: Array<String>) {
    runApplication<ChaosControlApplication>(*args)
}
