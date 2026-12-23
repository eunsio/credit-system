import { defineConfig, mergeConfig } from 'vitest/config'
import viteConfig from './vite.config'

export default mergeConfig(
  viteConfig,
  defineConfig({
    test: {
      environment: 'jsdom',
      globals: false,
      css: true,
      server: {
        deps: {
          // element-plus 组件内部会引入 .css，需要交给 Vite 处理
          inline: ['element-plus'],
        },
      },
      setupFiles: ['./src/tests/setup.js'],
      include: ['src/**/*.test.js'],
      coverage: {
        provider: 'v8',
        reporter: ['text', 'html', 'text-summary'],
        reportsDirectory: './coverage',
        // 当前门禁聚焦已具备单测的核心逻辑模块；其余页面组件后续按需补齐后加入 include
        include: [
          'src/api/**/*.js',
          'src/stores/**/*.js',
          'src/router/**/*.js',
          'src/views/user/Security.vue',
          'src/views/NotFound.vue',
          'src/views/apply/ApplyManage.vue',
          'src/views/competition/CompetitionList.vue',
        ],
        exclude: ['src/**/*.test.js', 'src/tests/**'],
        // 覆盖率门槛（当前基线：Stmts/Lines 89%、Branches 83%、Functions 55%，留出余量防回退）
        thresholds: {
          statements: 80,
          branches: 75,
          functions: 50,
          lines: 80,
        },
      },
    },
  })
)
