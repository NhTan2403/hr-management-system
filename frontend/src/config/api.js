import axios from 'axios'

// Địa chỉ backend: đặt VITE_API_URL khi deploy, mặc định là backend chạy trên máy.
export const API_URL = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/$/, '')

const ACCESS_KEY = 'hrm.accessToken'
const REFRESH_KEY = 'hrm.refreshToken'

export const tokens = {
  access: () => localStorage.getItem(ACCESS_KEY),
  refresh: () => localStorage.getItem(REFRESH_KEY),
  set({ accessToken, refreshToken }) {
    localStorage.setItem(ACCESS_KEY, accessToken)
    localStorage.setItem(REFRESH_KEY, refreshToken)
  },
  clear() {
    localStorage.removeItem(ACCESS_KEY)
    localStorage.removeItem(REFRESH_KEY)
  },
}

export const http = axios.create({ baseURL: API_URL })

// AuthProvider đăng ký hàm này để đưa người dùng về trang đăng nhập khi phiên hết hạn hẳn.
let onSessionExpired = () => {}
export function setSessionExpiredHandler(handler) {
  onSessionExpired = handler
}

http.interceptors.request.use((config) => {
  const token = tokens.access()
  if (token && !config.skipAuth) config.headers.Authorization = `Bearer ${token}`
  return config
})

// Access token hết hạn (401): đổi token mới bằng refresh token rồi gửi lại request đúng một lần.
http.interceptors.response.use(null, async (error) => {
  const { config, response } = error
  if (response?.status !== 401 || !config || config.skipAuth || config._retried) throw error
  config._retried = true
  try {
    await refreshTokens()
  } catch {
    tokens.clear()
    onSessionExpired()
    throw error
  }
  return http(config)
})

// Nhiều request cùng gặp 401 thì chỉ đổi token một lần (refresh token chỉ dùng được một lần).
let refreshing = null
function refreshTokens() {
  if (!refreshing) {
    refreshing = doRefresh().finally(() => {
      refreshing = null
    })
  }
  return refreshing
}

async function doRefresh() {
  const used = tokens.refresh()
  if (!used) throw new Error('Chưa đăng nhập')
  try {
    const { data } = await http.post('/api/auth/refresh', { refreshToken: used }, { skipAuth: true })
    tokens.set(data)
  } catch (error) {
    // Tab khác vừa đổi token trước: dùng luôn token mới mà tab đó đã lưu.
    const current = tokens.refresh()
    if (error.response?.status === 401 && current && current !== used) return
    throw error
  }
}

/** Thông báo lỗi dạng {"message": "..."} mà backend trả về. */
export function errorMessage(error) {
  if (error.response?.data?.message) return error.response.data.message
  if (error.response) return 'Máy chủ gặp lỗi. Vui lòng thử lại sau.'
  return 'Không kết nối được máy chủ. Vui lòng kiểm tra mạng và thử lại.'
}

/** Lỗi theo từng trường {"tênTrường": "thông báo"} của lỗi 400, không có thì trả {}. */
export function fieldErrors(error) {
  return error.response?.data?.errors || {}
}

/** Đường dẫn ảnh backend trả về (/uploads/...) thành địa chỉ đầy đủ. */
export function fileUrl(path) {
  if (!path) return ''
  return /^https?:\/\//.test(path) ? path : API_URL + path
}

/** Lấy hết mọi trang của một danh sách (dùng cho ô chọn công ty, vai trò, quyền). */
export async function fetchAll(resource) {
  const items = []
  for (let page = 1; ; page++) {
    const { data } = await http.get(resource, { params: { page, size: 100, sort: 'id,asc' } })
    items.push(...data.result)
    if (page >= data.meta.pages) return items
  }
}

export async function uploadImage(file, folder) {
  const form = new FormData()
  form.append('file', file)
  form.append('folder', folder)
  const { data } = await http.post('/api/files', form)
  return data
}
