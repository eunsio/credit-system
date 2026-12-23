import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'

vi.mock('@/api/user', () => ({
  login: vi.fn(),
  getUserInfo: vi.fn(),
}))

import { login as loginApi, getUserInfo } from '@/api/user'
import { useUserStore } from '@/stores/user'

describe('userStore', () => {
  beforeEach(() => {
    localStorage.clear()
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('登录成功后写入 token 与基础用户信息', async () => {
    loginApi.mockResolvedValue({
      data: { token: 'jwt-token', userId: 7, username: '20231035102', nickname: '小尤', role: 'STUDENT' },
    })

    const store = useUserStore()
    const basic = await store.login('20231035102', '123456')

    expect(store.token).toBe('jwt-token')
    expect(localStorage.getItem('token')).toBe('jwt-token')
    expect(basic).toEqual({ id: 7, username: '20231035102', nickname: '小尤', role: 'STUDENT' })
    expect(JSON.parse(localStorage.getItem('userInfo'))).toEqual(basic)
  })

  it('响应缺少 token 时抛错且不污染本地存储', async () => {
    loginApi.mockResolvedValue({ data: { userId: 7, role: 'STUDENT' } })

    const store = useUserStore()
    await expect(store.login('u', 'p')).rejects.toThrow('登录响应缺少 token')
    expect(store.token).toBe('')
    expect(localStorage.getItem('token')).toBeNull()
  })

  it('nickname 为空时回退为空字符串', async () => {
    loginApi.mockResolvedValue({
      data: { token: 't', userId: 2, username: 'admin', role: 'ADMIN' },
    })

    const store = useUserStore()
    const basic = await store.login('admin', '123456')
    expect(basic.nickname).toBe('')
  })

  it('fetchUserInfo 更新用户信息并持久化', async () => {
    getUserInfo.mockResolvedValue({ data: { id: 7, nickname: '新昵称', avatar: '/uploads/a.png' } })

    const store = useUserStore()
    const info = await store.fetchUserInfo(7)

    expect(getUserInfo).toHaveBeenCalledWith(7)
    expect(store.userInfo).toEqual(info)
    expect(JSON.parse(localStorage.getItem('userInfo')).nickname).toBe('新昵称')
  })

  it('logout 清空状态与本地存储', () => {
    localStorage.setItem('token', 't')
    localStorage.setItem('userInfo', '{"id":1}')
    setActivePinia(createPinia())
    const store = useUserStore()

    store.logout()

    expect(store.token).toBe('')
    expect(store.userInfo).toBeNull()
    expect(localStorage.getItem('token')).toBeNull()
    expect(localStorage.getItem('userInfo')).toBeNull()
  })
})
