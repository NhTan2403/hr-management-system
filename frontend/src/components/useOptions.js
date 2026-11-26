import { useEffect, useState } from 'react'
import { fetchAll } from '../config/api'

/**
 * Nạp toàn bộ một danh sách để làm lựa chọn trong form (công ty, vai trò, quyền).
 * Không có quyền xem danh sách đó thì trả mảng rỗng kèm `failed` để form báo cho người dùng.
 */
export default function useOptions(resource) {
  const [state, setState] = useState({ items: [], loading: true, failed: false })
  useEffect(() => {
    let active = true
    fetchAll(resource)
      .then((items) => active && setState({ items, loading: false, failed: false }))
      .catch(() => active && setState({ items: [], loading: false, failed: true }))
    return () => {
      active = false
    }
  }, [resource])
  return state
}
