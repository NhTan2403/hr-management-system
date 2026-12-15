import { useMemo } from 'react'
import { useAuth } from '../auth/AuthContext'
import useOptions from './useOptions'

/**
 * Phòng ban để làm bộ lọc theo phạm vi dữ liệu của người đang xem. Phòng nhân sự / quản trị viên (toàn quyền dữ liệu,
 * tức được thêm nhân sự) thấy mọi phòng; Trưởng phòng chỉ thấy phòng mình quản lý và các phòng con — khớp với phạm vi
 * máy chủ trả về, để không có lựa chọn nào luôn ra danh sách trống.
 */
export default function useScopedDepartments() {
  const { user, superAdmin, can } = useAuth()
  const all = useOptions('/api/departments')
  const fullScope = superAdmin || can('POST', '/api/users')
  const items = useMemo(() => {
    if (fullScope || !user) return all.items
    const ids = new Set(all.items.filter((d) => d.manager?.id === user.id).map((d) => d.id))
    let added = true
    while (added) {
      added = false
      for (const d of all.items) {
        if (!ids.has(d.id) && d.parent && ids.has(d.parent.id)) {
          ids.add(d.id)
          added = true
        }
      }
    }
    return all.items.filter((d) => ids.has(d.id))
  }, [all.items, fullScope, user])
  return { ...all, items }
}
