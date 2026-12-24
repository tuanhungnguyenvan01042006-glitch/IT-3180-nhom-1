import { useEffect, useImperativeHandle, useRef, useState, type FormEvent, type Ref } from 'react'
import { ApiError, request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'
import FeeActionDialog from '../fees/FeeActionDialog'
import type { Household } from '../households/householdApi'
import { formatVnd } from '../payments/paymentApi'
import { utilityApi, utilityLabels, type UtilityDetail, type UtilityDraft, type UtilityInvoice, type UtilityLine, type UtilityType } from './utilityApi'
import '../components/service-workspace.css'
import './utility.css'

type ManagerHandle = { openCreate: () => void; openTypes: () => void; openActive: () => void }
const today = () => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())
const blank = (): UtilityDraft => ({ type: 'ELECTRICITY', month: '', issuedOn: today(), dueOn: '', note: '' })
const dateLabel = (date: string) => date.split('-').reverse().join('/')
const periodLabel = (period: string) => period.slice(0, 7).split('-').reverse().join('/')
const toDraft = (i: UtilityInvoice): UtilityDraft => ({ type: i.type, month: i.month.slice(0, 7), issuedOn: i.issuedOn, dueOn: i.dueOn, note: i.note ?? '' })

export default function UtilityPage({ ref, onUpdated }: { ref?: Ref<ManagerHandle>; onUpdated?: () => void | Promise<void> }) {
  const [view, setView] = useState<'list' | 'form' | 'detail' | 'types' | null>(null)
  const [invoices, setInvoices] = useState<UtilityInvoice[]>([])
  const [draft, setDraft] = useState<UtilityDraft>(blank)
  const [editing, setEditing] = useState<UtilityInvoice | null>(null)
  const [detail, setDetail] = useState<UtilityDetail | null>(null)
  const [homes, setHomes] = useState<Household[]>([])
  const [amounts, setAmounts] = useState<Record<string, string>>({})
  const [confirm, setConfirm] = useState<{ kind: 'delete'; invoice: UtilityInvoice } | { kind: 'publish'; invoice: UtilityDetail } | null>(null)
  const [adjust, setAdjust] = useState<number | null>(null)
  const [newAmount, setNewAmount] = useState('')
  const [reason, setReason] = useState('')
  const [year, setYear] = useState(() => today().slice(0, 4))
  const [month, setMonth] = useState(() => today().slice(5, 7))
  const [error, setError] = useState('')
  const [dateError, setDateError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const submitting = useRef(false)
  async function refresh() { setInvoices(await utilityApi.list()) }
  useEffect(() => { void utilityApi.list().then(setInvoices).catch(e => setError(e.message)) }, [])
  async function run(fn: () => Promise<void>) {
    if (submitting.current) return
    submitting.current = true; setBusy(true); setError(''); setNotice('')
    try { await fn() } catch (e) { setError(e instanceof Error ? e.message : 'Không thể thực hiện yêu cầu.') }
    finally { submitting.current = false; setBusy(false) }
  }
  function edit(invoice: UtilityInvoice | null) {
    setEditing(invoice); setDraft(invoice ? toDraft(invoice) : blank()); setDateError(''); setError(''); setNotice(''); setView('form')
    setAmounts({}); setDetail(null); setHomes([])
    void run(async () => {
      await loadHomes()
      if (invoice) {
        const data = await utilityApi.detail(invoice.id)
        setDetail(data); setAmounts(Object.fromEntries(data.lines.map(l => [String(l.household_id), String(l.amount)])))
      }
    })
  }
  useImperativeHandle(ref, () => ({ openCreate: () => edit(null), openTypes: () => { setError(''); setNotice(''); setView('types') }, openActive: () => { setView('list'); void run(refresh) } }))
  async function loadHomes() {
      const first = await request<{ items: Household[]; totalPages: number }>('/api/households?size=100&status=ACTIVE')
      const all = [...first.items]
      for (let i = 1; i < first.totalPages; i++) all.push(...(await request<{ items: Household[] }>(`/api/households?size=100&status=ACTIVE&page=${i}`)).items)
      setHomes(all)
  }
  async function open(id: number) {
    const data = await utilityApi.detail(id)
    setDetail(data); setAdjust(null); setView('detail')
  }
  function prepareIssue(id: number) {
    void run(async () => {
      const invoice = await utilityApi.detail(id)
      if (invoice.fee_id) { await refresh(); throw new Error('Khoản thu đã được phát hành. Danh sách đã được cập nhật.') }
      if (!invoice.lines.length) throw new Error('Bản nháp chưa có số tiền của hộ. Hãy sửa bản nháp và nhập tiền trước khi phát hành.')
      setConfirm({ kind: 'publish', invoice })
    })
  }
  const lines = (): UtilityLine[] => Object.entries(amounts).filter(([, amount]) => amount.trim() !== '').map(([householdId, amount]) => ({ householdId: Number(householdId), amount }))
  function update<K extends keyof UtilityDraft>(key: K, value: UtilityDraft[K]) {
    if ((key === 'type' || key === 'month') && draft[key] !== value && Object.values(amounts).some(amount => amount !== '')) {
      setAmounts({}); setDetail(null); setNotice('Dịch vụ hoặc tháng thu đã đổi. Vui lòng nhập lại số tiền đúng kỳ cho từng hộ.')
    }
    setDraft({ ...draft, [key]: value }); setDateError('')
  }
  function saveDraft(e: FormEvent<HTMLFormElement>) {
    e.preventDefault(); setDateError('')
    if (draft.month && draft.dueOn && draft.dueOn < `${draft.month}-01`) { setDateError('Hạn đóng không được trước tháng thu. Không thể lưu bản nháp.'); return }
    if (draft.issuedOn && draft.dueOn && draft.dueOn < draft.issuedOn) { setDateError('Hạn đóng không được trước ngày lập khoản thu.'); return }
    if (!e.currentTarget.reportValidity()) return
    void run(async () => {
      const input = { ...draft, lines: lines() }
      if (editing) await utilityApi.edit(editing.id, input)
      else await utilityApi.create(input)
      setYear(draft.month.slice(0, 4)); setMonth(draft.month.slice(5, 7)); setView('list')
      await refresh(); setNotice(editing ? 'Đã cập nhật bản nháp và số tiền từng hộ.' : 'Đã tạo bản nháp khoản thu và lưu số tiền từng hộ. Chọn Phát hành ngay trong danh sách.')
    })
  }
  function confirmAction() {
    if (!confirm) return
    void run(async () => {
      if (confirm.kind === 'delete') {
        await utilityApi.remove(confirm.invoice.id); setConfirm(null); await refresh(); setNotice('Đã xóa bản nháp khoản thu. Có thể tạo lại dịch vụ và tháng này.')
      } else {
        try { await utilityApi.issue(confirm.invoice.id, confirm.invoice.draftVersion ?? '') }
        catch (e) {
          if (e instanceof ApiError && e.status === 409) {
            setConfirm(null); await refresh()
          }
          throw e
        }
        setConfirm(null); setDetail(null); setView('list'); await refresh(); await onUpdated?.(); setNotice('Đã phát hành khoản thu tiện ích và cập nhật công nợ.')
      }
    })
  }
  const visible = invoices.filter(i => i.month.slice(0, 4) === year && (!month || i.month.slice(5, 7) === month))
  const years = [...new Set([today().slice(0, 4), year, ...invoices.map(i => i.month.slice(0, 4))])].sort().reverse()
  const allocationHomes = new Map(homes.map(h => [String(h.id), { label: [h.code, h.headName].filter(Boolean).join(' · '), active: true }]))
  for (const l of detail?.lines ?? []) if (!allocationHomes.has(String(l.household_id))) allocationHomes.set(String(l.household_id), { label: `${l.code} · Hộ không còn hoạt động`, active: false })
  const changedPeriod = editing && (editing.type !== draft.type || editing.month.slice(0, 7) !== draft.month)
  const title = view === 'form' ? (editing ? 'Sửa bản nháp khoản thu tiện ích' : 'Tạo bản nháp khoản thu') : view === 'types' ? 'Danh mục phí tiện ích' : view === 'detail' && detail ? `Thông tin khoản thu · ${utilityLabels[detail.service_type]} · ${periodLabel(detail.period_month)}` : 'Danh sách khoản thu'
  return <div className="utility-manager">
    {!view && error && <p className="form-error" role="alert">{error}</p>}
    {!view && notice && <p className="form-notice" role="status">{notice}</p>}
    {view && !confirm && <WorkspaceDialog title={title} step={view === 'detail' || view === 'form' ? view : null} backLabel="Danh sách khoản thu" busy={busy} onBack={() => { setError(''); setView('list') }} onClose={() => setView(null)}>
      {error && <p className="form-error" role="alert">{error}</p>}{notice && <p className="form-notice" role="status">{notice}</p>}
      {view === 'types' && <><p>Mỗi đợt thu chỉ áp dụng cho một dịch vụ. Số tiền phải thu được nhập riêng cho từng hộ; tổng đợt thu tự cộng từ các hộ.</p><ul className="fee-list">{Object.entries(utilityLabels).map(([code, label]) => <li key={code}><strong>Phí {label}</strong><span>Thu theo tháng · Số tiền riêng từng hộ</span></li>)}</ul></>}
      {view === 'list' && <>
        <div className="fee-current-intro"><p>Sửa thông tin và số tiền từng hộ trong bản nháp. Khi đã sẵn sàng, chọn Phát hành ngay tại đây.</p><span className="count-badge">{visible.length} đợt thu</span></div>
        <div className="fee-actions fee-period-filters"><div className="field"><label htmlFor="utility-list-year">Năm thu</label><select id="utility-list-year" value={year} disabled={busy} onChange={e => setYear(e.target.value)}>{years.map(value => <option key={value}>{value}</option>)}</select></div><div className="field"><label htmlFor="utility-list-month">Tháng thu</label><select id="utility-list-month" value={month} disabled={busy} onChange={e => setMonth(e.target.value)}><option value="">Tất cả tháng trong năm</option>{Array.from({ length: 12 }, (_, i) => String(i + 1).padStart(2, '0')).map(value => <option key={value} value={value}>Tháng {value}</option>)}</select></div></div>
        {!visible.length ? <p className="payment-state">Không có khoản thu phù hợp.</p> : <ul className="fee-current-list">{visible.map(i => <li key={i.id}><div><strong>Phí {utilityLabels[i.type]} · {periodLabel(i.month)}</strong><p>{i.feeId ? 'Đã phát hành' : 'Bản nháp'} · Tháng {periodLabel(i.month)}</p><p>Tổng phải thu: {formatVnd(String(i.total))}</p></div><div className="fee-current-deadline"><span>Hạn đóng</span><strong>{dateLabel(i.dueOn)}</strong></div><div className="fee-actions">{!i.feeId ? <><button type="button" className="secondary-button" disabled={busy} onClick={() => edit(i)}>Sửa bản nháp</button><button type="button" className="secondary-button" disabled={busy} onClick={() => { setError(''); setConfirm({ kind: 'delete', invoice: i }) }}>Xóa bản nháp</button><button type="button" className="primary-button" disabled={busy} onClick={() => prepareIssue(i.id)}>Phát hành</button></> : <button type="button" className="secondary-button" disabled={busy} onClick={() => void run(() => open(i.id))}>Xem khoản thu</button>}</div></li>)}</ul>}
      </>}
      {view === 'form' && <form className="form-stack" noValidate onSubmit={saveDraft}>
        <div className="field"><label htmlFor="utility-type">Dịch vụ</label><select id="utility-type" value={draft.type} disabled={busy} onChange={e => update('type', e.target.value as UtilityType)}>{Object.entries(utilityLabels).map(([code, label]) => <option key={code} value={code}>{label}</option>)}</select></div>
        <div className="field"><label htmlFor="utility-month">Tháng thu</label><input id="utility-month" type="month" required value={draft.month} disabled={busy} onChange={e => update('month', e.target.value)} /></div>
        <div className="field"><label htmlFor="utility-issued">Ngày lập khoản thu</label><input id="utility-issued" type="date" required value={draft.issuedOn} disabled={busy} onChange={e => update('issuedOn', e.target.value)} /></div>
        <div className="field"><label htmlFor="utility-due">Hạn đóng</label><input id="utility-due" type="date" required aria-invalid={!!dateError} aria-describedby={dateError ? 'utility-due-error' : undefined} value={draft.dueOn} disabled={busy} onChange={e => update('dueOn', e.target.value)} />{dateError && <p id="utility-due-error" className="form-error" role="alert">{dateError}</p>}</div>
        <fieldset className="utility-money-fields"><legend>Số tiền phải thu (VNĐ) · {utilityLabels[draft.type]}</legend>
          <p>Nhập số tiền của từng hộ cho dịch vụ và tháng đã chọn. Bỏ trống hộ không thu.</p>
          {busy ? <p role="status">Đang tải số tiền và danh sách hộ…</p> : !allocationHomes.size ? <p>Chưa có hộ đang hoạt động để nhập tiền.</p> : <div className="utility-allocations">{[...allocationHomes].map(([id, home]) => <div className="field" key={id}><label htmlFor={`utility-draft-amount-${id}`}>{home.label} · Số tiền (VNĐ)</label><input id={`utility-draft-amount-${id}`} type="number" inputMode="decimal" min="0" step="0.01" placeholder="VD: 150000" value={amounts[id] ?? ''} disabled={busy} onChange={e => setAmounts({ ...amounts, [id]: e.target.value })} />{!home.active && <small>Hộ không còn hoạt động; bỏ trống để ngừng phân bổ.</small>}</div>)}</div>}
        </fieldset>
        <div className="field"><label htmlFor="utility-note">Mô tả</label><textarea id="utility-note" maxLength={500} value={draft.note} disabled={busy} onChange={e => update('note', e.target.value)} /></div>
        {changedPeriod && <p role="status">Đổi dịch vụ hoặc tháng thu sẽ xóa phân bổ đã lưu của bản nháp để nhập lại số tiền đúng kỳ.</p>}
        <p>Số tiền được lưu cùng bản nháp; tổng phải thu chỉ gồm dịch vụ này.</p>
        <div className="fee-actions"><button type="button" className="secondary-button" disabled={busy} onClick={() => setView('list')}>Hủy</button><button className="primary-button" disabled={busy}>{editing ? 'Lưu thay đổi' : 'Tạo bản nháp khoản thu'}</button></div>
      </form>}
      {view === 'detail' && detail && <>
        <div className="utility-summary"><p>Ngày lập: {dateLabel(detail.issued_on)} · Hạn đóng: {dateLabel(detail.due_on)}</p><p>Tổng phải thu đã lưu: <strong>{formatVnd(String(detail.total_amount))}</strong></p>{detail.note && <p>{detail.note}</p>}</div>
          <h3>Khoản phải thu theo hộ</h3><ul className="fee-list">{detail.lines.map(l => <li key={l.household_id}><strong>{l.code}</strong><span>{formatVnd(String(l.effective_amount))}</span><button type="button" className="secondary-button" disabled={busy} onClick={() => { setAdjust(l.household_id); setNewAmount(String(l.effective_amount)); setReason('') }}>Điều chỉnh phí của hộ</button></li>)}</ul>
          {adjust !== null && <form className="form-stack" onSubmit={e => { e.preventDefault(); void run(async () => { await utilityApi.adjust(detail.id, adjust, newAmount, reason.trim()); await open(detail.id); await refresh(); await onUpdated?.(); setNotice('Đã điều chỉnh phí của hộ và lưu lịch sử.') }) }}><div className="field"><label htmlFor="utility-adjust-amount">Số tiền mới</label><input id="utility-adjust-amount" required type="number" min="0" step="0.01" value={newAmount} disabled={busy} onChange={e => setNewAmount(e.target.value)} /></div><div className="field"><label htmlFor="utility-adjust-reason">Lý do điều chỉnh</label><textarea id="utility-adjust-reason" required maxLength={500} value={reason} disabled={busy} onChange={e => setReason(e.target.value)} /></div><div className="fee-actions"><button type="button" className="secondary-button" disabled={busy} onClick={() => setAdjust(null)}>Hủy</button><button className="primary-button" disabled={busy || !reason.trim()}>Lưu điều chỉnh</button></div></form>}
          <h3>Lịch sử điều chỉnh</h3>{!detail.adjustments.length ? <p>Chưa có điều chỉnh.</p> : <ul>{detail.adjustments.map(a => <li key={a.id}>{formatVnd(String(a.old_amount))} → {formatVnd(String(a.new_amount))} · {a.reason}</li>)}</ul>}
      </>}
    </WorkspaceDialog>}
    {confirm && <FeeActionDialog title={confirm.kind === 'delete' ? 'Xóa bản nháp khoản thu tiện ích?' : 'Phát hành khoản thu tiện ích?'} busy={busy} onClose={() => { setConfirm(null); setError('') }}>
      {error && <p className="form-error" role="alert">{error}</p>}
      <p>{confirm.kind === 'delete' ? `Phí ${utilityLabels[confirm.invoice.type]} · ${periodLabel(confirm.invoice.month)}. Bản nháp và phân bổ đã lưu sẽ bị xóa.` : `${utilityLabels[confirm.invoice.service_type]} · ${periodLabel(confirm.invoice.period_month)} · ${confirm.invoice.lines.length} hộ · ${formatVnd(String(confirm.invoice.total_amount))}. Phát hành tạo công nợ; sau đó không thể sửa hoặc xóa bản nháp.`}</p>
      <div className="fee-dialog-actions"><button type="button" data-cancel className="secondary-button" disabled={busy} onClick={() => setConfirm(null)}>Hủy</button><button type="button" className="primary-button" disabled={busy} onClick={confirmAction}>{confirm.kind === 'delete' ? 'Xóa bản nháp' : 'Phát hành khoản thu'}</button></div>
    </FeeActionDialog>}
  </div>
}
