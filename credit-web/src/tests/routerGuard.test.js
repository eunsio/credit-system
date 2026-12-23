import { beforeEach, describe, expect, it, vi } from 'vitest'
import { authGuard, getHomePathByRole } from '@/router'

/** 执行守卫并返回 next 收到的参数 */
function runGuard(to) {
  const next = vi.fn()
  authGuard(to, { path: '/previous' }, next)
  return next.mock.calls[0]?.[0]
}

describe('路由守卫 authGuard', () => {
  beforeEach(() => {
    localStorage.clear()
  })

  it('未登录访问受保护页面跳转登录页', () => {
    expect(runGuard({ path: '/dashboard', meta: {} })).toBe('/login')
  })

  it('前往 /login 且未登录时直接放行', () => {
    expect(runGuard({ path: '/login', meta: {} })).toBeUndefined()
  })

  it('已登录访问 /login 时按角色跳首页（学生 -> 我的获奖）', () => {
    localStorage.setItem('token', 't')
    localStorage.setItem('userInfo', JSON.stringify({ role: 'STUDENT' }))
    expect(runGuard({ path: '/login', meta: {} })).toBe('/my-awards')
  })

  it('管理员访问学生专属页面被重定向到管理首页', () => {
    localStorage.setItem('token', 't')
    localStorage.setItem('userInfo', JSON.stringify({ role: 'ADMIN' }))
    expect(runGuard({ path: '/apply', meta: { roles: ['STUDENT'] } })).toBe('/dashboard')
  })

  it('角色匹配时放行', () => {
    localStorage.setItem('token', 't')
    localStorage.setItem('userInfo', JSON.stringify({ role: 'ADMIN' }))
    expect(runGuard({ path: '/dashboard', meta: { roles: ['ADMIN'] } })).toBeUndefined()
  })

  it('访问根路径时按角色重定向', () => {
    localStorage.setItem('token', 't')
    localStorage.setItem('userInfo', JSON.stringify({ role: 'ADMIN' }))
    expect(runGuard({ path: '/', meta: {} })).toBe('/dashboard')
  })

  it('未知角色默认进入比赛信息页', () => {
    localStorage.setItem('token', 't')
    localStorage.setItem('userInfo', JSON.stringify({ role: 'INSTRUCTOR' }))
    expect(getHomePathByRole()).toBe('/competitions')
  })
})
