#!/bin/bash
# 평소 트래픽 조종 (2026-11-26, 2026-12-05부터 노트북 bank-cp3 원격 조종). Raycast "Bank Traffic"이 이걸 부른다 (infra/scripts/raycast/bank-traffic.sh)
#
#   steadyctl.sh normal        켜기 / 평상시로 (시간대별 0.2~1.5건/초)
#   steadyctl.sh 1 | 2 | 3     단계 올리기: 30 / 150 / 800건/초, 60 / 30 / 10분 뒤 자동으로 평상시 (steady.js 머리 주석)
#   steadyctl.sh stop          끄기 (노트북 systemd 서비스 정지)
#   steadyctl.sh status        상태 한 줄
#
# 실행기는 노트북에서 systemd로 돈다 (cp3/install.sh). 단계는 노트북의 조종 에이전트(:6566)에 HTTP로 바꾼다 — 패널(chaos-control)도 같은 에이전트를 부른다.
# 켜기·끄기만 SSH로 systemctl (에이전트는 단계만 다룬다)
set -u
HERE="$(cd "$(dirname "$0")" && pwd)"
source "$HERE/../../infra/scripts/lab.env"   # WITNESS_HOST, WITNESS_IP, SSH_OPTS
AGENT="http://$WITNESS_IP:6566"

service() { ssh "${SSH_OPTS[@]}" "$WITNESS_HOST" "sudo systemctl $1 bank-steady"; }
active() { ssh "${SSH_OPTS[@]}" "$WITNESS_HOST" "systemctl is-active -q bank-steady"; }

status() {
  if ! active; then echo "⚪ 꺼짐 (노트북 bank-cp3)"; return; fi
  curl -fsS -m 5 "$AGENT/level" | python3 -c '
import json, sys, time
s = json.load(sys.stdin)
until, rate, label = s["until"], s["perSecond"], s["label"]
left = " · 약 %d분 뒤 평상시" % ((until - time.time()) // 60) if until else ""
per = " (%s건/초)" % rate if rate else ""
print("🟢 켜짐 (노트북 bank-cp3) · " + label + per + left)' || echo "⚠️ 실행기는 켜져 있는데 조종 에이전트가 응답 없음 ($AGENT)"
}

case "${1:-status}" in
  normal|start|1|2|3)
    level=${1/start/normal}
    active || service start
    curl -fsS -m 5 -X PUT "$AGENT/level" -H 'Content-Type: application/json' -d "{\"level\":\"$level\"}" >/dev/null || { echo "❌ 단계 변경 실패 ($AGENT)"; exit 1; }
    status ;;
  stop)
    service stop && echo "⚪ 꺼짐" ;;
  status) status ;;
  *) echo "사용법: steadyctl.sh normal | 1 | 2 | 3 | stop | status"; exit 1 ;;
esac
