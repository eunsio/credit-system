import { mount } from '@vue/test-utils'
import ElementPlus from 'element-plus'
import { createMemoryHistory, createRouter, RouterView } from 'vue-router'
import { defineComponent, h } from 'vue'

/**
 * 挂载依赖路由与 Element Plus 的页面组件。
 * 通过真实路由记录 + RouterView 渲染，保证 useRoute / onBeforeRouteLeave 与生产一致。
 */
export async function mountPage(component, { path = '/', query = {}, role = 'ADMIN' } = {}) {
  localStorage.setItem('token', 'test-token')
  localStorage.setItem('userInfo', JSON.stringify({ id: 1, username: 'admin', role }))

  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:pathMatch(.*)*', component }],
  })
  await router.push({ path, query })
  await router.isReady()

  const Host = defineComponent({ render: () => h(RouterView) })
  const wrapper = mount(Host, {
    global: {
      plugins: [ElementPlus, router],
    },
  })
  await flush()
  const page = wrapper.findComponent(component)
  return { wrapper, vm: page.vm, router }
}

/** 等待若干轮微任务队列，让 onMounted 里的异步请求完成 */
export async function flush(times = 6) {
  for (let i = 0; i < times; i++) {
    await Promise.resolve()
  }
}

/** 找到文本匹配的按钮 */
export function findButton(wrapper, text) {
  return wrapper.findAll('button').find((b) => b.text().includes(text))
}

/** 找到文本匹配的按钮并触发 click */
export async function clickButton(wrapper, text) {
  const btn = findButton(wrapper, text)
  if (!btn) throw new Error(`未找到按钮: ${text}`)
  await btn.trigger('click')
  await flush()
}
