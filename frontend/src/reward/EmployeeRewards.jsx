import { useCallback, useEffect, useState } from 'react'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { errorMessage, http } from '../config/api'
import { formatDate, formatMoney } from '../config/format'
import { Card } from '../profile/ProfileView'
import { monthText, RewardKindBadge } from './RewardPage'

/** Tab "Khen thưởng" trong hồ sơ (quản trị: theo nhân viên; "Của tôi": mine). */
export default function EmployeeRewards({ employee, mine = false }) {
  const [items, setItems] = useState(null)
  const [error, setError] = useState('')
  const load = useCallback(async () => {
    setError('')
    try {
      const { data } = mine ? await http.get('/api/me/rewards')
        : await http.get('/api/rewards', { params: { userId: employee.id, size: 100, sort: 'decisionDate,desc' } })
      setItems(mine ? data : data.result)
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [mine, employee?.id])
  useEffect(() => { load() }, [load])

  return (
    <Card title="Khen thưởng & vi phạm">
      {error && <ErrorMessage message={error} onRetry={load} />}
      {!error && !items && <Loading />}
      {items && items.length === 0 && <EmptyState title="Chưa có khen thưởng hay vi phạm nào" />}
      {items && items.length > 0 && (
        <ul className="divide-y divide-slate-200">
          {items.map((r) => (
            <li key={r.id} className="flex flex-wrap items-start justify-between gap-2 py-3 first:pt-0 last:pb-0">
              <div className="min-w-0">
                <p className="flex flex-wrap items-center gap-2"><RewardKindBadge kind={r.kind} /><span className="font-medium">{r.title}</span></p>
                <p className="mt-0.5 text-sm text-slate-500">Quyết định {formatDate(r.decisionDate)}{r.description && ` · ${r.description}`}</p>
              </div>
              <p className="text-right text-sm tabular-nums">
                {r.amount ? <span className={r.kind === 'REWARD' ? 'text-emerald-700' : 'text-red-700'}>{r.kind === 'REWARD' ? '+' : '−'} {formatMoney(r.amount)}</span> : <span className="text-slate-400">Không có tiền</span>}
                {r.payrollMonth && <span className="block text-xs text-slate-500">Lương tháng {monthText(r.payrollMonth)}</span>}
              </p>
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}
