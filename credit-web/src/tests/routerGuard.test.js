import { beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('@/api/user', () => ({
  getCurrentUser: vi.fn(),
}))

import { getCurrentUser } from '@/api/user'
import { authGuard, getHomePath, getHomePathByRole } from '@/router'

/** 执行异步守卫并返回 next 收到的第一个参数 */
async function runGuard(to, currentUser) {
  if (currentUser instanceof Error) {
    getCurrentUser.mockRejectedValue(currentUser)
  } else if (currentUser) {
    getCurrentUser.mockResolvedValue({ data: currentUser })
  } else {
    getCurrentUser.mockRejectedValue(new Error('no session'))
  }
  const next = vi.fn()
  await authGuard(to, { path: '/previous' }, next)
  return next.mock.calls[0]?.[0]
}

describe('路由守卫 authGuard', () => {
  beforeEach(() => {
    localStorage.clear()
    getCurrentUser.mockReset()
  })

  it('未登录访问受保护页面跳转登录页，不请求服务端', async () => {
    expect(await runGuard({ path: '/dashboard', meta: {} }, null)).toBe('/login')
    expect(getCurrentUser).not.toHaveBeenCalled()
  })

  it('前往 /login 且未登录时直接放行', async () => {
    expect(await runGuard({ path: '/login', meta: {} }, null)).toBeUndefined()
    expect(getCurrentUser).not.toHaveBeenCalled()
  })

  it('已登录访问 /login 时以服务端角色为准跳首页', async () => {
    localStorage.setItem('token', 't')
    localStorage.setItem('userInfo', JSON.stringify({ role: 'ADMIN' }))
    // 本地缓存被篡改为 ADMIN，但服务端返回 STUDENT
    expect(await runGuard({ path: '/login', meta: {} }, { id: 2, role: 'STUDENT', username: 's' })).toBe('/my-awards')
    expect(JSON.parse(localStorage.getItem('userInfo')).role).toBe('STUDENT')
  })

  it('已登录访问 /login 但会话已失效时清除本地缓存并放行', async () => {
    localStorage.setItem('token', 't')
    expect(await runGuard({ path: '/login', meta: {} }, new Error('401'))).toBeUndefined()
    expect(localStorage.getItem('token')).toBeNull()
  })

  it('网关已重定向到 / 时按服务端角色跳首页', async () => {
    localStorage.setItem('token', 't')
    localStorage.setItem('userInfo', JSON.stringify({ role: 'ADMIN' }))
    expect(await runGuard({ path: '/', meta: {} }, { id: 2, role: 'STUDENT' })).toBe('/my-awards')
  })

  it('本地缓存伪造管理员角色也无法进入管理页面', async () => {
    localStorage.setItem('token', 't')
    localStorage.setItem('userInfo', JSON.stringify({ role: 'ADMIN' }))
    expect(await runGuard({ path: '/dashboard', meta: { roles: ['ADMIN'] } }, { id: 2, role: 'STUDENT' })).toBe('/my-awards')
  })

  it('角色不匹配时重定向到服务端角色首页', async () => {
    localStorage.setItem('token', 't')
    localStorage.setItem('userInfo', JSON.stringify({ role: 'ADMIN' }))
    expect(await runGuard({ path: '/apply', meta: { roles: ['STUDENT'] } }, { id: 1, role: 'ADMIN' })).toBe('/dashboard')
  })

  it('角色匹配时放行并回写完整用户信息', async () => {
    localStorage.setItem('token', 't')
    localStorage.setItem('userInfo', JSON.stringify({ role: 'ADMIN' }))
    const to = { path: '/dashboard', meta: { roles: ['ADMIN'] } }
    expect(await runGuard(to, { id: 1, username: 'admin', role: 'ADMIN', nickname: '系统管理员' })).toBeUndefined()
    const cached = JSON.parse(localStorage.getItem('userInfo'))
    expect(cached).toMatchObject({ id: 1, username: 'admin', role: 'ADMIN', nickname: '系统管理员' })
  })

  it('服务端校验失败时跳转登录页并清理状态', async () => {
    localStorage.setItem('token', 't')
    expect(await runGuard({ path: '/dashboard', meta: { roles: ['ADMIN'] } }, new Error('500'))).toBe('/login')
    expect(localStorage.getItem('token')).toBeNull()
    expect(localStorage.getItem('userInfo')).toBeNull()
  })

  it('普通页面不触发服务端校验，直接放行', async () => {
    localStorage.setItem('token', 't')
    expect(await runGuard({ path: '/competitions', meta: {} }, null)).toBeUndefined()
    expect(getCurrentUser).not.toHaveBeenCalled()
  })

  it('getHomePath 按角色返回首页', () => {
    expect(getHomePath('ADMIN')).toBe('/dashboard')
    expect(getHomePath('STUDENT')).toBe('/my-awards')
    expect(getHomePath('INSTRUCTOR')).toBe('/competitions')
    expect(getHomePath(undefined)).toBe('/competitions')
  })

  it('getHomePathByRole 兼容旧调用', () => {
    localStorage.setItem('userInfo', JSON.stringify({ role: 'INSTRUCTOR' }))
    expect(getHomePathByRole()).toBe('/competitions')
  })
})
