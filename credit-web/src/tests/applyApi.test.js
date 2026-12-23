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
  auditApply,
  getAllApplies,
  getMyAwards,
  getStudentCredits,
  submitApply,
  withdrawApply,
} from '@/api/apply'

describe('apply API 参数约定', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    request.get.mockResolvedValue({ code: 200, data: null })
    request.post.mockResolvedValue({ code: 200, data: null })
    request.put.mockResolvedValue({ code: 200, data: null })
    request.delete.mockResolvedValue({ code: 200, data: null })
  })

  it('getAllApplies 不传 status 时不带该参数', async () => {
    await getAllApplies(1, 10)
    expect(request.get).toHaveBeenCalledWith('/apply/all', { params: { page: 1, size: 10 } })
  })

  it('getAllApplies 传入 status=0 时保留 0', async () => {
    await getAllApplies(2, 20, 0)
    expect(request.get).toHaveBeenCalledWith('/apply/all', { params: { page: 2, size: 20, status: 0 } })
  })

  it('getStudentCredits 传"全部"时不带 academicYear', async () => {
    await getStudentCredits('全部')
    expect(request.get).toHaveBeenCalledWith('/apply/stat/students', { params: {} })
  })

  it('getStudentCredits 指定学年时传递 academicYear', async () => {
    await getStudentCredits('2025-2026')
    expect(request.get).toHaveBeenCalledWith('/apply/stat/students', {
      params: { academicYear: '2025-2026' },
    })
  })

  it('getMyAwards 仅在提供学年时附加参数', async () => {
    await getMyAwards(7)
    expect(request.get).toHaveBeenCalledWith('/apply/my-awards', { params: { userId: 7 } })

    await getMyAwards(7, '2024-2025')
    expect(request.get).toHaveBeenLastCalledWith('/apply/my-awards', {
      params: { userId: 7, academicYear: '2024-2025' },
    })
  })

  it('submitApply 原样透传载荷（身份字段由服务端写入）', async () => {
    const payload = { awardTitle: '蓝桥杯省一', creditScore: 2, imageUrl: '/uploads/a.png' }
    await submitApply(payload)
    expect(request.post).toHaveBeenCalledWith('/apply/submit', payload)
  })

  it('auditApply 使用 PUT /apply/audit 提交审批载荷', async () => {
    const payload = { id: 3, status: 2, remark: '材料不清晰' }
    await auditApply(payload)
    expect(request.put).toHaveBeenCalledWith('/apply/audit', payload)
  })

  it('withdrawApply 调用撤回接口', async () => {
    await withdrawApply(5)
    expect(request.delete).toHaveBeenCalledWith('/apply/withdraw/5')
  })
})
