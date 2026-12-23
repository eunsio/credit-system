import { beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('@/api/request', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
  },
}))

import request from '@/api/request'
import {
  addInstructor,
  deleteFile,
  deleteInstructor,
  getAllStudents,
  getCurrentUser,
  getInstructorById,
  getInstructors,
  getUserInfo,
  login,
  updateInstructor,
  updatePassword,
  updateUserInfo,
  uploadFile,
} from '@/api/user'

describe('user API 参数约定', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    request.get.mockResolvedValue({ code: 200, data: null })
    request.post.mockResolvedValue({ code: 200, data: null })
    request.put.mockResolvedValue({ code: 200, data: null })
    request.delete.mockResolvedValue({ code: 200, data: null })
  })

  it('login 以 JSON 提交用户名密码', async () => {
    await login('student01', '123456')
    expect(request.post).toHaveBeenCalledWith('/auth/login', { username: 'student01', password: '123456' })
  })

  it('getCurrentUser 请求 /auth/me 校验服务端身份', async () => {
    await getCurrentUser()
    expect(request.get).toHaveBeenCalledWith('/auth/me')
  })

  it('getUserInfo 按 ID 查询用户', async () => {
    await getUserInfo(2)
    expect(request.get).toHaveBeenCalledWith('/user/2')
  })

  it('uploadFile 使用 multipart/form-data 上传', async () => {
    const file = new File(['x'], 'proof.png', { type: 'image/png' })
    await uploadFile(file)
    const [url, formData, config] = request.post.mock.calls[0]
    expect(url).toBe('/user/upload')
    expect(formData).toBeInstanceOf(FormData)
    expect(formData.get('file')).toBe(file)
    expect(config.headers['Content-Type']).toBe('multipart/form-data')
  })

  it('updateUserInfo 提交资料更新', async () => {
    await updateUserInfo({ nickname: '新昵称' })
    expect(request.put).toHaveBeenCalledWith('/user/update', { nickname: '新昵称' })
  })

  it('updatePassword 提交原密码与新密码', async () => {
    await updatePassword('old12345', 'new12345')
    expect(request.put).toHaveBeenCalledWith('/user/password', { oldPassword: 'old12345', newPassword: 'new12345' })
  })

  it('getInstructors 带分页参数', async () => {
    await getInstructors()
    expect(request.get).toHaveBeenCalledWith('/user/instructors', { params: { page: 1, size: 10 } })
    await getInstructors(2, 20)
    expect(request.get).toHaveBeenLastCalledWith('/user/instructors', { params: { page: 2, size: 20 } })
  })

  it('指导教师增删改查使用约定路径', async () => {
    await getInstructorById(5)
    expect(request.get).toHaveBeenCalledWith('/user/instructor/5')

    await addInstructor({ username: 'T001' })
    expect(request.post).toHaveBeenCalledWith('/user/instructor', { username: 'T001' })

    await updateInstructor({ id: 5, nickname: '王老师' })
    expect(request.put).toHaveBeenCalledWith('/user/instructor', { id: 5, nickname: '王老师' })

    await deleteInstructor(5)
    expect(request.delete).toHaveBeenCalledWith('/user/instructor/5')
  })

  it('getAllStudents 默认拉取大页用于统计', async () => {
    await getAllStudents()
    expect(request.get).toHaveBeenCalledWith('/user/students', { params: { page: 1, size: 9999 } })
  })

  it('deleteFile 按文件名删除上传图片', async () => {
    await deleteFile('0123456789abcdef0123456789abcdef.png')
    expect(request.delete).toHaveBeenCalledWith('/user/file/0123456789abcdef0123456789abcdef.png')
  })
})
