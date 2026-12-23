import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ElMessage, ElMessageBox } from 'element-plus'

vi.mock('@/api/competition', () => ({
  getCompetitions: vi.fn(),
  addCompetition: vi.fn(),
  updateCompetition: vi.fn(),
  deleteCompetition: vi.fn(),
}))

import { addCompetition, deleteCompetition, getCompetitions, updateCompetition } from '@/api/competition'
import CompetitionList from '@/views/competition/CompetitionList.vue'
import { flush, mountPage } from './helpers'

// 固定当前时间，保证比赛状态判断（即将开始 / 进行中 / 已结束）结果稳定
const NOW = new Date('2026-06-15T12:00:00')
const ACTIVE = {
  id: 1,
  title: '蓝桥杯',
  content: '省级程序设计竞赛',
  startTime: '2026-06-01T00:00:00',
  endTime: '2026-06-30T23:59:59',
  registrationUrl: 'https://lanqiao.cn',
}
const UPCOMING = {
  id: 2,
  title: '数学建模',
  content: '全国大学生数学建模竞赛',
  startTime: '2026-07-01T00:00:00',
  endTime: '2026-07-10T23:59:59',
  registrationUrl: '',
}
const ENDED = {
  id: 3,
  title: '互联网+',
  content: '已结束的赛事',
  startTime: '2026-01-01T00:00:00',
  endTime: '2026-02-01T23:59:59',
  registrationUrl: '',
}

function mockCompetitions(records = [ACTIVE, UPCOMING, ENDED], total = records.length) {
  getCompetitions.mockResolvedValue({ code: 200, data: { records, total } })
}

async function mountCompetition(role = 'ADMIN') {
  return mountPage(CompetitionList, { path: '/competitions', role })
}

describe('CompetitionList 列表与权限', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(NOW)
    vi.clearAllMocks()
    localStorage.clear()
    mockCompetitions()
    vi.spyOn(ElMessage, 'warning').mockImplementation(() => {})
    vi.spyOn(ElMessage, 'success').mockImplementation(() => {})
    vi.spyOn(ElMessage, 'error').mockImplementation(() => {})
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('管理员可见新增按钮，默认仅展示未结束的比赛', async () => {
    const { wrapper } = await mountCompetition('ADMIN')

    expect(getCompetitions).toHaveBeenCalledWith(1, 10)
    expect(wrapper.text()).toContain('新增比赛')
    expect(wrapper.text()).toContain('蓝桥杯')
    expect(wrapper.text()).toContain('数学建模')
    expect(wrapper.text()).not.toContain('互联网+')
  })

  it('取消“仅显示进行中”后展示全部比赛并正确标记状态', async () => {
    const { wrapper } = await mountCompetition('ADMIN')
    const checkbox = wrapper.find('input[type="checkbox"]')
    await checkbox.setValue(false)
    await flush()

    const text = wrapper.text()
    expect(text).toContain('互联网+')
    expect(text).toContain('进行中')
    expect(text).toContain('即将开始')
    expect(text).toContain('已结束')
  })

  it('按名称搜索过滤列表', async () => {
    const { wrapper } = await mountCompetition('ADMIN')
    await wrapper.find('input[placeholder*="搜索比赛名称"]').setValue('数学')
    await flush()

    expect(wrapper.text()).toContain('数学建模')
    expect(wrapper.text()).not.toContain('蓝桥杯')
  })

  it('普通学生看不到新增与编辑删除入口', async () => {
    const { wrapper } = await mountCompetition('STUDENT')

    expect(wrapper.text()).not.toContain('新增比赛')
    expect(wrapper.find('.action-btn-edit').exists()).toBe(false)
    expect(wrapper.find('.action-btn-delete').exists()).toBe(false)
  })
})

describe('CompetitionList 新增与编辑', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(NOW)
    vi.clearAllMocks()
    localStorage.clear()
    mockCompetitions()
    vi.spyOn(ElMessage, 'warning').mockImplementation(() => {})
    vi.spyOn(ElMessage, 'success').mockImplementation(() => {})
    vi.spyOn(ElMessage, 'error').mockImplementation(() => {})
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  async function openAddDialog(wrapper) {
    await wrapper.find('button').trigger('click')
    await flush()
    const addBtn = wrapper.findAll('button').find((b) => b.text().includes('新增比赛'))
    await addBtn.trigger('click')
    await flush()
  }

  it('未填写比赛名称时保存被拦截', async () => {
    const { wrapper } = await mountCompetition('ADMIN')
    await openAddDialog(wrapper)

    const saveBtn = wrapper.findAll('button').find((b) => b.text().trim() === '保存')
    await saveBtn.trigger('click')
    await flush()

    expect(addCompetition).not.toHaveBeenCalled()
    expect(ElMessage.warning).toHaveBeenCalledWith('请输入比赛名称')
  })

  it('新增比赛时日期拼接为当日边界时间', async () => {
    addCompetition.mockResolvedValue({ code: 200, data: null })
    const { wrapper } = await mountCompetition('ADMIN')
    await openAddDialog(wrapper)

    const titleInput = wrapper.find('input[placeholder="请输入比赛名称"]')
    await titleInput.setValue('挑战杯')
    const dateInputs = wrapper.findAll('input[placeholder="选择日期"]')
    expect(dateInputs.length).toBe(2)
    await dateInputs[0].setValue('2026-07-01')
    await dateInputs[1].setValue('2026-08-01')

    const saveBtn = wrapper.findAll('button').find((b) => b.text().trim() === '保存')
    await saveBtn.trigger('click')
    await flush()

    expect(addCompetition).toHaveBeenCalledWith(
      expect.objectContaining({
        title: '挑战杯',
        startTime: '2026-07-01T00:00:00',
        endTime: '2026-08-01T23:59:59',
      })
    )
  })

  it('编辑比赛时回填数据并调用更新接口', async () => {
    updateCompetition.mockResolvedValue({ code: 200, data: null })
    const { wrapper } = await mountCompetition('ADMIN')
    // Element Plus 固定列会克隆一份 DOM，取表格主体行内的按钮
    const editBtn = wrapper.find('.el-table__body .action-btn-edit')
    await editBtn.trigger('click')
    await flush()

    const titleInput = wrapper.find('input[placeholder="请输入比赛名称"]')
    expect(titleInput.element.value).toBe('蓝桥杯')
    await titleInput.setValue('蓝桥杯（更新）')

    const saveBtn = wrapper.findAll('button').find((b) => b.text().trim() === '保存')
    await saveBtn.trigger('click')
    await flush()

    expect(updateCompetition).toHaveBeenCalledWith(
      expect.objectContaining({ id: 1, title: '蓝桥杯（更新）' })
    )
  })

  it('删除比赛需先确认，确认后调用删除接口', async () => {
    vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm')
    deleteCompetition.mockResolvedValue({ code: 200, data: null })
    const { wrapper } = await mountCompetition('ADMIN')

    const delBtn = wrapper.find('.el-table__body .action-btn-delete')
    await delBtn.trigger('click')
    await flush()

    expect(ElMessageBox.confirm).toHaveBeenCalled()
    expect(deleteCompetition).toHaveBeenCalledWith(1)
  })
})
