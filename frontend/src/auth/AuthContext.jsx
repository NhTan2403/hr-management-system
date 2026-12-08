import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { http, setSessionExpiredHandler, tokens } from '../config/api'

const AuthContext = createContext(null)

// Có một trong các quyền này thì là người quản trị (SUPER_ADMIN, HR…); vai trò USER chỉ có quyền xem.
const ADMIN_ABILITIES = [
  ['POST', '/api/departments'],
  ['POST', '/api/companies'],
  ['GET', '/api/leaves'],
  ['GET', '/api/users'],
  ['GET', '/api/roles'],
  ['GET', '/api/permissions'],
]

// Mẫu đường dẫn của quyền ("/api/users/{id}") -> biểu thức chính quy, giống cách backend so khớp.
function toRegex(pattern) {
  const source = pattern
    .split(/(\{[^}]+\}|\*\*|\*)/)
    .map((part) => {
      if (part.startsWith('{')) return '[^/]+'
      if (part === '**') return '.*'
      if (part === '*') return '[^/]*'
      return part.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
    })
    .join('')
  return new RegExp(`^${source}$`)
}

export function AuthProvider({ children }) {
  // undefined: đang kiểm tra phiên cũ · null: chưa đăng nhập · object: đã đăng nhập
  const [me, setMe] = useState(() => (tokens.refresh() ? undefined : null))

  const loadMe = useCallback(async () => {
    const { data } = await http.get('/api/auth/me')
    setMe(data)
    return data
  }, [])

  useEffect(() => {
    setSessionExpiredHandler(() => setMe(null))
    if (!tokens.refresh()) return
    loadMe().catch(() => setMe((current) => (current === undefined ? null : current)))
  }, [loadMe])

  const value = useMemo(() => {
    const rules = (me?.permissions || []).map((p) => ({ method: p.method, regex: toRegex(p.apiPath) }))
    const can = (method, path) => {
      if (!me) return false
      if (me.superAdmin) return true
      return rules.some((rule) => rule.method === method && rule.regex.test(path))
    }
    return {
      loading: me === undefined,
      user: me?.user || null,
      reloadUser: loadMe,
      /** Người đang đăng nhập có được gọi API này không? Dùng để ẩn/hiện nút và mục menu. */
      can,
      /** Quản trị viên (toàn quyền), ví dụ để hiện đủ danh sách vai trò khi gán. */
      superAdmin: Boolean(me?.superAdmin),
      /** Được vào giao diện quản trị khi có ít nhất một quyền quản lý (không chỉ xem). */
      isAdmin: ADMIN_ABILITIES.some(([method, path]) => can(method, path)),
      async login(email, password) {
        const { data } = await http.post('/api/auth/login', { email, password }, { skipAuth: true })
        tokens.set(data)
        await loadMe()
      },
      /** Sau khi đổi mật khẩu backend cấp phiên mới. */
      acceptTokens(data) {
        tokens.set(data)
      },
      async logout() {
        const refreshToken = tokens.refresh()
        tokens.clear()
        setMe(null)
        // Thu hồi phiên trên máy chủ; lỗi mạng cũng không sao vì phía trình duyệt đã xóa token.
        http.post('/api/auth/logout', { refreshToken }, { skipAuth: true }).catch(() => {})
      },
    }
  }, [me, loadMe])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  return useContext(AuthContext)
}
