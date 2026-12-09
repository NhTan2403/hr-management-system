import { useCallback, useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import Button from '../components/Button'
import { ErrorMessage, FullPageMessage, Loading } from '../components/States'
import { errorMessage, http } from '../config/api'
import { CONTRACT_TYPE_LABELS, GENDER_LABELS, formatDate, formatMoney } from '../config/format'

const TITLES = { PROBATION: 'HỢP ĐỒNG THỬ VIỆC', FIXED_TERM: 'HỢP ĐỒNG LAO ĐỘNG', INDEFINITE: 'HỢP ĐỒNG LAO ĐỘNG' }

function Line({ label, children }) {
  return (
    <p className="flex gap-2">
      <span className="shrink-0">{label}:</span>
      <span className="font-medium">{children || '................................................'}</span>
    </p>
  )
}

function dateWords(iso) {
  if (!iso) return 'ngày ...... tháng ...... năm ........'
  const [y, m, d] = iso.split('-')
  return `ngày ${d} tháng ${m} năm ${y}`
}

/**
 * Bản in hợp đồng (khổ A4) theo mẫu chung; trình duyệt "In" → "Lưu thành PDF" để có tệp PDF.
 * mine: nhân viên in hợp đồng của chính mình (/contracts/:id/print), ngược lại là trang quản trị.
 */
export default function ContractPrintPage({ mine = false }) {
  const { id } = useParams()
  const [state, setState] = useState({ loading: true })

  const load = useCallback(async () => {
    setState({ loading: true })
    try {
      let contract
      let person
      if (mine) {
        contract = (await http.get('/api/me/contracts')).data.find((c) => String(c.id) === id)
        if (!contract) {
          setState({ notFound: true })
          return
        }
        person = (await http.get('/api/me/profile')).data
      } else {
        contract = (await http.get(`/api/contracts/${id}`)).data
        person = (await http.get(`/api/users/${contract.employee.id}`)).data
      }
      let company = person.company
      if (company) {
        company = await http.get(`/api/companies/${company.id}`).then((r) => r.data).catch(() => company)
      }
      setState({ contract, person, company })
      document.title = `${contract.contractNo} – ${person.name}`
    } catch (e) {
      if (e.response?.status === 404) setState({ notFound: true })
      else setState({ error: errorMessage(e) })
    }
  }, [id, mine])

  useEffect(() => { load() }, [load])

  if (state.loading) return <Loading text="Đang chuẩn bị bản in…" />
  if (state.notFound) return <FullPageMessage code={404} title="Không tìm thấy hợp đồng" />
  if (state.error) return <div className="mx-auto max-w-xl p-6"><ErrorMessage message={state.error} onRetry={load} /></div>

  const { contract: c, person: p, company } = state
  const probation = c.type === 'PROBATION'

  return (
    <div className="min-h-dvh bg-slate-100 py-6 print:bg-white print:py-0">
      <div className="mx-auto mb-4 flex max-w-[210mm] flex-wrap items-center justify-between gap-2 px-4 print:hidden">
        <p className="text-sm text-slate-600">Bản xem trước. Chọn "Lưu thành PDF" trong hộp thoại in để có tệp PDF.</p>
        <div className="flex gap-2">
          <Button variant="secondary" onClick={() => window.close()}>Đóng</Button>
          <Button onClick={() => window.print()}>In / lưu PDF</Button>
        </div>
      </div>

      <article className="mx-auto max-w-[210mm] bg-white px-[18mm] py-[16mm] font-serif text-[13.5px] leading-relaxed text-black shadow print:max-w-none print:p-0 print:shadow-none">
        <header className="grid grid-cols-2 gap-4 text-center">
          <div>
            <p className="font-bold uppercase">{company?.name || 'Tên đơn vị'}</p>
            <p>Số: {c.contractNo}</p>
          </div>
          <div>
            <p className="font-bold">CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM</p>
            <p className="font-bold underline underline-offset-4">Độc lập – Tự do – Hạnh phúc</p>
          </div>
        </header>

        <h1 className="mt-8 text-center text-xl font-bold">{TITLES[c.type]}</h1>
        <p className="text-center italic">({CONTRACT_TYPE_LABELS[c.type]})</p>
        <p className="mt-4 italic">Căn cứ Bộ luật Lao động ngày 20 tháng 11 năm 2019 và các văn bản hướng dẫn thi hành;</p>
        <p className="italic">Hôm nay, {dateWords(c.signedDate)}, chúng tôi gồm:</p>

        <section className="mt-4 space-y-1">
          <p className="font-bold">BÊN A – NGƯỜI SỬ DỤNG LAO ĐỘNG</p>
          <Line label="Tên đơn vị">{company?.name}</Line>
          <Line label="Địa chỉ">{company?.address}</Line>
          <Line label="Đại diện">{null}</Line>
          <Line label="Chức vụ">{null}</Line>
        </section>

        <section className="mt-4 space-y-1">
          <p className="font-bold">BÊN B – NGƯỜI LAO ĐỘNG</p>
          <Line label="Họ và tên">{p.name}</Line>
          <div className="grid grid-cols-2 gap-x-4">
            <Line label="Ngày sinh">{p.dateOfBirth && formatDate(p.dateOfBirth)}</Line>
            <Line label="Giới tính">{GENDER_LABELS[p.gender]}</Line>
          </div>
          <Line label="Số CCCD">{p.idNumber && `${p.idNumber}${p.idIssueDate ? `, cấp ngày ${formatDate(p.idIssueDate)}` : ''}${p.idIssuePlace ? ` tại ${p.idIssuePlace}` : ''}`}</Line>
          <Line label="Địa chỉ">{p.address}</Line>
          <Line label="Mã số thuế">{p.taxCode}</Line>
        </section>

        <p className="mt-4">Hai bên thỏa thuận ký kết hợp đồng với các điều khoản sau:</p>

        <section className="mt-3 space-y-1">
          <p className="font-bold">Điều 1. Thời hạn và công việc</p>
          <p>– Loại hợp đồng: {CONTRACT_TYPE_LABELS[c.type].toLowerCase()}.</p>
          <p>– Thời hạn: từ {formatDate(c.startDate)}{c.endDate ? ` đến hết ${formatDate(c.endDate)}` : ', không xác định thời hạn'}.</p>
          <p>– Chức danh: {c.position?.name || p.position?.name || '................................'}; bộ phận: {p.department?.name || '................................'}.</p>
          <p>– Địa điểm làm việc: {company?.address || 'theo phân công của Bên A'}.</p>
        </section>

        <section className="mt-3 space-y-1">
          <p className="font-bold">Điều 2. Tiền lương và phụ cấp</p>
          <p>– Mức lương{probation ? ' thử việc' : ''}: <b>{formatMoney(c.salary)}</b>/tháng.</p>
          <p>– Phụ cấp: {c.allowance ? `${formatMoney(c.allowance)}/tháng` : 'không có'}.</p>
          <p>– Hình thức trả lương: chuyển khoản vào tài khoản của Bên B, mỗi tháng một lần.</p>
          {!probation && <p>– Bên B được đóng bảo hiểm xã hội, bảo hiểm y tế, bảo hiểm thất nghiệp theo quy định.</p>}
        </section>

        <section className="mt-3 space-y-1">
          <p className="font-bold">Điều 3. Thời giờ làm việc, nghỉ ngơi</p>
          <p>– Làm việc 8 giờ/ngày, từ thứ Hai đến thứ Sáu.</p>
          <p>– Nghỉ lễ, Tết, nghỉ hằng năm và nghỉ việc riêng theo Bộ luật Lao động và nội quy của Bên A.</p>
        </section>

        <section className="mt-3 space-y-1">
          <p className="font-bold">Điều 4. Quyền và nghĩa vụ của hai bên</p>
          <p>– Bên B hoàn thành công việc được giao, chấp hành nội quy, bảo mật thông tin của Bên A.</p>
          <p>– Bên A trả lương đầy đủ, đúng hạn; bảo đảm điều kiện làm việc an toàn cho Bên B.</p>
          {probation && <p>– Kết thúc thời gian thử việc, Bên A thông báo kết quả; nếu đạt yêu cầu, hai bên ký hợp đồng lao động.</p>}
        </section>

        <section className="mt-3 space-y-1">
          <p className="font-bold">Điều 5. Điều khoản thi hành</p>
          <p>Hợp đồng lập thành hai bản có giá trị như nhau, mỗi bên giữ một bản, có hiệu lực từ ngày {formatDate(c.startDate)}.</p>
          {c.note && !c.note.startsWith('Lý do chấm dứt') && <p>Ghi chú: {c.note.split('\n')[0]}</p>}
        </section>

        <footer className="mt-10 grid grid-cols-2 gap-4 text-center">
          <div>
            <p className="font-bold">NGƯỜI LAO ĐỘNG</p>
            <p className="italic">(Ký, ghi rõ họ tên)</p>
            <p className="mt-20 font-bold">{p.name}</p>
          </div>
          <div>
            <p className="font-bold">NGƯỜI SỬ DỤNG LAO ĐỘNG</p>
            <p className="italic">(Ký, ghi rõ họ tên, đóng dấu)</p>
          </div>
        </footer>
      </article>
    </div>
  )
}
