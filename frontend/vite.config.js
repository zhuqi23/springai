import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 前端请求统一走 /api 前缀，由 dev server 代理到后端，规避跨域
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:9090',
        changeOrigin: true
      }
    }
  }
})
