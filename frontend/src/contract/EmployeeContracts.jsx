import { useCallback, useEffect, useState } from 'react'
import { useAuth } from '../auth/AuthContext'
import Button from '../components/Button'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { errorMessage, http } from '../config/api'
import { CONTRACT_TYPE_LABELS, formatMoney } from '../config/format'
import { Card } from '../profile/ProfileView'
import { ContractDetailModal, ContractFormModal, ContractStatusBadge, DaysLeft, termText } from './ContractParts'

/**
 * Tab "Hợp đồng" trong hồ sơ.
 * - employee: hồ sơ ở trang quản trị (Phòng nhân sự lập / kích hoạt / chấm dứt ngay tại đây)
 * - mine: trang "Của tôi" — chỉ xem và in hợp đồng của mình
 * onChanged: hồ sơ cần tải lại (lương, chức danh có thể vừa đổi theo hợp đồng)
 */
export default function EmployeeContracts({ employee, mine = false, onChanged }) {
  const { can } = useAuth()
  const [items, setItems] = useState(null)
  const [error, setError] = useState('')
  const [detail, setDetail] = useState(null)
  const [form, setForm] = useState(null)

  const load = useCallback(async () => {
    setError('')
    try {
      const { data } = mine
        ? await http.get('/api/me/contracts')
        : await http.get('/api/contracts', { params: { userId: employee.id, size: 100, sort: 'startDate,desc' } })
      setItems(mine ? data : data.result)
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [employee?.id, mine])

  useEffect(() => { load() }, [load])

  const canCreate = !mine && can('POST', '/api/contracts') && employee.status !== 'RESIGNED'
  const changed = (c) => {
    setDetail(c)
    load()
    onChanged?.()
  }

  return (
    <Card
      title="Hợp đồng lao động"
      action={canCreate && <Button size="sm" variant="secondary" onClick={() => setForm({})}>+ Lập hợp đồng</Button>}
    >
      {error && <ErrorMessage message={error} onRetry={load} />}
      {!error && !items && <Loading text="Đang tải hợp đồng…" />}
      {items && items.length === 0 && (
        <EmptyState
          title={mine ? 'Bạn chưa có hợp đồng lao động nào' : 'Chưa có hợp đồng'}
          description={mine ? 'Liên hệ Phòng nhân sự nếu bạn đã ký hợp đồng.' : 'Lập hợp đồng để lương và chức danh trong hồ sơ lấy theo hợp đồng.'}
        />
      )}
      {items && items.length > 0 && (
        <ul className="divide-y divide-slate-200">
          {items.map((c) => (
            <li key={c.id} className="flex flex-wrap items-center gap-x-4 gap-y-1 py-3 first:pt-0 last:pb-0">
              <div className="min-w-0 flex-1">
                <p className="flex flex-wrap items-center gap-2">
                  {mine
                    ? <span className="font-medium">{c.contractNo}</span>
                    : <button type="button" onClick={() => setDetail(c)} className="font-medium text-brand-700 hover:underline focus-visible:outline-2 focus-visible:outline-brand-600">{c.contractNo}</button>}
                  <ContractStatusBadge status={c.status} />
                  <span className="text-sm text-slate-500">{CONTRACT_TYPE_LABELS[c.type]}</span>
                </p>
                <p className="mt-0.5 text-sm text-slate-600">
                  {termText(c)} · {c.position?.name ? `${c.position.name} · ` : ''}Lương {formatMoney(c.salary)}
                  {c.allowance ? `, phụ cấp ${formatMoney(c.allowance)}` : ''}
                </p>
              </div>
              <span className="text-sm"><DaysLeft contract={c} /></span>
              {mine && (
                <a href={`/contracts/${c.id}/print`} target="_blank" rel="noreferrer" className="text-sm font-medium text-brand-700 hover:underline">In / lưu PDF</a>
              )}
            </li>
          ))}
        </ul>
      )}

      {!mine && (
        <>
          <ContractDetailModal
            contract={detail}
            onClose={() => setDetail(null)}
            onEdit={(c) => { setDetail(null); setForm({ contract: c }) }}
            onChanged={changed}
          />
          <ContractFormModal
            open={form !== null}
            contract={form?.contract}
            employee={employee}
            onClose={() => setForm(null)}
            onSaved={(c) => { setForm(null); changed(c) }}
          />
        </>
      )}
    </Card>
  )
}
