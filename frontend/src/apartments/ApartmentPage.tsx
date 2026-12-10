import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError } from '../api'
import { apartmentApi, emptyFilters, validateDraft, type Apartment, type ApartmentDraft, type ApartmentPage as Page } from './apartmentApi'
import './apartments.css'

const emptyDraft = { apartmentNumber: '', floor: '', area: '' }
function message(error: unknown) { return error instanceof Error ? error.message : 'Không thể thực hiện yêu cầu.' }

export default function ApartmentPage() {
  const [data, setData] = useState<Page | null>(null)
  const [page, setPage] = useState(0)
  const [filterDraft, setFilterDraft] = useState(emptyFilters)
  const [filters, setFilters] = useState(emptyFilters)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [draft, setDraft] = useState<ApartmentDraft>(emptyDraft)
  const [editing, setEditing] = useState<Apartment | null>(null)
  const [formOpen, setFormOpen] = useState(false)
  const [fields, setFields] = useState<Record<string, string>>({})
  const [formError, setFormError] = useState('')
  const [busy, setBusy] = useState(false)
  const [deleting, setDeleting] = useState<Apartment | null>(null)
  const [deleteError, setDeleteError] = useState('')
  const dialog = useRef<HTMLDialogElement>(null)
  const firstInput = useRef<HTMLInputElement>(null)
  const loadSequence = useRef(0)
  const submitting = useRef(false)

  const load = useCallback(async (signal?: AbortSignal) => {
    if (signal?.aborted) return
    const sequence = ++loadSequence.current
    setLoading(true); setError('')
    try {
      const result = await apartmentApi.list(page, signal, filters)
      if (sequence === loadSequence.current && !signal?.aborted) setData(result)
    } catch (cause) { if (sequence === loadSequence.current && !signal?.aborted) setError(message(cause)) }
    finally { if (sequence === loadSequence.current && !signal?.aborted) setLoading(false) }
  }, [page, filters])
  useEffect(() => {
    const controller = new AbortController()
    void Promise.resolve().then(() => load(controller.signal))
    return () => controller.abort()
  }, [load])
  useEffect(() => { if (formOpen) firstInput.current?.focus() }, [formOpen, editing])
  useEffect(() => { if (deleting) dialog.current?.showModal(); else dialog.current?.close() }, [deleting])

  function openForm(value: Apartment | null) {
    setEditing(value); setDraft(value ? { apartmentNumber: value.apartmentNumber ?? '', floor: String(value.floor), area: value.area } : emptyDraft)
    setFields({}); setFormError(''); setNotice(''); setFormOpen(true)
  }
  async function save(event: FormEvent) {
    event.preventDefault()
    if (submitting.current) return
    const nextFields = validateDraft(draft)
    setFields(nextFields); setFormError('')
    if (Object.keys(nextFields).length) return
    submitting.current = true; setBusy(true)
    try {
      if (editing) await apartmentApi.update(editing, draft); else await apartmentApi.create(draft)
      setFormOpen(false); setNotice(editing ? 'Đã cập nhật căn hộ.' : 'Đã thêm căn hộ.'); await load()
    } catch (cause) {
      setFormError(message(cause))
      if (cause instanceof ApiError) setFields(Object.fromEntries(cause.fields.map(field => [field.field, field.message])))
    } finally { submitting.current = false; setBusy(false) }
  }
  async function reloadEditing() {
    if (!editing || busy) return
    setBusy(true)
    try { openForm(await apartmentApi.get(editing.id)) } catch (cause) { setFormError(message(cause)) }
    finally { setBusy(false) }
  }
  async function deactivate() {
    if (!deleting || submitting.current) return
    submitting.current = true; setBusy(true); setDeleteError('')
    try {
      await apartmentApi.deactivate(deleting); setDeleting(null); setNotice('Đã ngừng sử dụng căn hộ. Thông tin được giữ lại.'); await load()
    } catch (cause) { setDeleteError(message(cause)) }
    finally { submitting.current = false; setBusy(false) }
  }

  return <section className="apartments" aria-labelledby="apartments-title">
    <div className="apartment-heading"><div><p className="eyebrow">DÂN CƯ · CĂN HỘ</p><h1 id="apartments-title">Quản lý căn hộ</h1><p>Thông tin căn hộ và diện tích phục vụ quản lý chung cư.</p></div>
      <button className="primary" onClick={() => openForm(null)} disabled={loading || !!error || busy}>Thêm căn hộ</button></div>
    {notice && <p className="success" role="status">{notice}</p>}
    {error && <div className="alert" role="alert"><p>{error}</p><button onClick={() => void load()}>Thử lại</button></div>}
      <form className="apartment-card" onFocus={() => setNotice('')} onSubmit={event => { event.preventDefault(); setNotice(''); setPage(0); setFilters({ ...filterDraft }) }}>
      <h2>Tìm kiếm căn hộ</h2>
      <div className="apartment-filters">
        {([['apartmentNumber', 'Số căn hộ'], ['floor', 'Tầng'], ['minArea', 'Diện tích từ (m²)'], ['maxArea', 'Diện tích đến (m²)']] as const).map(([key, label]) => <label key={key}>{label}<input value={filterDraft[key]} onChange={event => setFilterDraft({ ...filterDraft, [key]: event.target.value })} /></label>)}
        <label>Trạng thái<select value={filterDraft.status} onChange={event => setFilterDraft({ ...filterDraft, status: event.target.value })}><option value="">Tất cả</option><option value="ACTIVE">Đang sử dụng</option><option value="INACTIVE">Ngừng sử dụng</option></select></label>
      </div>
          <div className="form-actions"><button type="submit">Tìm kiếm</button><button type="button" onClick={() => { setNotice(''); setPage(0); setFilterDraft(emptyFilters); setFilters({ ...emptyFilters }) }}>Xóa bộ lọc</button></div>
    </form>
    <div className={formOpen ? 'apartment-grid with-form' : 'apartment-grid'}>
      <section className="apartment-card" aria-label="Danh sách căn hộ" aria-busy={loading}>
        <div className="card-heading"><h2>Danh sách căn hộ</h2><span>{data?.totalElements ?? 0} căn hộ</span></div>
        {loading ? <p role="status">Đang tải danh sách…</p> : !error && data?.items.length === 0 ? <p className="empty">Chưa có căn hộ trong danh sách này.</p> : !error && <>
          <div className="table-scroll"><table><thead><tr><th scope="col">Số căn hộ</th><th scope="col">Tầng</th><th scope="col">Diện tích (m²)</th><th scope="col">Trạng thái</th><th scope="col">Thao tác</th></tr></thead>
            <tbody>{data?.items.map(value => <tr key={value.id} data-code={value.apartmentNumber ?? ''}><th scope="row">{value.apartmentNumber ?? 'Chưa cập nhật'}</th><td>{value.floor}</td><td>{value.area}</td>
              <td><span className={`badge ${value.status.toLowerCase()}`}>{value.status === 'ACTIVE' ? 'Đang sử dụng' : 'Ngừng sử dụng'}</span></td>
              <td><div className="row-actions"><button onClick={() => openForm(value)} disabled={value.status !== 'ACTIVE' || busy} aria-label={`Sửa căn hộ ${value.apartmentNumber ?? ''}`}>Sửa</button>
                <button className="danger-link" onClick={() => { setDeleteError(''); setDeleting(value) }} disabled={value.status !== 'ACTIVE' || busy} aria-label={`Ngừng sử dụng căn hộ ${value.apartmentNumber ?? ''}`}>Ngừng sử dụng</button></div></td></tr>)}</tbody></table></div>
          <nav className="pagination" aria-label="Phân trang căn hộ"><button onClick={() => setPage(page - 1)} disabled={page === 0 || busy}>Trang trước</button><span>Trang {page + 1} / {Math.max(1, data?.totalPages ?? 1)}</span><button onClick={() => setPage(page + 1)} disabled={!data || page + 1 >= data.totalPages || busy}>Trang sau</button></nav>
        </>}
      </section>
      {formOpen && <section className="apartment-card form-card" aria-labelledby="form-title"><h2 id="form-title">{editing ? 'Sửa căn hộ' : 'Thêm căn hộ'}</h2>
        <form onSubmit={save} noValidate>
          {formError && <div className="alert" role="alert"><p>{formError}</p>{editing && <button type="button" disabled={busy} onClick={() => void reloadEditing()}>Tải lại bản mới</button>}</div>}
          {(['apartmentNumber', 'floor', 'area'] as const).map((key, index) => <div className="field" key={key}>
            <label htmlFor={`apartment-${key}`}>{key === 'apartmentNumber' ? 'Số căn hộ' : key === 'floor' ? 'Tầng' : 'Diện tích (m²)'}</label>
            <input id={`apartment-${key}`} name={key} ref={index === 0 ? firstInput : undefined} value={draft[key]} required disabled={busy}
              inputMode={key === 'floor' ? 'numeric' : key === 'area' ? 'decimal' : 'text'} maxLength={key === 'apartmentNumber' ? 32 : key === 'floor' ? 2 : 6}
              aria-invalid={!!fields[key]} aria-describedby={fields[key] ? `${key}-error` : `${key}-help`}
              onChange={event => setDraft({ ...draft, [key]: event.target.value })} />
            {fields[key] ? <p className="field-error" id={`${key}-error`}>{fields[key]}</p> : <p className="field-help" id={`${key}-help`}>{key === 'apartmentNumber' ? 'Chữ, số hoặc dấu gạch ngang.' : key === 'floor' ? 'Từ tầng 6 đến tầng 30.' : 'Từ 40 đến 350 m², tối đa 2 chữ số thập phân.'}</p>}
          </div>)}
          <div className="form-actions"><button className="primary" type="submit" disabled={busy}>{busy ? 'Đang lưu…' : 'Lưu căn hộ'}</button><button type="button" disabled={busy} onClick={() => setFormOpen(false)}>Hủy</button></div>
        </form></section>}
    </div>
    <dialog ref={dialog} onCancel={event => { if (busy) event.preventDefault(); else setDeleting(null) }} aria-labelledby="delete-title">
      <h2 id="delete-title">Ngừng sử dụng căn hộ {deleting?.apartmentNumber}?</h2><p>Thông tin căn hộ được giữ lại. Căn hộ đang được hộ gia đình sử dụng sẽ bị từ chối.</p>
      {deleteError && <p className="alert" role="alert">{deleteError}</p>}
      <div className="form-actions"><button className="danger" disabled={busy} onClick={() => void deactivate()}>{busy ? 'Đang xử lý…' : 'Xác nhận ngừng sử dụng'}</button><button disabled={busy} onClick={() => setDeleting(null)}>Hủy</button></div>
    </dialog>
  </section>
}
