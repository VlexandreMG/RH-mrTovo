import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { apiPost } from '@/api/http'

export const useAuthStore = defineStore('auth', () => {
  // The app uses stateless HTTP Basic authentication. Keep the current session
  // for page reloads in this tab, but do not persist it beyond the tab session.
  let savedUser = null
  try {
    savedUser = JSON.parse(sessionStorage.getItem('user') || 'null')
  } catch {
    sessionStorage.removeItem('user')
    sessionStorage.removeItem('token')
  }

  const user = ref(savedUser)
  const token = ref(sessionStorage.getItem('token') || '')

  if (!user.value || !token.value) {
    user.value = null
    token.value = ''
    sessionStorage.removeItem('user')
    sessionStorage.removeItem('token')
  }

  const role = computed(() => user.value?.role)
  const initiales = computed(() =>
    (user.value?.nom || '?').split(' ').map((m) => m[0]).slice(0, 2).join('').toUpperCase()
  )

  async function login(email, motDePasse) {
    const identifiant = email.trim().toLowerCase()
    const u = await apiPost('/auth/login', { email: identifiant, motDePasse })
    // Les appels suivants sont authentifiés en HTTP Basic (le serveur identifie l'utilisateur lui-même).
    token.value = 'Basic ' + btoa(unescape(encodeURIComponent(`${identifiant}:${motDePasse}`)))
    user.value = u
    sessionStorage.setItem('user', JSON.stringify(u))
    sessionStorage.setItem('token', token.value)
  }

  function logout() {
    user.value = null
    token.value = ''
    sessionStorage.removeItem('user')
    sessionStorage.removeItem('token')
  }

  return { user, token, role, initiales, login, logout }
})
