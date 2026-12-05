# 장애 주입 (Chaos Mesh · chaos-control) 공부 자료

> 12주 차 (2026-12-02 시작). 형식: 💡 핵심 / 🎤 면접 꼬리 질문 / 📎 정답지 / 🔬 직접 본 것.

## ⭐ 1. Chaos Mesh는 뭔가

- 💡 쿠버네티스 안에서 **일부러 장애를 내 주는 도구**. 장애를 YAML 한 장(주문서)으로 선언한다: `PodChaos`(파드 죽이기·고장), `NetworkChaos`(지연·손실·분할) 등. 정한 시간(`duration`)이 지나거나 주문서를 지우면 원래대로 되돌린다
  - 손으로 `kubectl delete pod` 하는 것과의 차이: **장애 종류·대상·시간을 선언으로 반복 가능**하게 한다. Netflix Chaos Monkey 계열
  - `pod-kill`: 파드를 지움 → Deployment가 새 파드를 띄워 몇 초 만에 회복 (파드 수가 줄었다 는다)
  - `pod-failure`: 파드는 두고 컨테이너를 아무것도 안 하는 pause 이미지로 바꿔치기 → duration 동안 "죽은 채 남음" (파드 수 그대로, Ready 0/1). 쌓였다 따라잡는 장면을 길게 보려면 이쪽
  - 우리 클러스터는 `chaos-mesh.org/inject: enabled` 어노테이션 붙은 `bank` 네임스페이스에만 걸린다
- 🎤 카오스 엔지니어링은 왜 하나요? (장애는 반드시 온다 → 통제된 조건에서 먼저 겪고 회복을 측정) / 운영 환경에서도 하나요? (폭발 반경을 좁혀서: 대상·비율·시간 제한) / pod-kill과 pod-failure 차이?
- 📎 `deploy/chaos/notification-pod-failure.yaml`, `deploy/argocd/apps/chaos-mesh.yaml`
- 🔬 (2026-12-02) notification 60초 pod-failure: 랙 0 → 11 (송금은 계속 됨, Kafka가 줄을 세움) → 복구 후 15초 안에 0. "Bank · 서비스 RED" ⑤ 행 "컨슈머 랙"에 작은 산

## ⭐ 2. Chaos Mesh에 요청은 어떻게 보내나 (오퍼레이터 패턴)

- 💡 **Chaos Mesh에 직접 요청하지 않는다.** 쿠버네티스 API 서버에 "PodChaos 문서 한 장 저장해 줘"라고 할 뿐이다. Chaos Mesh 컨트롤러가 그 종류의 문서를 계속 지켜보다가(watch) 새 문서를 보면 실제로 장애를 낸다
  - `kubectl`도 API 서버에 HTTP를 보내는 프로그램일 뿐이다. `kubectl create -f ... -v=8`로 찍어 본 실제 요청 (✅ 확인):
    `POST https://172.30.1.230:6443/apis/chaos-mesh.org/v1alpha1/namespaces/bank/podchaos` + 본문(YAML을 JSON으로)
  - 같은 패턴을 이미 쓰고 있다: CloudNativePG(`Cluster` → PostgreSQL), Strimzi(`Kafka` → 브로커), k6-operator(`TestRun` → 부하 파드). "원하는 상태를 문서로 적으면, 지켜보던 프로그램이 그렇게 만든다"
  - 그래서 chaos-control이 하는 일 = API 서버에 HTTP 요청. 라이브러리(fabric8 등)는 토큰·인증서·watch를 대신 챙겨 줄 뿐
- 🎤 오퍼레이터 패턴이 뭔가요? / CRD란? (쿠버네티스에 새 문서 종류를 등록하는 것) / 선언형과 명령형 차이? (`kubectl apply` vs "지금 이 파드 죽여")
- 📎 `docs/infra/README.md` Chaos Mesh 절

## ⭐ 3. 파드 안 프로그램의 권한: ServiceAccount + RBAC

- 💡 맥북 kubectl은 관리자 인증서라 뭐든 된다. 파드 안 chaos-control은 **파드에 붙은 신분증(ServiceAccount 토큰, `/var/run/secrets/kubernetes.io/serviceaccount/token`)**으로 API 서버에 요청한다. 이 신분증에 "bank 네임스페이스의 PodChaos·NetworkChaos 만들기·조회·지우기만"을 붙이는 것이 RBAC (Role + RoleBinding)
  - 이유: 패널이 뚫려도 DB 삭제·다른 네임스페이스 접근이 안 되게 (최소 권한, 폭발 반경)
- 🎤 Role과 ClusterRole 차이? / 파드가 탈취되면 무엇까지 할 수 있나? / 기본 ServiceAccount 토큰을 마운트하지 않게 하려면? (`automountServiceAccountToken: false`)
- 📎 `deploy/helm/spring-service/templates/rbac.yaml`, `deploy/apps/chaos-control/values.yaml` (rbac.rules). 확인 (2026-12-03): `kubectl auth can-i ... --as=system:serviceaccount:bank:chaos-control` → podchaos 만들기 yes / 파드 지우기 no / Secret 읽기 no / 다른 네임스페이스 no

## ⭐ 4. 패널에 실시간으로 숫자 보내기: SSE

- 💡 **SSE(Server-Sent Events) = 브라우저가 연결 하나를 열어 두면 서버가 계속 한 줄씩 밀어 주는 HTTP.** 응답이 끝나지 않을 뿐 그냥 HTTP라 Ingress·프록시를 그대로 지나고, 끊기면 브라우저(`EventSource`)가 알아서 다시 붙는다
  - 형식은 글자 그대로: `event:snapshot\ndata:{...}\n\n`. curl로도 보인다 (`curl -N .../api/stream`)
  - 우리 구조: chaos-control이 3초마다 Prometheus에 한 번 묻고 → 연결된 화면 전부에 같은 장면을 보냄. 연결 직후엔 지난 10분(history)을 먼저 보내 차트가 비지 않게
  - 버튼(장애 걸기)은 SSE가 아니라 따로 `POST /experiments`. 서버 → 화면 한 방향이면 SSE로 충분
  - 비교: **폴링**(3초마다 GET) — 단순하지만 화면마다 매번 전체를 다시 묻는다 / **WebSocket** — 양방향(채팅·게임)일 때. 별도 프로토콜로 업그레이드해서 프록시 설정이 더 필요
- 🎤 SSE와 WebSocket 차이? / 왜 폴링이 아니라 SSE? / 연결이 끊기면? (EventSource 자동 재연결 + 서버가 history를 다시 줌) / 브라우저 연결 수 제한? (HTTP/1.1은 주소당 6개 → 탭 여러 개면 막힘, HTTP/2면 하나에 여러 스트림)
- ⚠️ 함정: **중간 프록시가 응답을 모아서 보낸다.** nginx 기본값(`proxy_buffering on`)이면 장면이 몰려서 오고, `proxy_read_timeout` 60초면 조용한 연결을 끊는다 → `web/nginx.conf`에서 끔·늘림
- 📎 `services/chaos-control/.../api/PanelStreamController.kt`, `application/PanelService.kt`·`PanelQueries.kt`(무슨 숫자를 어떤 PromQL로), `web/src/useStream.ts`, `web/nginx.conf`
- 🔬 (2026-12-05) 카페에서 Tailscale로 `panel.172.30.1.240.nip.io/api/stream` 9초에 이벤트 4개 (history 1 + snapshot 3). 패널 버튼 첫 실험 회복 26.0초
