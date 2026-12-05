package lab.bank.chaoscontrol.api

import lab.bank.chaoscontrol.application.LoadPort
import lab.bank.chaoscontrol.application.LoadStatus
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

/**
 * 패널 "부하" 버튼 (2026-12-05): 집 노트북의 평소 트래픽 발생기 단계를 바꾼다.
 *   GET /load               → 지금 단계 (SSE 장면에도 들어 있다)
 *   PUT /load {"level":"2"} → 단계 변경. 1~3단계는 정한 시간(60/30/10분)이 지나면 노트북이 알아서 평상시로
 * 장애 실험과 묶지 않고 따로 둔 이유: "부하만", "장애만", "부하 + 장애"를 버튼 조합으로 비교하려고
 */
@RestController
class LoadController(private val load: LoadPort) {

    @GetMapping("/load")
    fun status(): ResponseEntity<LoadStatus> =
        load.status()?.let { ResponseEntity.ok(it) } ?: ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build()

    @PutMapping("/load")
    fun change(@RequestBody request: ChangeLoadRequest): ResponseEntity<Any> {
        if (request.level !in LEVELS) return ResponseEntity.badRequest().body(ErrorResponse("단계는 normal | 1 | 2 | 3: ${request.level}"))
        return try {
            ResponseEntity.ok(load.change(request.level))
        } catch (e: Exception) {
            ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(ErrorResponse("부하 발생기(노트북 bank-cp3)에 못 닿음: ${e.message}"))
        }
    }

    companion object {
        private val LEVELS = setOf("normal", "1", "2", "3")
    }
}
