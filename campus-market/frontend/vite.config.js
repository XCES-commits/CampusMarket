import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

// Vite 配置（B 负责）：
//  - 开发服务器固定 127.0.0.1:5173（strictPort：端口被占直接报错，避免悄悄换端口后代理还对不上）
//  - /api 开头的请求统一代理到后端，前端代码里只写 /api/xxx，不写死后端地址
//  - 后端地址默认 http://127.0.0.1:8080（A 的本地后端）；可在 frontend/.env.local 里用
//    VITE_PROXY_TARGET 覆盖（例如后端跑在别的机器/端口）
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const target = env.VITE_PROXY_TARGET || 'http://127.0.0.1:8080'
  return {
    plugins: [vue()],
    server: {
      host: '127.0.0.1',
      port: 5173,
      strictPort: true,
      proxy: {
        '/api': {
          target,
          changeOrigin: true
        }
      }
    }
  }
})
