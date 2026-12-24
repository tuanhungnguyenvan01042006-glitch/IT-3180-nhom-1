import { useEffect, useImperativeHandle, useRef, useState, type FormEvent, type Ref } from 'react'
import { ApiError, request } from '../api'
import './fees.css'
import FeeActionDialog from './FeeActionDialog'
import WorkspaceDialog from '../components/WorkspaceDialog'
import { feeActions } from './feeActions'

type FeeType = { id: number; code: string; name: string; mandatory: boolean; calculation_method: string; unit_price: number | null; active: boolean }
type Fee = { id: number; name: string; fee_type_id: number; type_name: string; mandatory: boolean; published: boolean; description: string | null; due_date: string | null; unit_price: number | null; period_month: string | null; starts_on: string | null; ends_on: string | null }
type Notice = { householdCode: string; apartmentNumber: string | null; area: string; unitPrice: string; amount: string; feeName: string; dueDate: string | null }
type Preview = { householdId: string; householdCode: string; area: string; unitPrice: string; amount: string }
export type FeeManagerHandle = { openCreate: () => void; openTypes: () => void; openActive: () => void }
export default function FeePage({ mode, ref, onUpdated, pendingOnly = false }: {
  mode: 'mandatory' | 'voluntary'; ref?: Ref<FeeManagerHandle>; onUpdated?: () => void | Promise<void>; pendingOnly?: boolean
}) {
  const [action, setAction] = useState<{ kind: 'publishVoluntary'; fee: Fee } | { kind: 'rename'; fee: Fee } | { kind: 'price'; type: FeeType } | { kind: 'delete'; fee: Fee } | { kind: 'publish'; preview: { id: number; fee: string; rows: Preview[] } } | null>(null)
  const [actionValue, setActionValue] = useState('')
  const [actionDueDate, setActionDueDate] = useState('')
  const [actionPrice, setActionPrice] = useState('')
  const [actionType, setActionType] = useState('')
  const [actionMonth, setActionMonth] = useState('')
  const [actionDescription, setActionDescription] = useState('')
  const [dueError, setDueError] = useState('')
  const [actionDueError, setActionDueError] = useState('')
  const [types, setTypes] = useState<FeeType[]>([])
  const [fees, setFees] = useState<Fee[]>([])
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [typeName, setTypeName] = useState('')
  const [modal, setModal] = useState<'types' | 'type' | 'fee' | 'search' | 'active' | 'preview' | 'notices' | null>(null)
  const dialog = useRef<HTMLDialogElement>(null)
  const actionReturn = useRef<'types' | 'active' | 'preview' | null>(null)
  const [typePrice, setTypePrice] = useState('7000')
  const kind = mode
  const [selected, setSelected] = useState('')
  const [name, setName] = useState('')
  const [month, setMonth] = useState('')
  const [dueDate, setDueDate] = useState('')
  const [unitPrice, setUnitPrice] = useState('')
  const [startsOn, setStartsOn] = useState('')
  const [endsOn, setEndsOn] = useState('')
  const [description, setDescription] = useState('')
  const [preview, setPreview] = useState<{ id: number; fee: string; rows: Preview[] } | null>(null)
  const [notices, setNotices] = useState<Notice[] | null>(null)
  const [filterMonth, setFilterMonth] = useState('')
  const [filterType, setFilterType] = useState('')
  const [today, setToday] = useState(() => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date()))
  const [listYear, setListYear] = useState(today.slice(0, 4))
  const [listMonth, setListMonth] = useState(today.slice(5, 7))
  useEffect(() => { const timer = window.setInterval(() => setToday(new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())), 60000); return () => window.clearInterval(timer) }, [])
  const [visibility, setVisibility] = useState<'active' | 'draft' | 'all'>(mode === 'mandatory' || pendingOnly ? 'all' : 'active')
  const [search, setSearch] = useState('')
  const [draftSearch, setDraftSearch] = useState('')
  const [draftMonth, setDraftMonth] = useState('')
  const [draftType, setDraftType] = useState('')
  const selectedType = types.find(t => String(t.id) === selected)
  const voluntary = mode === 'voluntary'
  useImperativeHandle(ref, () => ({ openCreate: () => { setError(''); setNotice(''); setDueError(''); setSelected(''); setName(''); setMonth(''); setDueDate(''); setUnitPrice(''); setDescription(''); setModal('fee') }, openTypes: () => { setError(''); setNotice(''); setModal('types') }, openActive: () => { setError(''); setNotice(''); setModal('active'); void refresh().catch(e => setError(e.message)) } }), [])
  useEffect(() => { if (modal && !['active', 'preview', 'notices'].includes(modal) && !dialog.current?.open) dialog.current?.showModal(); else if ((!modal || ['active', 'preview', 'notices'].includes(modal)) && dialog.current?.open) dialog.current.close() }, [modal, loading])
  async function refresh() { const [t, f] = await Promise.all([request<FeeType[]>('/api/fees/types'), request<Fee[]>('/api/fees')]); setTypes(t.filter(item => ['AREA', 'VOLUNTARY'].includes(item.calculation_method))); setFees(f) }
  useEffect(() => { void Promise.all([request<FeeType[]>('/api/fees/types'), request<Fee[]>('/api/fees')]).then(([t, f]) => { setTypes(t.filter(item => ['AREA', 'VOLUNTARY'].includes(item.calculation_method))); setFees(f) }).catch(e => setError(e.message)).finally(() => setLoading(false)) }, [])
  async function submit(action: () => Promise<void>) { setBusy(true); setError(''); setNotice(''); try { await action(); await refresh(); await onUpdated?.(); setAction(null); if (!voluntary && actionReturn.current) { setModal(actionReturn.current === 'preview' ? 'active' : actionReturn.current); actionReturn.current = null }; setNotice('Đã lưu thành công.') } catch (e) { setError(e instanceof Error ? e.message : 'Không thể lưu dữ liệu.') } finally { setBusy(false) } }
  function openAction(next: NonNullable<typeof action>, value = '') {
    setError(''); setNotice(''); setActionValue(value)
    if (next.kind === 'rename') { setActionDueDate(next.fee.due_date ?? ''); setActionPrice(String(next.fee.unit_price ?? '')); setActionType(String(next.fee.fee_type_id)); setActionMonth(next.fee.period_month?.slice(0, 7) ?? ''); setActionDescription(next.fee.description ?? ''); setActionDueError('') }
    if (!voluntary) { actionReturn.current = modal === 'types' ? 'types' : modal === 'preview' ? 'preview' : modal === 'active' ? 'active' : null; setModal(null) }
    setAction(next)
  }
  async function openPreview(fee: { id: number; name: string }) {
    setBusy(true); setError(''); setNotice('')
    try {
      const rows = await request<Preview[]>(`/api/fees/${fee.id}/preview`)
      setPreview({ id: fee.id, fee: fee.name, rows }); setModal('preview')
    } catch (e) { setError(e instanceof Error ? e.message : 'Không thể xem trước. Bản nháp vẫn được giữ trong danh sách khoản thu.') }
    finally { setBusy(false) }
  }
  function confirmAction(e: FormEvent) {
    e.preventDefault()
    if (!action || busy) return
    if (action.kind === 'rename' && action.fee.mandatory) {
      setActionDueError('')
      if (actionMonth && actionDueDate && actionDueDate < `${actionMonth}-01`) {
        setActionDueError('Hạn đóng không được trước tháng thu.'); return
      }
      if (!(e.currentTarget as HTMLFormElement).reportValidity()) return
    }
    void submit(async () => {
      if (action.kind === 'rename') {
        await feeActions.edit(action.fee.id, { name: actionValue.trim(), description: action.fee.mandatory ? actionDescription.trim() || null : action.fee.description, ...(action.fee.mandatory ? { dueDate: actionDueDate, unitPrice: actionPrice, feeTypeId: Number(actionType), month: actionMonth } : {}) })
        if (action.fee.mandatory) { setListYear(actionMonth.slice(0, 4)); setListMonth(actionMonth.slice(5, 7)); setPreview(null) }
      }
      if (action.kind === 'price') { const t = action.type; await request('/api/fees/types/' + t.id, 'PUT', { code: t.code, name: t.name, mandatory: t.mandatory, calculationMethod: t.calculation_method, unitPrice: actionValue, active: t.active }) }
      if (action.kind === 'publishVoluntary') await feeActions.publish(action.fee.id, [])
      if (action.kind === 'delete') await feeActions.remove(action.fee.id)
      if (action.kind === 'publish') {
        try { await feeActions.publish(action.preview.id, action.preview.rows); setPreview(null) }
        catch (e) {
          if (e instanceof ApiError && e.status === 409) {
            const latest = await request<Fee[]>('/api/fees')
            setFees(latest)
            const fee = latest.find(item => item.id === action.preview.id)
            setAction(null); actionReturn.current = null; setModal('active')
            if (fee && !fee.published) {
              const rows = await request<Preview[]>(`/api/fees/${fee.id}/preview`)
              setPreview({ id: fee.id, fee: fee.name, rows }); setModal('preview')
              throw new Error('Dữ liệu đã thay đổi. Danh sách hộ và số tiền đã được cập nhật; vui lòng kiểm tra rồi xác nhận lại.')
            }
          }
          throw e
        }
      }
    })
  }
  function createType(e: FormEvent) { e.preventDefault(); void submit(async () => { await request('/api/fees/types', 'POST', { name: typeName, unitPrice: typePrice }); setTypeName(''); setModal('types') }) }
  function createFee(e: FormEvent) {
    e.preventDefault()
    if (busy || (!selectedType && !voluntary)) return
    setDueError('')
    if (!voluntary && month && dueDate && dueDate < `${month}-01`) { setDueError('Hạn đóng không được trước tháng thu. Không thể tạo bản nháp.'); return }
    if (!(e.currentTarget as HTMLFormElement).reportValidity()) return
    void submit(async () => {
      await request('/api/fees', 'POST', { feeTypeId: voluntary ? null : Number(selected), voluntary, name, month: voluntary ? null : month, dueDate: voluntary ? null : dueDate, unitPrice: voluntary ? null : unitPrice, startsOn: voluntary ? startsOn : null, endsOn: voluntary ? endsOn : null, description })
      setName(''); setDescription(''); setStartsOn(''); setEndsOn(''); setVisibility('all')
      if (voluntary) setModal(null)
      else {
        setListYear(month.slice(0, 4)); setListMonth(month.slice(5, 7)); setModal('active')
      }
    })
  }
  function closeAction() {
    setAction(null); setError('')
    if (actionReturn.current) { setModal(actionReturn.current); actionReturn.current = null }
  }
  const visibleFees = fees.filter(f => {
    if (f.mandatory !== !voluntary) return false
    if (!voluntary && !types.some(t => t.id === f.fee_type_id)) return false
    if (!voluntary) return f.period_month?.slice(0, 4) === listYear && (!listMonth || f.period_month.slice(5, 7) === listMonth)
    if (pendingOnly && f.published && (!f.starts_on || f.starts_on.slice(0, 10) <= today)) return false
    const end = f.mandatory ? f.due_date : f.ends_on
    return (visibility === 'all' || (visibility === 'draft' ? !f.published : (f.published && end && end.slice(0, 10) >= today))) &&
      f.name.toLocaleLowerCase('vi').includes(search.toLocaleLowerCase('vi')) &&
      (!filterMonth || f.period_month?.slice(0, 7) === filterMonth) && (!filterType || String(f.fee_type_id) === filterType)
  })
  const listYears = [...new Set([today.slice(0, 4), listYear, ...fees.filter(f => f.mandatory && types.some(t => t.id === f.fee_type_id)).map(f => f.period_month?.slice(0, 4) ?? '').filter(Boolean)])].sort().reverse()
  if (loading) return voluntary ? <p role="status">Đang tải khoản thu...</p> : null
  return <section className={`fees-page${voluntary ? '' : ' mandatory-fee-manager'}`}>
    {error && !modal && !action && <p className="form-error" role="alert">{error}</p>}{notice && !modal && <div className="form-notice fee-toast" role="status"><span>{notice}</span><button type="button" aria-label="Ẩn thông báo" onClick={() => setNotice('')}>×</button></div>}
    {action && <FeeActionDialog title={action.kind === 'publishVoluntary' ? 'Phát hành đợt đóng góp tự nguyện?' : action.kind === 'rename' ? (action.fee.mandatory ? 'Sửa khoản thu nháp' : 'Sửa tên khoản thu') : action.kind === 'price' ? 'Đổi đơn giá' : action.kind === 'delete' ? 'Xóa khoản thu chưa phát hành?' : 'Xác nhận phát hành khoản thu'} busy={busy} onClose={closeAction}>
      <form className="form-stack" onSubmit={confirmAction} noValidate={action.kind === 'rename' && action.fee.mandatory}>
        <p className="fee-action-description">{action.kind === 'price' ? action.type.name : action.kind === 'publish' ? `${action.preview.fee} — ${action.preview.rows.length} hộ đã xem trước. Khoản thu sẽ bị khóa sửa và xóa sau khi phát hành.` : action.fee.name}</p>
        {action.kind === 'publishVoluntary' && <p>Đợt đóng góp sẽ được mở để ghi nhận thanh toán, không tạo nghĩa vụ hoặc công nợ cho hộ. Sau khi phát hành không thể sửa hoặc xóa.</p>}
        {action.kind === 'delete' && <p>Khoản thu này sẽ được xóa. Bạn có chắc muốn tiếp tục?</p>}
        {action.kind === 'rename' && <div className="field"><label htmlFor="fee-action-value">Tên khoản thu</label><input id="fee-action-value" required maxLength={160} value={actionValue} disabled={busy} onChange={e => setActionValue(e.target.value)} /></div>}
        {action.kind === 'rename' && action.fee.mandatory && <>
          <div className="field"><label htmlFor="draft-type">Loại phí</label><select id="draft-type" required value={actionType} disabled={busy} onChange={e => { setActionType(e.target.value); setActionPrice(String(types.find(t => String(t.id) === e.target.value)?.unit_price ?? '')) }}><option value="">Chọn loại phí</option>{types.filter(t => t.mandatory && (t.active || t.id === action.fee.fee_type_id)).map(t => <option key={t.id} value={t.id} disabled={!t.active}>{t.name}{!t.active && ' · Ngừng sử dụng'}</option>)}</select></div>
          <div className="field"><label htmlFor="draft-month">Tháng thu</label><input id="draft-month" type="month" required value={actionMonth} disabled={busy} onChange={e => { setActionMonth(e.target.value); setActionDueError('') }} /></div>
          <div className="field"><label htmlFor="draft-due">Hạn đóng</label><input id="draft-due" type="date" required min={actionMonth ? `${actionMonth}-01` : undefined} value={actionDueDate} disabled={busy} aria-invalid={!!actionDueError} aria-describedby={actionDueError ? 'draft-due-error' : undefined} onChange={e => { setActionDueDate(e.target.value); setActionDueError('') }} />{actionDueError && <p id="draft-due-error" className="form-error" role="alert">{actionDueError}</p>}</div>
          <div className="field"><label htmlFor="draft-price">Đơn giá (đ/m²)</label><input id="draft-price" type="number" required min="0" step="0.01" value={actionPrice} disabled={busy} onChange={e => setActionPrice(e.target.value)} /></div>
          <div className="field"><label htmlFor="draft-description">Mô tả</label><textarea id="draft-description" maxLength={500} value={actionDescription} disabled={busy} onChange={e => setActionDescription(e.target.value)} /></div>
        </>}
        {action.kind === 'price' && <div className="field"><label htmlFor="fee-action-value">Đơn giá (đ/m²)</label><input id="fee-action-value" type="number" min="0" step="0.01" required value={actionValue} disabled={busy} onChange={e => setActionValue(e.target.value)} /></div>}
        {error && <p className="form-error" role="alert">{error}</p>}
        <div className="fee-dialog-actions"><button type="button" data-cancel className="secondary-button" disabled={busy} onClick={closeAction}>Hủy</button><button className={action.kind === 'delete' ? 'primary-button fee-danger-button' : 'primary-button'} disabled={busy || (action.kind === 'rename' && !actionValue.trim())}>{busy ? 'Đang xử lý…' : action.kind === 'delete' ? 'Xóa khoản thu' : action.kind === 'publishVoluntary' ? 'Phát hành đóng góp' : action.kind === 'publish' ? 'Phát hành khoản thu' : 'Lưu thay đổi'}</button></div>
      </form>
    </FeeActionDialog>}
    <dialog ref={dialog} className="fee-dialog" aria-labelledby="fee-dialog-title" onCancel={e => { e.preventDefault(); if (!busy) setModal(null) }}>
      {modal && !['active', 'preview', 'notices'].includes(modal) && <><div className="fee-dialog-heading"><h2 id="fee-dialog-title">{modal === 'types' ? 'Phí nội bộ' : modal === 'type' ? 'Thêm phí nội bộ' : modal === 'search' ? 'Tìm kiếm khoản thu' : voluntary ? 'Tạo đợt đóng góp' : 'Tạo bản nháp khoản thu'}</h2><button type="button" className="secondary-button" aria-label="Đóng" disabled={busy} onClick={() => setModal(null)}>×</button></div>
      {error && <p className="form-error" role="alert">{error}</p>}
      {notice && <p className="form-notice" role="status">{notice}</p>}
      {modal === 'search' ? <form className="form-stack" onSubmit={e => { e.preventDefault(); setSearch(draftSearch.trim()); setFilterMonth(draftMonth); setFilterType(draftType); setModal(null) }}><div className="field"><label htmlFor="fee-search">Tên khoản thu</label><input id="fee-search" value={draftSearch} onChange={e => setDraftSearch(e.target.value)} autoFocus /></div><div className="field"><label htmlFor="fee-filter-month">Tháng</label><input id="fee-filter-month" type="month" value={draftMonth} onChange={e => setDraftMonth(e.target.value)} /></div><div className="field"><label htmlFor="fee-filter-type">Loại phí</label><select id="fee-filter-type" value={draftType} onChange={e => setDraftType(e.target.value)}><option value="">Tất cả</option>{types.filter(t => t.mandatory === !voluntary).map(t => <option key={t.id} value={t.id}>{t.name}</option>)}</select></div><div className="fee-actions"><button type="button" className="secondary-button" onClick={() => { setDraftSearch(''); setDraftMonth(''); setDraftType('') }}>Xóa điều kiện</button><button className="primary-button">Tìm kiếm</button></div></form> : modal === 'types' ? <><p className="fee-catalog-description">Phí thu theo tháng, tính theo diện tích căn hộ.</p>
      {types.filter(t => t.mandatory).length === 0 ? <p>Chưa có loại phí.</p> : <ul className="fee-list">{types.filter(t => t.mandatory).map(t => <li key={t.id}><strong>{t.name}</strong><span>{t.unit_price ?? 0} đ/m²{!t.active && ' · Ngừng sử dụng'}</span><button className="secondary-button" disabled={busy} onClick={() => openAction({ kind: 'price', type: t }, String(t.unit_price ?? ''))}>Đổi đơn giá</button></li>)}</ul>}
      <button type="button" className="primary-button" disabled={busy} onClick={() => { setError(''); setNotice(''); setModal('type') }}>Thêm phí nội bộ</button></> : modal === 'type' ? <form className="form-stack" onSubmit={createType}><p className="fee-catalog-description">Phí thu theo tháng, tính theo diện tích căn hộ.</p><div className="field"><label htmlFor="fee-type-name">Tên loại phí</label><input id="fee-type-name" value={typeName} onChange={e => setTypeName(e.target.value)} required maxLength={120} autoFocus /></div><div className="field"><label htmlFor="type-price">Đơn giá (đ/m²)</label><input id="type-price" type="number" min="0" step="0.01" value={typePrice} onChange={e => setTypePrice(e.target.value)} required /></div><div className="fee-actions"><button type="button" className="secondary-button" disabled={busy} onClick={() => { setError(''); setNotice(''); setModal('types') }}>Quay lại danh sách</button><button className="primary-button" disabled={busy}>Lưu loại phí</button></div></form> :
      <form className="form-stack" onSubmit={createFee} noValidate={!voluntary}>{kind === 'mandatory' && <div className="field"><label htmlFor="fee-type">Loại phí</label><select id="fee-type" required value={selected} onChange={e => { const v=e.target.value; setSelected(v); setUnitPrice(String(types.find(t => String(t.id) === v)?.unit_price ?? '')) }}><option value="">Chọn loại phí</option>{types.filter(t => t.active && t.mandatory).map(t => <option key={t.id} value={t.id}>{t.name}</option>)}</select></div>}{kind && <><div className="field"><label htmlFor="fee-name">Tên khoản thu</label><input id="fee-name" required maxLength={160} value={name} onChange={e => setName(e.target.value)} /></div>{kind === 'mandatory' && <><div className="field"><label htmlFor="fee-month">Tháng thu</label><input id="fee-month" type="month" required value={month} onChange={e => { setMonth(e.target.value); setDueError('') }} /></div><div className="field"><label htmlFor="fee-due">Hạn đóng</label><input id="fee-due" type="date" required min={month ? `${month}-01` : undefined} value={dueDate} aria-invalid={!!dueError} aria-describedby={dueError ? 'fee-due-error' : undefined} onChange={e => { setDueDate(e.target.value); setDueError('') }} />{dueError && <p id="fee-due-error" className="form-error" role="alert">{dueError}</p>}</div><div className="field"><label htmlFor="fee-unit">Đơn giá (đ/m²)</label><input id="fee-unit" type="number" min="0" step="0.01" required value={unitPrice} onChange={e => setUnitPrice(e.target.value)} /></div><div className="field"><label htmlFor="fee-description">Mô tả</label><input id="fee-description" maxLength={500} value={description} onChange={e => setDescription(e.target.value)} /></div></>}{voluntary && <><div className="field"><label htmlFor="fee-start">Thời gian bắt đầu</label><input id="fee-start" type="date" required value={startsOn} onChange={e => setStartsOn(e.target.value)} /></div><div className="field"><label htmlFor="fee-end">Thời gian kết thúc</label><input id="fee-end" type="date" required min={startsOn || undefined} value={endsOn} onChange={e => setEndsOn(e.target.value)} /></div><div className="field"><label htmlFor="fee-description">Mô tả</label><input id="fee-description" maxLength={500} value={description} onChange={e => setDescription(e.target.value)} /></div><p>Đóng góp tự nguyện không tạo công nợ bắt buộc.</p></>}<button className="primary-button" disabled={busy || (!selectedType && !voluntary)}>{voluntary ? 'Lưu đợt đóng góp' : 'Tạo bản nháp khoản thu'}</button></>}</form>}</>}
    </dialog>
    {!voluntary && (modal === 'active' || modal === 'preview' || modal === 'notices') && <WorkspaceDialog
      title={modal === 'preview' ? 'Xem trước và phát hành' : modal === 'notices' ? 'Thông báo thu phí' : 'Danh sách khoản thu'}
      step={modal === 'notices' || modal === 'preview' ? modal : null} backLabel="Danh sách khoản thu" busy={busy} onBack={() => setModal('active')} onClose={() => setModal(null)}>
      {error && <p className="form-error" role="alert">{error}</p>}
      {notice && <p className="form-notice" role="status">{notice}</p>}
      {modal === 'active' && <>
        <div className="fee-current-intro"><p>Sửa bản nháp để cập nhật tháng thu, hạn đóng và các thông tin khoản thu. Xem trước và phát hành ngay tại danh sách này.</p><span className="count-badge">{visibleFees.length} đợt thu</span></div>
        <div className="fee-actions fee-period-filters"><div className="field"><label htmlFor="fee-list-year">Năm thu</label><select id="fee-list-year" value={listYear} disabled={busy} onChange={e => setListYear(e.target.value)}>{listYears.map(year => <option key={year} value={year}>{year}</option>)}</select></div><div className="field"><label htmlFor="fee-list-month">Tháng thu</label><select id="fee-list-month" value={listMonth} disabled={busy} onChange={e => setListMonth(e.target.value)}><option value="">Tất cả tháng trong năm</option>{Array.from({ length: 12 }, (_, i) => String(i + 1).padStart(2, '0')).map(value => <option key={value} value={value}>Tháng {value}</option>)}</select></div></div>
        {!visibleFees.length ? <p className="payment-state">Không có khoản thu phù hợp.</p> : <ul className="fee-current-list">{visibleFees.map(f => <li key={f.id}>
          <div><strong>{f.name}</strong><p>{f.published ? 'Đã phát hành' : 'Bản nháp'} · {f.type_name} · Tháng {f.period_month?.slice(0,7).split('-').reverse().join('/')}</p></div>
          <div className="fee-current-deadline"><span>Hạn đóng</span><strong>{f.due_date?.split('-').reverse().join('/')}</strong></div>
          {!f.published ? <div className="fee-actions"><button type="button" className="secondary-button" disabled={busy} onClick={() => openAction({ kind: 'rename', fee: f }, f.name)}>Sửa bản nháp</button><button type="button" className="secondary-button" disabled={busy} onClick={() => openAction({ kind: 'delete', fee: f })}>Xóa bản nháp</button><button type="button" className="primary-button" disabled={busy} onClick={() => void openPreview(f)}>Xem trước và phát hành</button></div> : <button type="button" className="secondary-button" disabled={busy} onClick={() => {
            setBusy(true); setError(''); void feeActions.notices<Notice[]>(f.id).then(rows => { setNotices(rows); setModal('notices') }).catch(e => setError(e.message)).finally(() => setBusy(false))
          }}>Xem thông báo</button>}
        </li>)}</ul>}
      </>}
      {modal === 'preview' && preview && <div className="fee-preview-content"><h3>{preview.fee}</h3>
        <p>Khoản thu đang là bản nháp, chưa phát sinh công nợ. Bạn có thể quay lại danh sách để sửa, xóa hoặc mở lại sau. Danh sách hộ được tính lại mỗi lần mở xem trước.</p>
        <div className="fee-actions"><button type="button" className="primary-button" disabled={busy || !preview.rows.length} onClick={() => openAction({ kind: 'publish', preview })}>Xác nhận phát hành</button></div>
        {!preview.rows.length ? <p>Chưa có hộ có tháng cư trú phù hợp với tháng thu. Bạn có thể giữ bản nháp để phát hành sau hoặc quay lại danh sách để xóa.</p> : <ul className="fee-list">{preview.rows.map(row => <li key={row.householdId}><strong>{row.householdCode}</strong><span>{row.area} m² × {row.unitPrice} đ/m² = {row.amount} đ</span></li>)}</ul>}
      </div>}
      {modal === 'notices' && notices && <section className="fee-notices"><button className="secondary-button" onClick={() => window.print()}>In thông báo</button>{notices.map((n,i) => <article key={i} className="fee-notice"><h3>Thông báo thu phí — {n.feeName}</h3><p>Hộ: {n.householdCode} · Căn hộ: {n.apartmentNumber ?? 'Chưa cập nhật'}</p><p>Diện tích {n.area} m² × {n.unitPrice} đ/m²</p><p>Số tiền phải nộp: <strong>{n.amount} đồng</strong></p><p>Hạn đóng: {n.dueDate}</p></article>)}</section>}
    </WorkspaceDialog>}
    {voluntary && <>
    <section className="form-card"><h2>{voluntary ? 'Nháp và sắp diễn ra' : 'Các đợt thu phí bắt buộc'}</h2>{!pendingOnly && <div className="fee-visibility" role="group" aria-label="Phạm vi khoản thu"><button type="button" className="secondary-button" aria-pressed={visibility === 'active'} onClick={() => setVisibility('active')}>Còn thời hạn</button><button type="button" className="secondary-button" aria-pressed={visibility === 'all'} onClick={() => setVisibility('all')}>Tất cả</button><button type="button" className="secondary-button" aria-pressed={visibility === 'draft'} onClick={() => setVisibility('draft')}>Bản nháp</button><span>{visibleFees.length} khoản thu</span></div>}<button type="button" className="secondary-button" onClick={() => { setDraftSearch(search); setDraftMonth(filterMonth); setDraftType(filterType); setModal('search') }}>Tìm kiếm khoản thu</button>{(search || filterMonth || filterType) && <p role="status">Đang áp dụng điều kiện tìm kiếm.</p>}{visibleFees.length === 0 ? <p>Không có khoản thu phù hợp.</p> : <ul className="fee-list">{visibleFees.map(f => <li key={f.id}><strong>{f.name}</strong><span>{f.type_name} · {f.mandatory ? `Bắt buộc · ${f.period_month?.slice(0,7)}` : f.starts_on && f.ends_on ? `Tự nguyện · ${f.starts_on} – ${f.ends_on}` : 'Tự nguyện'}</span>{f.published && <span>Đã phát hành</span>}{!f.published && <><button className="secondary-button" disabled={busy} onClick={() => openAction({ kind: 'rename', fee: f }, f.name)}>Sửa tên</button><button className="secondary-button" disabled={busy} onClick={() => openAction({ kind: 'delete', fee: f })}>Xóa</button></>}{f.published && f.mandatory && <button className="secondary-button" disabled={busy} onClick={() => { setBusy(true); setError(''); void feeActions.notices<Notice[]>(f.id).then(setNotices).catch(e => setError(e.message)).finally(() => setBusy(false)) }}>Thông báo</button>}{!f.mandatory && !f.published && <button className="secondary-button" disabled={busy} onClick={() => openAction({ kind: 'publishVoluntary', fee: f })}>Phát hành đóng góp</button>}{f.mandatory && !f.published && <button className="secondary-button" disabled={busy} onClick={() => { setError(''); setPreview(null); setBusy(true); void request<Preview[]>(`/api/fees/${f.id}/preview`).then(rows => setPreview({id: f.id, fee: f.name, rows})).catch(e => setError(e instanceof Error ? e.message : 'Không thể xem trước.')).finally(() => setBusy(false)) }}>Xem trước theo hộ</button>}</li>)}</ul>}</section>
    {preview && <section className="form-card"><h2>Xem trước: {preview.fee}</h2><p>Số tiền tạm tính theo dữ liệu hiện tại; chưa phát hành thông báo.</p>{preview.rows.length > 0 && <button className="primary-button" disabled={busy} onClick={() => openAction({ kind: 'publish', preview })}>Xác nhận phát hành</button>}{preview.rows.length === 0 ? <p>Không có hộ đang hoạt động.</p> : <ul className="fee-list">{preview.rows.map(row => <li key={row.householdId}><strong>{row.householdCode}</strong><span>{row.area} m² × {row.unitPrice} đ/m² = {row.amount} đ</span></li>)}</ul>}</section>}
    {notices && <section className="form-card fee-notices"><h2>Thông báo thu phí</h2><button className="secondary-button" onClick={() => window.print()}>In thông báo</button>{notices.length === 0 ? <p>Chưa có thông báo.</p> : notices.map((n,i) => <article key={i} className="fee-notice"><h3>Thông báo thu phí — {n.feeName}</h3><p>Hộ: {n.householdCode} · Căn hộ: {n.apartmentNumber ?? 'Chưa cập nhật'}</p><p>Diện tích {n.area} m² × {n.unitPrice} đ/m²</p><p>Số tiền phải nộp: <strong>{n.amount} đồng</strong></p><p>Hạn đóng: {n.dueDate}</p></article>)}</section>}
    </>}
  </section>
}
