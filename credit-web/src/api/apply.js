import request from './request'

/**
 * 提交申领：userId / status 等身份字段由服务端根据登录态写入。
 * data: { awardTitle, imageUrl, creditScore?, academicYear? }
 */
export function submitApply(data) {
  return request.post('/apply/submit', data)
}

export function getMyAwards(userId, academicYear) {
  const params = { userId }
  if (academicYear) params.academicYear = academicYear
  return request.get('/apply/my-awards', { params })
}

export function getMyAllApplies(userId) {
  return request.get(`/apply/my-all/${userId}`)
}

export function getTotalScore(userId) {
  return request.get(`/apply/total-score/${userId}`)
}

export function getAllApplies(page = 1, size = 10, status) {
  const params = { page, size }
  if (status !== undefined && status !== null) params.status = status
  return request.get('/apply/all', { params })
}

/**
 * 审批：审批人取当前登录管理员，不接受 auditorId 参数。
 * @param {{ id: number, status: 1|2, remark?: string, creditScore?: number }} payload
 */
export function auditApply(payload) {
  return request.put('/apply/audit', payload)
}

export function getDashboard() {
  return request.get('/apply/stat/dashboard')
}

/**
 * 全部学生某学年的已批准学分汇总（一次请求，替代逐学生查询）。
 * @param {string} academicYear 传 '全部' 或省略表示全部学年
 */
export function getStudentCredits(academicYear) {
  return request.get('/apply/stat/students', {
    params: academicYear && academicYear !== '全部' ? { academicYear } : {},
  })
}

export function deleteApply(id) {
  return request.delete(`/apply/delete/${id}`)
}

export function withdrawApply(id) {
  return request.delete(`/apply/withdraw/${id}`)
}
