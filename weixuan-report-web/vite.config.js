import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const apiTarget = env.VITE_API_TARGET || 'http://localhost:18080'

  return {
    // 嵌入宿主项目时，静态资源统一挂在 /weixuan-report/ 下
    base: env.VITE_WEIXUAN_BASE || '/',
    plugins: [vue()],
    server: {
      // 监听 IPv4 回环，避免外部代理访问 127.0.0.1:5173 时因仅监听 [::1] 而连接被拒
      host: '127.0.0.1',
      port: 5173,
      // 开发环境代理：/api 转发到 Spring Boot 后端，解决跨域
      proxy: {
        '/api': {
          target: apiTarget,
          changeOrigin: true
        }
      }
    },
    build: {
      outDir: 'dist',
      assetsDir: 'assets'
    }
  }
})
