import { createRouter, createWebHistory } from 'vue-router'
import { getCurrentUser } from '@/api/user'

export function getHomePathByRole() {
  const userInfo = JSON.parse(localStorage.getItem('userInfo') || '{}')
  if (userInfo.role === 'ADMIN') {
    return '/dashboard'
  }
  if (userInfo.role === 'STUDENT') {
    return '/my-awards'
  }
  return '/competitions'
}

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
  },
  {
    path: '/404',
    name: 'NotFound',
    component: () => import('@/views/NotFound.vue'),
  },
  {
    path: '/',
    component: () => import('@/views/Layout.vue'),
    redirect: () => getHomePathByRole(), // 同步兜底：具体以 authGuard 向服务端确认后的跳转为准
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/AdminDashboard.vue'),
        meta: { title: '数据统计', roles: ['ADMIN'] },
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/user/Profile.vue'),
        meta: { title: '个人信息' },
      },
      {
        path: 'security',
        name: 'Security',
        component: () => import('@/views/user/Security.vue'),
        meta: { title: '安全中心' },
      },
      {
        path: 'competitions',
        name: 'Competitions',
        component: () => import('@/views/competition/CompetitionList.vue'),
        meta: { title: '比赛信息' },
      },
      {
        path: 'my-awards',
        name: 'MyAwards',
        component: () => import('@/views/apply/MyApplies.vue'),
        meta: { title: '我的获奖', roles: ['STUDENT'] },
      },
      {
        path: 'apply',
        name: 'Apply',
        component: () => import('@/views/apply/ApplyManage.vue'),
        meta: { title: '学分申领', roles: ['STUDENT'] },
      },
      {
        path: 'apply-detail',
        name: 'ApplyDetail',
        component: () => import('@/views/apply/ApplyDetail.vue'),
        meta: { title: '申领详情', roles: ['STUDENT'] },
      },
      {
        path: 'apply-audit',
        name: 'ApplyAudit',
        component: () => import('@/views/apply/ApplyManage.vue'),
        meta: { title: '审批管理', roles: ['ADMIN'] },
      },
      {
        path: 'community',
        name: 'Community',
        component: () => import('@/views/community/CommunityList.vue'),
        meta: { title: '技术社区' },
      },
      {
        path: 'my-posts',
        name: 'MyPosts',
        component: () => import('@/views/community/MyPosts.vue'),
        meta: { title: '我的帖子', roles: ['STUDENT'] },
      },
      {
        path: 'instructors',
        name: 'Instructors',
        component: () => import('@/views/instructor/InstructorList.vue'),
        meta: { title: '指导教师' },
      },
      {
        path: 'student-records',
        name: 'StudentRecords',
        component: () => import('@/views/admin/StudentRecords.vue'),
        meta: { title: '学生数据', roles: ['ADMIN'] },
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/404',
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

/** 按角色返回登录后的首页 */
export function getHomePath(role) {
  if (role === 'ADMIN') {
    return '/dashboard'
  }
  if (role === 'STUDENT') {
    return '/my-awards'
  }
  return '/competitions'
}

/**
 * 向服务端确认当前登录用户（/auth/me），并回写本地缓存。
 * 本地 localStorage 的 role 可被篡改，只有服务端返回的身份才可信。
 */
async function resolveCurrentUser() {
  try {
    const res = await getCurrentUser()
    const data = res?.data
    if (!data || !data.role) {
      return null
    }
    const basic = {
      id: data.id,
      username: data.username,
      nickname: data.nickname || '',
      role: data.role,
      avatar: data.avatar || '',
      phone: data.phone || '',
      bio: data.bio || '',
      contactInfo: data.contactInfo || '',
    }
    localStorage.setItem('userInfo', JSON.stringify(basic))
    return basic
  } catch {
    // 401/403 等：会话失效或账号被禁用，清除本地状态后回登录页
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
    return null
  }
}

export async function authGuard(to, _from, next) {
  const token = localStorage.getItem('token')

  if (to.path === '/login') {
    if (!token) {
      next()
      return
    }
    const user = await resolveCurrentUser()
    next(user ? getHomePath(user.role) : undefined)
    return
  }

  if (!token) {
    next('/login')
    return
  }

  // 只有需要按角色做决策时才请求服务端，普通页面直接放行（接口层仍有鉴权）
  const needsRoleCheck = to.path === '/' || Array.isArray(to.meta?.roles)
  if (needsRoleCheck) {
    const user = await resolveCurrentUser()
    if (!user) {
      next('/login')
      return
    }
    if (to.path === '/') {
      next(getHomePath(user.role))
      return
    }
    if (!to.meta.roles.includes(user.role)) {
      next(getHomePath(user.role))
      return
    }
  }
  next()
}

router.beforeEach(authGuard)

export default router
