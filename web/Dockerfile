# 패널 이미지: Node로 빌드 → nginx(비root)로 정적 파일 + /api 프록시 (web/nginx.conf)
# CI(.github/workflows/web.yaml)가 amd64로 빌드한다. 빌드 단계는 BUILDPLATFORM(러너 자신)에서 돌려 에뮬레이션 없이 빠르게,
# 결과물(HTML·JS)은 CPU와 무관하니 마지막 nginx 단계만 amd64면 된다
FROM --platform=$BUILDPLATFORM node:24-alpine AS build
WORKDIR /app
RUN npm install -g pnpm@10 --silent
# 의존성 층을 먼저: 코드만 바뀌면 이 층은 캐시를 쓴다
COPY package.json pnpm-lock.yaml ./
RUN pnpm install --frozen-lockfile
COPY . .
RUN pnpm build

FROM nginxinc/nginx-unprivileged:stable-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
