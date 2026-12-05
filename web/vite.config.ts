import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

// 개발 서버: 화면은 /api/* 로만 부르고, 여기서 chaos-control로 넘긴다 (클러스터에서는 nginx가 같은 일을 한다)
//   맥북에서 chaos-control을 띄웠으면 기본값(18091), port-forward면 CHAOS_CONTROL_URL=http://localhost:18090
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5180,   // 5173(기본)은 다른 개발 서버와 겹치기 쉬워서
    strictPort: true,
    proxy: {
      '/api': {
        target: process.env.CHAOS_CONTROL_URL ?? 'http://localhost:18091',
        rewrite: (path) => path.replace(/^\/api/, ''),
      },
    },
  },
})
