import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('element-plus', () => ({
  ElMessage: { error: vi.fn(), success: vi.fn(), warning: vi.fn() },
}))

import { ElMessage } from 'element-plus'
import request from '@/api/request'

/**
 * 用自定义 adapter 模拟后端响应，避免发起真实请求。
 * resolve 时走响应拦截器成功分支，reject 时走错误分支。
 */
function mockAdapter(handler) {
  request.defaults.adapter = (config) => handler(config)
}

function okResponse(config, data) {
  return { data, status: 200, statusText: 'OK', headers: {}, config }
}

function failResponse(config, status, data) {
  const error = new Error(`Request failed with status code ${status}`)
  error.config = config
  error.response = { status, data, headers: {}, config }
  return Promise.reject(error)
}

describe('request 拦截器', () => {
  beforeEach(() => {
    localStorage.clear()
    vi.clearAllMocks()
  })

  afterEach(() => {
    localStorage.clear()
  })

  it('请求头自动携带 Bearer token', async () => {
    localStorage.setItem('token', 'abc123')
    let authHeader
    mockAdapter((config) => {
      authHeader = config.headers.Authorization
      return Promise.resolve(okResponse(config, { code: 200, data: 'ok' }))
    })

    await request.get('/user/1')
    expect(authHeader).toBe('Bearer abc123')
  })

  it('未登录时不附带 Authorization 头', async () => {
    let authHeader = 'unset'
    mockAdapter((config) => {
      authHeader = config.headers.Authorization
      return Promise.resolve(okResponse(config, { code: 200, data: 'ok' }))
    })

    await request.get('/competitions')
    expect(authHeader).toBeUndefined()
  })

  it('业务 code != 200 时弹错并 reject', async () => {
    mockAdapter((config) =>
      Promise.resolve(okResponse(config, { code: 400, message: '学分超出范围' }))
    )

    await expect(request.post('/apply/submit', {})).rejects.toThrow('学分超出范围')
    expect(ElMessage.error).toHaveBeenCalledWith('学分超出范围')
  })

  it('登录接口 401 不触发全局登出跳转', async () => {
    localStorage.setItem('token', 'old-token')
    mockAdapter((config) => failResponse(config, 401, { code: 401, message: '用户名或密码错误' }))

    await expect(request.post('/auth/login', { username: 'u', password: 'p' })).rejects.toThrow()
    expect(localStorage.getItem('token')).toBe('old-token')
    expect(ElMessage.error).not.toHaveBeenCalled()
  })

  it('非登录接口 401 清除 token 并提示登录过期', async () => {
    vi.useFakeTimers()
    localStorage.setItem('token', 'expired')
    localStorage.setItem('userInfo', '{"id":1}')
    mockAdapter((config) => failResponse(config, 401, { code: 401, message: '登录已过期' }))

    await expect(request.get('/apply/all')).rejects.toThrow()
    expect(localStorage.getItem('token')).toBeNull()
    expect(localStorage.getItem('userInfo')).toBeNull()
    expect(ElMessage.error).toHaveBeenCalledWith('登录已过期，请重新登录')
    vi.useRealTimers()
  })

  it('非 401 错误使用后端 message 提示', async () => {
    mockAdapter((config) => failResponse(config, 409, { code: 409, message: '该申领已审批，不能重复操作' }))

    await expect(request.put('/apply/audit', {})).rejects.toThrow()
    expect(ElMessage.error).toHaveBeenCalledWith('该申领已审批，不能重复操作')
  })

  it('网络错误无 response 时提示网络异常', async () => {
    mockAdapter(() => Promise.reject(new Error('Network Error')))

    await expect(request.get('/competitions')).rejects.toThrow('Network Error')
    expect(ElMessage.error).toHaveBeenCalledWith('网络异常，请检查网络或稍后重试')
  })

  it('未配置 VITE_API_BASE 时默认使用同源 /api', () => {
    expect(request.defaults.baseURL).toBe('/api')
  })

  it('配置 VITE_API_BASE 后使用自定义网关地址', async () => {
    vi.resetModules()
    vi.stubEnv('VITE_API_BASE', 'http://gateway.example.com')
    const { default: customRequest } = await import('@/api/request')
    expect(customRequest.defaults.baseURL).toBe('http://gateway.example.com')
    vi.unstubAllEnvs()
  })
})
