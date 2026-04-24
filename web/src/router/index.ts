import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const routes: RouteRecordRaw[] = [
  { path: '/login', name: 'login', component: () => import('@/views/auth/Login.vue'), meta: { public: true } },
  { path: '/register', name: 'register', component: () => import('@/views/auth/Register.vue'), meta: { public: true } },
  {
    path: '/',
    component: () => import('@/layouts/UserLayout.vue'),
    meta: { role: 'user' },
    children: [
      { path: '', redirect: '/chat' },
      { path: 'chat', name: 'chat', component: () => import('@/views/user/Chat.vue') },
      { path: 'kb', name: 'kb', component: () => import('@/views/user/KnowledgeBase.vue') },
      { path: 'membership', name: 'membership', component: () => import('@/views/user/Membership.vue') },
      { path: 'orders', name: 'orders', component: () => import('@/views/user/Orders.vue') },
      { path: 'profile', name: 'profile', component: () => import('@/views/user/Profile.vue') }
    ]
  },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { role: 'admin' },
    children: [
      { path: '', redirect: '/admin/dashboard' },
      { path: 'dashboard', name: 'admin-dashboard', component: () => import('@/views/admin/Dashboard.vue') },
      { path: 'users', name: 'admin-users', component: () => import('@/views/admin/Users.vue') },
      { path: 'orders', name: 'admin-orders', component: () => import('@/views/admin/Orders.vue') },
      { path: 'quota', name: 'admin-quota', component: () => import('@/views/admin/Quota.vue') },
      { path: 'kb', name: 'admin-kb', component: () => import('@/views/admin/KnowledgeBase.vue') }
    ]
  },
  { path: '/:pathMatch(.*)*', component: () => import('@/views/NotFound.vue'), meta: { public: true } }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.public) return true
  if (!auth.isLoggedIn) return { path: '/login', query: { redirect: to.fullPath } }
  if (to.meta.role === 'admin' && !auth.isAdmin) return { path: '/chat' }
  if (to.meta.role === 'user' && auth.isAdmin && to.path === '/') return { path: '/admin/dashboard' }
  return true
})

export default router
