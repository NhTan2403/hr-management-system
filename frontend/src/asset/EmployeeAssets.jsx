import { useCallback, useEffect, useState } from 'react'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { errorMessage, http } from '../config/api'
import { formatDate, formatMoney } from '../config/format'
import { Card } from '../profile/ProfileView'
import { RETURN_LABELS } from './AssetParts'

/** Tab "Tài sản" trong hồ sơ (quản trị: theo nhân viên; "Của tôi": mine). Đang giữ lên trước. */
export default function EmployeeAssets({ employee, mine = false }) {
  const [items, setItems] = useState(null)
  const [error, setError] = useState('')
  const load = useCallback(async () => {
    setError('')
    try {
      const { data } = mine ? await http.get('/api/me/assets') : await http.get('/api/assets/assignments', { params: { userId: employee.id } })
      setItems(data)
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [mine, employee?.id])
  useEffect(() => { load() }, [load])
  const holding = items?.filter((x) => !x.returnedDate) || []

  return (
    <Card title="Tài sản được cấp">
      {error && <ErrorMessage message={error} onRetry={load} />}
      {!error && !items && <Loading />}
      {items && items.length === 0 && <EmptyState title="Chưa được cấp tài sản nào" />}
      {items && items.length > 0 && (
        <>
          <p className="mb-3 text-sm text-slate-600">
            {holding.length ? <>Đang giữ <b>{holding.length}</b> tài sản, nguyên giá {formatMoney(holding.reduce((s, x) => s + x.asset.value, 0))}.</> : 'Không còn giữ tài sản nào.'}
          </p>
          <ul className="divide-y divide-slate-200">
            {items.map((x) => (
              <li key={x.id} className="flex flex-wrap items-start justify-between gap-2 py-3 first:pt-0 last:pb-0">
                <div className="min-w-0">
                  <p className="font-medium">{x.asset.name}</p>
                  <p className="text-xs text-slate-500">{[x.asset.code, x.asset.category, x.asset.serialNo && `SN ${x.asset.serialNo}`].filter(Boolean).join(' · ')}</p>
                  {x.note && <p className="mt-0.5 text-xs whitespace-pre-line text-slate-600">{x.note}</p>}
                </div>
                <p className="text-right text-sm">
                  {x.returnedDate
                    ? <span className="text-slate-500">Đã trả {formatDate(x.returnedDate)}<span className="block text-xs">{RETURN_LABELS[x.returnCondition]}</span></span>
                    : <span className="font-medium text-sky-700">Đang giữ</span>}
                  <span className="block text-xs text-slate-500">Nhận {formatDate(x.assignedDate)}</span>
                </p>
              </li>
            ))}
          </ul>
          {mine && holding.length > 0 && <p className="mt-3 text-xs text-slate-500">Khi nghỉ việc, bạn cần bàn giao lại toàn bộ tài sản đang giữ cho Phòng nhân sự.</p>}
        </>
      )}
    </Card>
  )
}
