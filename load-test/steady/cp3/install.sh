#!/usr/bin/env bash
# 평소 트래픽을 집 노트북 bank-cp3로 옮겨 설치한다 (2026-12-05). 맥북에서 실행, 다시 실행해도 된다 (파일 갱신 + 재시작)
#   ./load-test/steady/cp3/install.sh
# 하는 일: k6 설치(처음만) → /opt/bank-steady에 실행기·스크립트·계좌 복사 → systemd 서비스 2개(실행기, 조종 에이전트) 켜기
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
source "$HERE/../../../infra/scripts/lab.env"   # WITNESS_HOST
ACCOUNTS="$HERE/../../data/steady-accounts.json"
[ -f "$ACCOUNTS" ] || { echo "❌ 계좌 없음: ./load-test/steady/seed.sh 먼저"; exit 1; }

echo "▶ k6 설치 확인"
# apt 저장소는 키 서버(gpg dirmngr)가 노트북에서 막혀서 GitHub 릴리스 바이너리를 /usr/local/bin에 둔다
ssh "${SSH_OPTS[@]}" "$WITNESS_HOST" 'set -e; command -v k6 >/dev/null || {
  v=$(curl -fsSL https://api.github.com/repos/grafana/k6/releases/latest | grep -oE "\"tag_name\": *\"v[^\"]+" | grep -oE "v[0-9.]+")
  curl -fsSL "https://github.com/grafana/k6/releases/download/$v/k6-$v-linux-amd64.tar.gz" | sudo tar -xz -C /usr/local/bin --strip-components=1 "k6-$v-linux-amd64/k6"; }
  k6 version'

echo "▶ 파일 복사 → /opt/bank-steady"
tmp=$(ssh "${SSH_OPTS[@]}" "$WITNESS_HOST" mktemp -d)
scp -q "${SSH_OPTS[@]}" "$HERE/../run-local.sh" "$HERE/../steady.js" "$ACCOUNTS" "$HERE/../../../infra/scripts/lab.env" \
  "$HERE/steady-agent.py" "$HERE/bank-steady.service" "$HERE/bank-steady-agent.service" "$WITNESS_HOST:$tmp/"
ssh "${SSH_OPTS[@]}" "$WITNESS_HOST" "set -e
  sudo mkdir -p /opt/bank-steady
  sudo install -m 0755 -o ubuntu $tmp/run-local.sh $tmp/steady-agent.py /opt/bank-steady/
  sudo install -m 0644 -o ubuntu $tmp/steady.js $tmp/steady-accounts.json $tmp/lab.env /opt/bank-steady/
  sudo install -m 0644 $tmp/bank-steady.service $tmp/bank-steady-agent.service /etc/systemd/system/
  rm -rf $tmp
  sudo systemctl daemon-reload
  sudo systemctl enable -q bank-steady bank-steady-agent
  sudo systemctl restart bank-steady bank-steady-agent
  sleep 2; systemctl is-active bank-steady bank-steady-agent"
echo "✅ 설치 끝. 상태: ./load-test/steady/steadyctl.sh status"
