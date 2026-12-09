import { useCallback, useEffect, useState } from 'react'
import { useAuth } from '../auth/AuthContext'
import Button from '../components/Button'
import { ConfirmDialog } from '../components/Modal'
import { EmptyState, ErrorMessage, Loading } from '../components/States'
import { useToast } from '../components/Toast'
import { errorMessage, http } from '../config/api'
import { DECISION_TYPE_LABELS, formatDate } from '../config/format'
import { Card } from '../profile/ProfileView'
import { ChangeSummary, DecisionFormModal, DecisionStatusBadge, ReviewModal, SalaryChart } from './DecisionParts'

/**
 * Tab "Quá trình công tác" trong hồ sơ: quyết định nhân sự và biểu đồ lương.
 * - employee: trang quản trị (đề xuất / duyệt ngay tại đây theo quyền)
 * - mine: trang "Của tôi" (tự đề xuất, rút đề xuất do mình lập)
 * onChanged: hồ sơ cần tải lại (quyết định vừa áp dụng đổi phòng, vị trí, lương)
 */
export default function EmployeeDecisions({ employee, mine = false, onChanged }) {
  const { can, user, superAdmin } = useAuth()
  const toast = useToast()
  const canSeeSalary = mine || superAdmin || can('POST', '/api/users')
  const [items, setItems] = useState(null)
  const [salary, setSalary] = useState(null)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    setError('')
    try {
      const list = mine ? await http.get('/api/me/decisions')
        : await http.get('/api/decisions', { params: { userId: employee.id, size: 100, sort: 'effectiveDate,desc' } })
      setItems(mine ? list.data : list.data.result)
      if (canSeeSalary) {
        const s = await http.get(mine ? '/api/me/salary-history' : `/api/users/${employee.id}/salary-history`)
        setSalary(s.data)
      }
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [mine, employee?.id, canSeeSalary])

  useEffect(() => { load() }, [load])

  const [proposing, setProposing] = useState(false)
  const [reviewing, setReviewing] = useState(null)
  const [withdrawing, setWithdrawing] = useState(null)
  const [busy, setBusy] = useState(false)
  const [withdrawError, setWithdrawError] = useState('')
  const canPropose = mine || (can('POST', '/api/decisions') && employee.status !== 'RESIGNED' && employee.id !== user.id)
  const canReview = !mine && can('PUT', '/api/decisions/0/approve')
  const changed = () => { load(); onChanged?.() }

  async function withdraw() {
    setBusy(true)
    setWithdrawError('')
    try {
      await http.delete(`/api/me/decisions/${withdrawing.id}`)
      setWithdrawing(null)
      toast('Đã rút đề xuất.')
      load()
    } catch (e) {
      setWithdrawError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-4">
      <Card title={mine ? 'Quyết định về tôi' : 'Quyết định nhân sự'}
        action={canPropose && <Button size="sm" variant="secondary" onClick={() => setProposing(true)}>{mine ? '+ Đề xuất cho bản thân' : '+ Đề xuất'}</Button>}>
        {error && <ErrorMessage message={error} onRetry={load} />}
        {!error && !items && <Loading text="Đang tải quyết định…" />}
        {items && items.length === 0 && (
          <EmptyState title="Chưa có quyết định nào" description={mine ? 'Bạn có thể đề xuất tăng lương, điều chuyển cho bản thân; Phòng nhân sự sẽ xem xét.' : undefined} />
        )}
        {items && items.length > 0 && (
          <ol className="relative space-y-4 border-l border-slate-200 pl-5">
            {items.map((d) => (
              <li key={d.id} className="relative">
                <span className={`absolute top-1.5 -left-[25px] size-2.5 rounded-full ring-4 ring-white ${d.status === 'APPLIED' ? 'bg-emerald-500' : d.status === 'REJECTED' ? 'bg-slate-300' : 'bg-amber-500'}`} aria-hidden="true" />
                <p className="flex flex-wrap items-center gap-2">
                  <span className="font-medium">{DECISION_TYPE_LABELS[d.type]}</span>
                  <DecisionStatusBadge status={d.status} />
                  <span className="text-sm text-slate-500">hiệu lực {formatDate(d.effectiveDate)}{d.decisionNo && ` · ${d.decisionNo}`}</span>
                </p>
                <div className="mt-1"><ChangeSummary d={d} /></div>
                <p className="mt-1 text-sm text-slate-600">{d.reason}</p>
                <p className="text-xs text-slate-400">
                  Đề xuất: {d.proposedBy?.name}{d.reviewedBy && ` · Xử lý: ${d.reviewedBy.name}`}{d.reviewNote && ` — “${d.reviewNote}”`}
                </p>
                <div className="mt-1 flex gap-1">
                  {canReview && d.status === 'PENDING' && d.employee.id !== user.id && (
                    <>
                      <Button size="sm" variant="ghost" className="text-emerald-700" onClick={() => setReviewing({ d, approve: true })}>Duyệt</Button>
                      <Button size="sm" variant="ghost" className="text-red-600" onClick={() => setReviewing({ d, approve: false })}>Từ chối</Button>
                    </>
                  )}
                  {mine && d.status === 'PENDING' && d.proposedBy?.id === user.id && (
                    <Button size="sm" variant="ghost" className="text-red-600" onClick={() => { setWithdrawError(''); setWithdrawing(d) }}>Rút đề xuất</Button>
                  )}
                </div>
              </li>
            ))}
          </ol>
        )}
      </Card>

      {canSeeSalary && (
        <Card title="Lương theo thời gian">
          {salary ? <SalaryChart points={salary} /> : !error && <Loading text="Đang tải lịch sử lương…" />}
        </Card>
      )}

      <DecisionFormModal open={proposing} employee={mine ? null : employee} self={mine} onClose={() => setProposing(false)}
        onSaved={() => { setProposing(false); load() }} />
      <ReviewModal reviewing={reviewing} onClose={() => setReviewing(null)} onDone={() => { setReviewing(null); changed() }} />
      <ConfirmDialog open={withdrawing !== null} title="Rút đề xuất?" confirmText="Rút đề xuất"
        message={withdrawing ? `Đề xuất ${DECISION_TYPE_LABELS[withdrawing.type].toLowerCase()} hiệu lực ${formatDate(withdrawing.effectiveDate)} sẽ bị xóa.` : ''}
        busy={busy} error={withdrawError} onConfirm={withdraw} onClose={() => setWithdrawing(null)} />
    </div>
  )
}
