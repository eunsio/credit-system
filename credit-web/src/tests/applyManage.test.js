import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ElMessage, ElMessageBox } from 'element-plus'

vi.mock('@/api/apply', () => ({
  submitApply: vi.fn(),
  getAllApplies: vi.fn(),
  auditApply: vi.fn(),
  deleteApply: vi.fn(),
  getDashboard: vi.fn(),
}))
vi.mock('@/api/user', () => ({ deleteFile: vi.fn() }))

import { auditApply, deleteApply, getAllApplies, getDashboard, submitApply } from '@/api/apply'
import { deleteFile } from '@/api/user'
import ApplyManage from '@/views/apply/ApplyManage.vue'
import { clickButton, flush, mountPage } from './helpers'

const PENDING_ROW = {
  id: 11,
  userId: 7,
  awardTitle: '蓝桥杯 Java 省一',
  creditScore: 2,
  academicYear: '2025-2026',
  status: 0,
  imageUrl: '/uploads/a.png',
  auditRemark: '',
}
const REJECTED_ROW = {
  id: 12,
  userId: 7,
  awardTitle: '数学建模国二',
  creditScore: 3,
  academicYear: '2024-2025',
  status: 2,
  imageUrl: '/uploads/b.png',
  auditRemark: '材料不清晰',
}

function mockList(records = [PENDING_ROW], total = records.length) {
  getAllApplies.mockResolvedValue({ code: 200, data: { records, total } })
  getDashboard.mockResolvedValue({
    code: 200,
    data: { pendingCount: 1, approvedCount: 4, rejectedCount: 2 },
  })
}

async function mountAudit(query = { status: 'pending' }) {
  return mountPage(ApplyManage, { path: '/apply-audit', query })
}

describe('ApplyManage 审批模式', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    localStorage.clear()
    mockList()
    vi.spyOn(ElMessage, 'warning').mockImplementation(() => {})
    vi.spyOn(ElMessage, 'success').mockImplementation(() => {})
  })

  it('挂载时按待审核标签请求服务端分页并展示统计数据', async () => {
    const { wrapper } = await mountAudit()

    expect(getAllApplies).toHaveBeenCalledWith(1, 10, 0)
    expect(wrapper.text()).toContain('蓝桥杯 Java 省一')
    expect(wrapper.text()).toContain('待审核')
    // 三个标签的计数来自仪表盘接口
    expect(wrapper.text()).toContain('已批准 4')
    expect(wrapper.text()).toContain('已驳回 2')
  })

  it('切换标签时重置页码并按对应状态请求', async () => {
    mockList([REJECTED_ROW], 1)
    const { wrapper } = await mountAudit()

    await clickButton(wrapper, '已驳回')

    expect(getAllApplies).toHaveBeenLastCalledWith(1, 10, 2)
    expect(wrapper.text()).toContain('数学建模国二')
  })

  it('点击驳回后未填写原因，提交审批被拦截', async () => {
    const { wrapper } = await mountAudit()
    auditApply.mockResolvedValue({ code: 200, data: null })

    // 打开驳回弹窗
    const rejectBtn = wrapper.find('.action-reject')
    await rejectBtn.trigger('click')
    await flush()

    expect(wrapper.text()).toContain('驳回原因（必填）')

    // 不填原因直接确认
    await clickButton(wrapper, '确认审批')

    expect(auditApply).not.toHaveBeenCalled()
    expect(ElMessage.warning).toHaveBeenCalledWith('驳回时必须填写驳回原因')
  })

  it('填写驳回原因后调用审批接口并刷新列表', async () => {
    const { wrapper } = await mountAudit()
    auditApply.mockResolvedValue({ code: 200, data: null })

    const rejectBtn = wrapper.find('.action-reject')
    await rejectBtn.trigger('click')
    await flush()

    const textarea = wrapper.find('textarea')
    await textarea.setValue('证书照片模糊，无法核验')
    await clickButton(wrapper, '确认审批')

    expect(auditApply).toHaveBeenCalledWith({
      id: 11,
      status: 2,
      remark: '证书照片模糊，无法核验',
      creditScore: undefined,
    })
    expect(getAllApplies).toHaveBeenCalledTimes(2) // 初始加载 + 审批后刷新
  })

  it('批准弹窗带核准学分，确认时回传分值', async () => {
    const { wrapper } = await mountAudit()
    auditApply.mockResolvedValue({ code: 200, data: null })

    const passBtn = wrapper.find('.action-pass')
    await passBtn.trigger('click')
    await flush()

    expect(wrapper.text()).toContain('核准学分（0.5 的整数倍，最高 10 分）')
    await clickButton(wrapper, '确认审批')

    expect(auditApply).toHaveBeenCalledWith(
      expect.objectContaining({ id: 11, status: 1, creditScore: 2 })
    )
  })

  it('已驳回记录展示复核通过按钮，点击后进入批准流程', async () => {
    mockList([REJECTED_ROW], 1)
    const { wrapper } = await mountAudit({ status: 'rejected' })

    expect(wrapper.text()).toContain('复核通过')
    expect(wrapper.text()).toContain('材料不清晰')

    const reviewBtn = wrapper.find('.action-pass')
    await reviewBtn.trigger('click')
    await flush()

    expect(wrapper.text()).toContain('批准申领')
  })

  it('删除记录需确认，确认后调用删除接口', async () => {
    const { wrapper } = await mountAudit()
    vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm')
    deleteApply.mockResolvedValue({ code: 200, data: null })

    await wrapper.find('.action-delete').trigger('click')
    await flush()

    expect(ElMessageBox.confirm).toHaveBeenCalled()
    expect(deleteApply).toHaveBeenCalledWith(11)
  })

  it('取消删除确认时不调用删除接口', async () => {
    const { wrapper } = await mountAudit()
    vi.spyOn(ElMessageBox, 'confirm').mockRejectedValue('cancel')

    await wrapper.find('.action-delete').trigger('click')
    await flush()

    expect(deleteApply).not.toHaveBeenCalled()
  })
})

describe('ApplyManage 学生提交模式', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    localStorage.clear()
    vi.spyOn(ElMessage, 'warning').mockImplementation(() => {})
    vi.spyOn(ElMessage, 'success').mockImplementation(() => {})
  })

  async function mountSubmit() {
    return mountPage(ApplyManage, { path: '/apply', role: 'STUDENT' })
  }

  it('未填写获奖名称时提交被拦截', async () => {
    const { wrapper } = await mountSubmit()

    await clickButton(wrapper, '提交申领')

    expect(submitApply).not.toHaveBeenCalled()
    expect(ElMessage.warning).toHaveBeenCalledWith('请填写获奖名称和所属学年')
  })

  it('未上传证明图片时提交被拦截', async () => {
    const { wrapper } = await mountSubmit()
    await wrapper.find('input[placeholder*="蓝桥杯"]').setValue('蓝桥杯 Java 省一')

    await clickButton(wrapper, '提交申领')

    expect(submitApply).not.toHaveBeenCalled()
    expect(ElMessage.warning).toHaveBeenCalledWith('请至少上传一张证明图片')
  })

  it('填写完整并上传图片后提交，载荷忽略登录态以外的身份字段', async () => {
    const { wrapper, vm } = await mountSubmit()
    submitApply.mockResolvedValue({ code: 200, data: null })

    await wrapper.find('input[placeholder*="蓝桥杯"]').setValue('蓝桥杯 Java 省一')
    vm.handleImageSuccess({ code: 200, data: { url: '/uploads/1.png' } })
    await flush()
    await clickButton(wrapper, '提交申领')

    expect(submitApply).toHaveBeenCalledWith({
      userId: 1,
      awardTitle: '蓝桥杯 Java 省一',
      imageUrl: '/uploads/1.png',
      creditScore: 2,
      academicYear: expect.stringMatching(/^\d{4}-\d{4}$/),
    })
  })

  it('移除图片时尝试删除服务端文件并从列表移除', async () => {
    const { vm } = await mountSubmit()
    deleteFile.mockResolvedValue({ code: 200, data: null })

    vm.handleImageSuccess({ code: 200, data: { url: '/uploads/1.png' } })
    await flush()
    await vm.removeImage(0)
    await flush()

    expect(deleteFile).toHaveBeenCalledWith('1.png')
    expect(vm.imageUrls).toEqual([])
  })
})
