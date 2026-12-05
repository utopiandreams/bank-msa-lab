#!/usr/bin/env python3
"""평소 트래픽 조종 에이전트 (2026-12-05). 집 노트북 bank-cp3에서 systemd로 돈다 (load-test/steady/cp3/README.md).

실행기(run-local.sh)는 ~/.bank-lab/steady/level 파일을 보고 단계를 정한다. 이 에이전트는 그 파일을 HTTP로 읽고 쓸 뿐이다:
  GET /level                    → 지금 단계
  PUT /level {"level": "2"}     → 단계 바꾸기 (normal | 1 | 2 | 3). 지금 도는 k6를 끊어 새 단계로 바로 다시 돌게 한다
부르는 쪽: chaos-control (패널 "부하" 버튼), steadyctl.sh (맥북 터미널·Raycast)

인증 없음: 집 LAN + Tailscale 안에서만 열린다 (패널과 같은 범위). 받는 값은 단계 이름 4개뿐이라 명령 주입 여지가 없다
표준 라이브러리만 쓴다 (노트북에 설치할 게 없게)
"""
import json
import os
import subprocess
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

STATE = os.path.expanduser("~/.bank-lab/steady")
LEVEL_FILE = os.path.join(STATE, "level")
PORT = int(os.environ.get("STEADY_AGENT_PORT", "6566"))

# 단계 → (초당 건수, 유지 분, 설명). steady.js 머리 주석·run-local.sh minutes_of와 같은 값
LEVELS = {
    "normal": (None, 0, "평상시 (시간대별 0.2~1.5건/초)"),
    "1": (30, 60, "1단계 바쁜 날"),
    "2": (150, 30, "2단계 꺾이기 직전"),
    "3": (800, 10, "3단계 붕괴 (파드가 죽을 수 있음)"),
}


def k6_running():
    return subprocess.run(["pgrep", "-f", "k6 run --quiet"], capture_output=True).returncode == 0


def read_level():
    try:
        with open(LEVEL_FILE) as f:
            level, since = f.read().split()[:2]
        since = int(since)
    except (OSError, ValueError):
        level, since = "normal", 0
    if level not in LEVELS:
        level = "normal"
    per_second, minutes, label = LEVELS[level]
    until = since + minutes * 60 if minutes else None
    if until is not None and until <= time.time():   # 시간이 끝났으면 실행기가 곧 평상시로 되돌린다
        level, until = "normal", None
        per_second, _, label = LEVELS["normal"]
    return {"level": level, "label": label, "perSecond": per_second, "since": since, "until": until, "running": k6_running()}


def write_level(level):
    os.makedirs(STATE, exist_ok=True)
    with open(LEVEL_FILE, "w") as f:
        f.write(f"{level} {int(time.time())}\n")
    subprocess.run(["pkill", "-f", "k6 run --quiet"], capture_output=True)   # 실행기가 새 단계로 바로 다시 돈다


class Handler(BaseHTTPRequestHandler):
    def _send(self, code, body):
        data = json.dumps(body, ensure_ascii=False).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def _body(self):
        # Java HttpClient(chaos-control)는 길이 대신 chunked로 보낸다 → 둘 다 읽는다. 1KB 넘으면 자른다
        if self.headers.get("Transfer-Encoding", "").lower() == "chunked":
            data = b""
            while len(data) <= 1024:
                size = int(self.rfile.readline().split(b";")[0].strip() or b"0", 16)
                if size == 0:
                    self.rfile.readline()
                    break
                data += self.rfile.read(size)
                self.rfile.readline()
            return data
        return self.rfile.read(min(int(self.headers.get("Content-Length", "0")), 1024))

    def do_GET(self):
        if self.path == "/level":
            self._send(200, read_level())
        elif self.path == "/healthz":
            self._send(200, {"ok": True})
        else:
            self._send(404, {"message": "없는 경로"})

    def do_PUT(self):
        if self.path != "/level":
            return self._send(404, {"message": "없는 경로"})
        try:
            level = str(json.loads(self._body() or b"{}").get("level"))
        except (ValueError, AttributeError):
            return self._send(400, {"message": "본문은 {\"level\": \"normal|1|2|3\"}"})
        if level not in LEVELS:
            return self._send(400, {"message": f"알 수 없는 단계: {level} (normal | 1 | 2 | 3)"})
        write_level(level)
        self.log_message("단계 변경 → %s", level)
        self._send(200, read_level())

    def log_message(self, fmt, *args):   # journalctl로 본다
        print(f"{self.address_string()} {fmt % args}", flush=True)


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
