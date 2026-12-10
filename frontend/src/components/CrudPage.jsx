import { useCallback, useEffect, useRef, useState } from 'react'
import { useAuth } from '../auth/AuthContext'
import { errorMessage, fieldErrors, http } from '../config/api'
import Button from './Button'
import DataTable, { Pagination } from './DataTable'
import Modal, { ConfirmDialog } from './Modal'
import { EmptyState } from './States'
import { useToast } from './Toast'

const PAGE_SIZE = 10

/**
 * Khung chung cho mọi trang quản lý: tìm kiếm, sắp xếp, phân trang, thêm/sửa trong hộp thoại, xóa có xác nhận.
 * Mỗi trang nghiệp vụ chỉ khai báo cột, các ô nhập và cách đổi dữ liệu.
 *
 * - resource: đường dẫn API, ví dụ "/api/employees"
 * - names: { singular: "nhân viên", title: "Nhân viên" }
 * - columns: cột của DataTable (không gồm cột thao tác)
 * - emptyValues, toValues(row), toPayload(values, editing): chuyển đổi giữa dòng dữ liệu và form
 * - Form: component nhận { values, set, errors, editing, row } và vẽ các ô nhập (row: dòng đang sửa, null khi thêm mới)
 * - rowLabel(row): tên hiển thị trong câu hỏi xác nhận xóa
 * - canDelete(row): trả false để ẩn nút Xóa của một dòng; canEdit(row): trả false để ẩn nút Sửa
 * - readOnly: chỉ xem (dùng ở giao diện nhân viên), ẩn mọi nút thêm/sửa/xóa
 * - onChanged(): gọi sau khi thêm / sửa / xóa thành công; summary: nội dung giữa tiêu đề và bảng (thẻ số liệu…)
 * - searchable: false để ẩn ô tìm kiếm (API không lọc theo từ khóa)
 * - refreshKey: đổi giá trị để tải lại danh sách (sau thao tác ngoài form, ví dụ cấp / thu hồi tài sản)
 * - params: tham số lọc thêm gửi kèm khi tải danh sách (ví dụ { year: 2026 }); toolbar: ô lọc thêm cạnh ô tìm kiếm
 */
export default function CrudPage({
  resource,
  names,
  description,
  columns,
  defaultSort = 'id,desc',
  searchPlaceholder,
  emptyValues,
  toValues,
  toPayload,
  Form,
  rowLabel,
  canDelete = () => true,
  canEdit = () => true,
  modalSize,
  readOnly = false,
  params: extraParams,
  toolbar,
  searchable = true,
  onChanged,
  summary,
  refreshKey,
}) {
  const { can } = useAuth()
  const toast = useToast()
  const canCreate = !readOnly && can('POST', resource)
  const canUpdate = !readOnly && can('PUT', `${resource}/0`)
  const canRemove = !readOnly && can('DELETE', `${resource}/0`)

  const [query, setQuery] = useState({ page: 1, keyword: '', sort: defaultSort })
  const [search, setSearch] = useState('')
  const [data, setData] = useState({ result: [], meta: null })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const requestId = useRef(0)

  const load = useCallback(async () => {
    const id = ++requestId.current
    setLoading(true)
    setError('')
    try {
      const params = { page: query.page, size: PAGE_SIZE, sort: query.sort, ...extraParams }
      if (query.keyword) params.keyword = query.keyword
      const response = await http.get(resource, { params })
      if (id !== requestId.current) return // đã có lần tải mới hơn
      // Xóa hết dòng ở trang cuối thì lùi về trang trước
      if (response.data.result.length === 0 && query.page > 1 && response.data.meta.pages < query.page) {
        setQuery((q) => ({ ...q, page: Math.max(response.data.meta.pages, 1) }))
        return
      }
      setData(response.data)
    } catch (e) {
      if (id === requestId.current) setError(errorMessage(e))
    } finally {
      if (id === requestId.current) setLoading(false)
    }
  }, [resource, query, extraParams, refreshKey]) // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    load()
  }, [load])

  // Gõ xong 350ms mới tìm, để không gọi API theo từng phím
  useEffect(() => {
    const timer = setTimeout(() => {
      setQuery((q) => (q.keyword === search.trim() ? q : { ...q, keyword: search.trim(), page: 1 }))
    }, 350)
    return () => clearTimeout(timer)
  }, [search])

  // ----- Thêm / sửa -----
  const [editing, setEditing] = useState(null) // null: đóng · {}: thêm mới · row: sửa
  const [values, setValues] = useState(emptyValues)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)
  const isEdit = Boolean(editing?.id)

  function openForm(row) {
    setEditing(row || {})
    setValues(row ? toValues(row) : emptyValues)
    setErrors({})
    setFormError('')
  }

  function set(name, value) {
    setValues((current) => ({ ...current, [name]: value }))
    setErrors((current) => (current[name] ? { ...current, [name]: undefined } : current))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setSaving(true)
    setFormError('')
    setErrors({})
    try {
      const payload = toPayload(values, isEdit)
      if (isEdit) await http.put(`${resource}/${editing.id}`, payload)
      else await http.post(resource, payload)
      setEditing(null)
      toast(isEdit ? `Đã lưu thay đổi ${names.singular}.` : `Đã thêm ${names.singular}.`)
      onChanged?.()
      if (isEdit || query.page === 1) await load()
      else setQuery((q) => ({ ...q, page: 1 }))
    } catch (e) {
      const byField = fieldErrors(e)
      setErrors(byField)
      // Lỗi đã hiện dưới từng ô thì không lặp lại ở cuối form
      setFormError(Object.keys(byField).length ? 'Vui lòng kiểm tra lại các ô được đánh dấu.' : errorMessage(e))
    } finally {
      setSaving(false)
    }
  }

  // ----- Xóa -----
  const [deleting, setDeleting] = useState(null)
  const [deleteError, setDeleteError] = useState('')
  const [removing, setRemoving] = useState(false)

  async function handleDelete() {
    setRemoving(true)
    setDeleteError('')
    try {
      await http.delete(`${resource}/${deleting.id}`)
      setDeleting(null)
      toast(`Đã xóa ${names.singular}.`)
      onChanged?.()
      await load()
    } catch (e) {
      setDeleteError(errorMessage(e))
    } finally {
      setRemoving(false)
    }
  }

  const actionColumn = {
    key: '_actions',
    header: <span className="sr-only">Thao tác</span>,
    className: 'text-right whitespace-nowrap',
    render: (row) => (
      <>
        {canUpdate && canEdit(row) && (
          <Button variant="ghost" size="sm" className="text-brand-700" onClick={() => openForm(row)}>
            Sửa
          </Button>
        )}
        {canRemove && canDelete(row) && (
          <Button variant="ghost" size="sm" className="text-red-600" onClick={() => { setDeleteError(''); setDeleting(row) }}>
            Xóa
          </Button>
        )}
      </>
    ),
  }
  const allColumns = canUpdate || canRemove ? [...columns, actionColumn] : columns
  const searching = Boolean(query.keyword)

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">{names.title}</h1>
          {description && <p className="mt-0.5 text-sm text-slate-500">{description}</p>}
        </div>
        {canCreate && <Button onClick={() => openForm(null)}>+ Thêm {names.singular}</Button>}
      </div>

      {summary}

      <section className="rounded-lg border border-slate-200 bg-white shadow-sm">
        <div className="flex flex-wrap items-center gap-3 border-b border-slate-200 p-3">
          {toolbar}
          {searchable && (
            <>
              <label className="sr-only" htmlFor="crud-search">
                Tìm kiếm
              </label>
              <input
                id="crud-search"
                type="search"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder={searchPlaceholder || `Tìm ${names.singular}…`}
                className="w-full rounded-md border border-slate-300 px-3 py-2 text-sm outline-none focus:border-brand-500 focus:ring-2 focus:ring-brand-200 sm:max-w-xs"
              />
            </>
          )}
        </div>
        <DataTable
          caption={`Danh sách ${names.singular}`}
          columns={allColumns}
          rows={data.result}
          loading={loading}
          error={error}
          onRetry={load}
          sort={query.sort}
          onSortChange={(sort) => setQuery((q) => ({ ...q, sort, page: 1 }))}
          empty={
            searching ? (
              <EmptyState
                title={`Không tìm thấy ${names.singular} nào khớp “${query.keyword}”`}
                action={<Button variant="secondary" onClick={() => setSearch('')}>Xóa từ khóa</Button>}
              />
            ) : (
              <EmptyState
                title={`Chưa có ${names.singular} nào`}
                description={canCreate ? `Bấm “Thêm ${names.singular}” để tạo mục đầu tiên.` : undefined}
                action={canCreate && <Button onClick={() => openForm(null)}>+ Thêm {names.singular}</Button>}
              />
            )
          }
        />
        <Pagination meta={data.meta} disabled={loading} onPageChange={(page) => setQuery((q) => ({ ...q, page }))} />
      </section>

      <Modal
        open={editing !== null}
        title={`${isEdit ? 'Sửa' : 'Thêm'} ${names.singular}`}
        onClose={() => setEditing(null)}
        busy={saving}
        size={modalSize}
      >
        <form onSubmit={handleSubmit} className="space-y-4" noValidate={false}>
          <Form values={values} set={set} errors={errors} editing={isEdit} row={isEdit ? editing : null} />
          {formError && (
            <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-700">
              {formError}
            </p>
          )}
          <div className="flex justify-end gap-2 pt-1">
            <Button variant="secondary" onClick={() => setEditing(null)} disabled={saving}>
              Hủy
            </Button>
            <Button type="submit" loading={saving} loadingText="Đang lưu…">
              {isEdit ? 'Lưu thay đổi' : `Thêm ${names.singular}`}
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={deleting !== null}
        title={`Xóa ${names.singular}?`}
        message={deleting ? `“${rowLabel(deleting)}” sẽ bị xóa và không khôi phục được.` : ''}
        confirmText={`Xóa ${names.singular}`}
        busy={removing}
        error={deleteError}
        onConfirm={handleDelete}
        onClose={() => setDeleting(null)}
      />
    </div>
  )
}
