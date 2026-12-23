import { defineStore } from 'pinia'
import { ref } from 'vue'
import { login as loginApi, getUserInfo } from '@/api/user'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const userInfo = ref(JSON.parse(localStorage.getItem('userInfo') || 'null'))

  /**
   * 登录：后端返回 { token, userId, username, nickname, role }。
   * 修复：旧实现把整个 res.data 对象写入 token，导致后续请求 Authorization 为 [object Object]。
   */
  async function login(username, password) {
    const res = await loginApi(username, password)
    const data = res.data || {}
    if (!data.token) {
      throw new Error('登录响应缺少 token')
    }
    token.value = data.token
    localStorage.setItem('token', data.token)

    // 登录响应已包含基础用户信息，避免再发一次请求
    const basic = {
      id: data.userId,
      username: data.username,
      nickname: data.nickname || '',
      role: data.role,
    }
    userInfo.value = basic
    localStorage.setItem('userInfo', JSON.stringify(basic))
    return basic
  }

  async function fetchUserInfo(userId) {
    const res = await getUserInfo(userId)
    userInfo.value = res.data
    localStorage.setItem('userInfo', JSON.stringify(res.data))
    return res.data
  }

  function logout() {
    token.value = ''
    userInfo.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
  }

  return { token, userInfo, login, fetchUserInfo, logout }
})
