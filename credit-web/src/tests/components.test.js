import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import ElementPlus, { ElMessage } from 'element-plus'

vi.mock('@/api/user', () => ({
  updatePassword: vi.fn(),
  updateUserInfo: vi.fn(),
}))

import { updatePassword, updateUserInfo } from '@/api/user'
import Security from '@/views/user/Security.vue'
import NotFound from '@/views/NotFound.vue'

function mountSecurity() {
  return mount(Security, {
    global: {
      plugins: [ElementPlus],
    },
  })
}

describe('Security.vue 安全中心', () => {
  beforeEach(() => {
    localStorage.clear()
    localStorage.setItem('userInfo', JSON.stringify({ id: 7, phone: '' }))
    vi.clearAllMocks()
    vi.spyOn(ElMessage, 'warning').mockImplementation(() => {})
    vi.spyOn(ElMessage, 'success').mockImplementation(() => {})
    delete window.location
    window.location = { href: '/security' }
  })

  it('手机号格式不正确时提示且不发起请求', async () => {
    const wrapper = mountSecurity()
    await wrapper.find('input[placeholder="请输入新手机号"]').setValue('12345')
    await wrapper.findAll('button').find((b) => b.text() === '保存手机号').trigger('click')

    expect(ElMessage.warning).toHaveBeenCalledWith('请输入正确的手机号')
    expect(updateUserInfo).not.toHaveBeenCalled()
  })

  it('手机号合法时调用接口并更新本地存储', async () => {
    updateUserInfo.mockResolvedValue({ code: 200, data: null })
    const wrapper = mountSecurity()
    await wrapper.find('input[placeholder="请输入新手机号"]').setValue('13800138000')
    await wrapper.findAll('button').find((b) => b.text() === '保存手机号').trigger('click')
    await Promise.resolve()

    expect(updateUserInfo).toHaveBeenCalledWith({ phone: '13800138000' })
    expect(JSON.parse(localStorage.getItem('userInfo')).phone).toBe('13800138000')
    expect(ElMessage.success).toHaveBeenCalledWith('手机号已更新')
  })

  it('两次密码不一致时提示且不调用改密接口', async () => {
    const wrapper = mountSecurity()
    const inputs = wrapper.findAll('input[type="password"]')
    await inputs[0].setValue('old-pass-1')
    await inputs[1].setValue('new-pass-1')
    await inputs[2].setValue('new-pass-2')
    await wrapper.findAll('button').find((b) => b.text() === '修改密码').trigger('click')

    expect(ElMessage.warning).toHaveBeenCalledWith('两次密码不一致')
    expect(updatePassword).not.toHaveBeenCalled()
  })

  it('改密成功清除本地登录态并跳转登录页', async () => {
    updatePassword.mockResolvedValue({ code: 200, data: null })
    localStorage.setItem('token', 't')
    const wrapper = mountSecurity()
    const inputs = wrapper.findAll('input[type="password"]')
    await inputs[0].setValue('old-pass-1')
    await inputs[1].setValue('new-pass-1')
    await inputs[2].setValue('new-pass-1')
    await wrapper.findAll('button').find((b) => b.text() === '修改密码').trigger('click')
    await Promise.resolve()

    expect(updatePassword).toHaveBeenCalledWith('old-pass-1', 'new-pass-1')
    expect(localStorage.getItem('token')).toBeNull()
    expect(window.location.href).toBe('/login')
  })
})

describe('NotFound.vue', () => {
  it('渲染 404 文案', () => {
    const wrapper = mount(NotFound, {
      global: {
        plugins: [ElementPlus],
        mocks: { $router: { push: vi.fn() } },
      },
    })
    expect(wrapper.text()).toContain('404')
    expect(wrapper.text()).toContain('页面未找到')
  })
})
