import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const rolesAchats = ['RH', 'FINANCE', 'DIRECTION']

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue') },
    {
      path: '/',
      component: () => import('@/components/AppLayout.vue'),
      meta: { requiresAuth: true },
      children: [
        { path: '', redirect: '/bloc4/commandes' },
        {
          path: 'bloc4/commandes',
          name: 'bloc4-commandes',
          component: () => import('@/views/Bloc4View.vue'),
          meta: { roles: rolesAchats }
        }
      ]
    },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ]
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.requiresAuth && !auth.user) return '/login'
  if (to.path === '/login' && auth.user && rolesAchats.includes(auth.role)) return '/bloc4/commandes'
  if (to.meta.roles && !to.meta.roles.includes(auth.role)) return '/login'
  if (auth.user && to.path !== '/login' && !rolesAchats.includes(auth.role)) return '/login'
  return true
})

export default router
