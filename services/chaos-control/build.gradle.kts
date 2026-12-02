plugins {
	id("bank-msa-lab")
	kotlin("jvm") version "2.3.21"
	kotlin("plugin.spring") version "2.3.21"
	id("org.springframework.boot") version "4.1.2"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "lab.bank"
version = "0.0.1-SNAPSHOT"

// 장애 실험 지휘 (ADR-0007): 버튼 하나 = Chaos Mesh 주문서 생성 → 해제 → Prometheus로 회복 확인.
// DB 없음 (실험 기록은 메모리). 테스트 코드 없음 (개발자 결정: 클러스터에서 실제로 돌려 확인)
dependencies {
	implementation(libs.fabric8.kubernetes.client)   // 2026-12-03 승인. 쿠버네티스 API 서버 호출 (파드 안 ServiceAccount · 맥북 kubeconfig 자동)
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	runtimeOnly("io.micrometer:micrometer-registry-prometheus")
	implementation("org.jetbrains.kotlin:kotlin-reflect")
	implementation("tools.jackson.module:jackson-module-kotlin")
}

kotlin {
	compilerOptions {
		freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
	}
}
