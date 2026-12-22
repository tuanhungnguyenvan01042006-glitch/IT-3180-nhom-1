import { useEffect, useImperativeHandle, useState, type Ref } from 'react'
import { request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'
import type { Household } from '../households/householdApi'
import '../components/service-workspace.css'

type Invoice = { id: number; type: string; month: string; reference: string; issuedOn: string; dueOn: string; total: number; note: string | null; feeId: number | null }
type Draft = { type: string; month: string; reference: string; issuedOn: string; dueOn: string; total: string; note: string }
type Preview = { allocated: number; difference: number }
type Detail = { id: number; service_type: string; period_month: string; reference_code: string; issued_on: string; due_on: string; total_amount: number; note: string; fee_id: number | null; lines: { household_id: number; code: string; amount: number; effective_amount: number }[]; adjustments: { id: number; old_amount: number; new_amount: number; reason: string }[] }
const labels: Record<string,string> = { ELECTRICITY: 'Điện', WATER: 'Nước', INTERNET: 'Internet' }
const blank = (): Draft => ({ type: 'ELECTRICITY', month: '', reference: '', issuedOn: '', dueOn: '', total: '', note: '' })
const money = (v: number) => Number(v).toLocaleString('vi-VN') + ' đ'

type UtilityManagerHandle = { openCreate: () => void; openTypes: () => void; openActive: () => void }
export default function UtilityPage({ ref, onUpdated }: { ref?: Ref<UtilityManagerHandle>; onUpdated?: () => void | Promise<void> }) {
  const [listOpen,setListOpen] = useState(false)
  const [typesOpen,setTypesOpen] = useState(false)
  const [invoices,setInvoices] = useState<Invoice[]>([])
  const [homes,setHomes] = useState<Household[]>([])
  const [draft,setDraft] = useState<Draft>(blank)
  const [editing,setEditing] = useState<number | 'new' | null>(null)
  const [detail,setDetail] = useState<Detail | null>(null)
  const [amounts,setAmounts] = useState<Record<number,string>>({})
  const [preview,setPreview] = useState<Preview | null>(null)
  const [adjust,setAdjust] = useState<number | null>(null)
  const [newAmount,setNewAmount] = useState('')
  const [reason,setReason] = useState('')
  const [filter,setFilter] = useState('')
  const [filterMonth,setFilterMonth] = useState(() => new Intl.DateTimeFormat('en-CA', {timeZone:'Asia/Ho_Chi_Minh',year:'numeric',month:'2-digit'}).format(new Date()))
  const [error,setError] = useState('')
  const [notice,setNotice] = useState('')
  const [busy,setBusy] = useState(false)
  const refresh = async () => setInvoices(await request<Invoice[]>('/api/utilities'))
  useEffect(() => {
    void refresh().catch(e => setError(e.message))
    void (async () => {
      const first=await request<{items: Household[]; totalPages: number}>('/api/households?size=100&status=ACTIVE')
      const all=[...first.items]
      for(let i=1;i<first.totalPages;i++) all.push(...(await request<{items: Household[]}>(`/api/households?size=100&status=ACTIVE&page=${i}`)).items)
      setHomes(all)
    })().catch(e => setError(e.message))
  }, [])
  async function run(fn: () => Promise<void>) {
    if(busy) return
    setBusy(true); setError(''); setNotice('')
    try { await fn() } catch(e) { setError(e instanceof Error ? e.message : 'Có lỗi xảy ra.') } finally { setBusy(false) }
  }
  function edit(i?: Invoice) {
    setEditing(i?.id ?? 'new'); setError('')
    setDraft(i ? { type:i.type, month:i.month.slice(0,7), reference:i.reference, issuedOn:i.issuedOn, dueOn:i.dueOn, total:String(i.total), note:i.note ?? '' } : blank())
  }
  useImperativeHandle(ref, () => ({
    openCreate: () => { setListOpen(false); setNotice(''); edit() },
    openTypes: () => { setTypesOpen(true); setError('') },
    openActive: () => { setListOpen(true); setError(''); void refresh().catch(e => setError(e.message)) },
  }))
  async function open(id: number) {
    const d=await request<Detail>('/api/utilities/' + id)
    setDetail(d); setAmounts({}); setPreview(null); setAdjust(null)
  }
  const lines = () => Object.entries(amounts).filter(([,v]) => v !== '').map(([id,v]) => ({ householdId:Number(id), amount:v }))
  const visible = invoices.filter(i => (!filter || i.type === filter) && (!filterMonth || i.month.slice(0,7) === filterMonth))
  return <div className="utility-manager">
    {error && !editing && !detail && !listOpen && <p className="form-error" role="alert">{error}</p>}
    {notice && <p className="form-notice" role="status">{notice}</p>}
    {typesOpen && <WorkspaceDialog title="Phí tiện ích" busy={busy} onClose={() => setTypesOpen(false)}>
      <p className="fee-catalog-description">Phí thu theo tháng, phân bổ theo số tiền của từng hộ.</p>
      <ul className="fee-list">{Object.entries(labels).map(([code,label]) => <li key={code}><strong>Phí {label.toLowerCase() === 'internet' ? 'Internet' : label.toLowerCase()}</strong><span>Thu theo tháng · Số tiền theo từng hộ</span></li>)}</ul>
    </WorkspaceDialog>}
    {listOpen && editing === null && !detail && <WorkspaceDialog title="Danh sách khoản thu trong tháng" busy={busy} onClose={() => setListOpen(false)}>
    {error && <p className="form-error" role="alert">{error}</p>}
    <section className="service-panel"><div className="service-panel-head"><p>Chọn khoản thu để xem chi tiết hoặc phân bổ cho từng hộ.</p>
      <div className="service-toolbar"><span className="count-badge">{visible.length} khoản thu</span><label className="field">Tháng <input type="month" value={filterMonth} onChange={e => setFilterMonth(e.target.value)} /></label><label className="field">Dịch vụ <select value={filter} onChange={e => setFilter(e.target.value)}><option value="">Tất cả</option>{Object.entries(labels).map(([k,v]) => <option key={k} value={k}>{v}</option>)}</select></label></div></div>
    {visible.length === 0 ? <div className="empty-state">Không có khoản thu phù hợp với bộ lọc.</div> : <div className="table-wrap"><table><thead><tr><th>Dịch vụ</th><th>Kỳ</th><th>Mã tham chiếu</th><th>Trạng thái</th><th>Thao tác</th></tr></thead><tbody>
      {visible.map(i => <tr key={i.id}><td>{labels[i.type]}</td><td>{i.month.slice(0,7).split('-').reverse().join('/')}</td><td>{i.reference}</td><td><span className={'status-badge ' + (i.feeId ? 'status-active' : 'status-pending')}><span/>{i.feeId ? 'Đã phát hành' : 'Nháp'}</span></td><td>
        {!i.feeId && <button className="secondary-button" onClick={() => edit(i)}>Sửa</button>} <button className="secondary-button" onClick={() => void run(() => open(i.id))}>Chi tiết</button>
      </td></tr>)}
    </tbody></table></div>}</section></WorkspaceDialog>}
    {editing !== null && <WorkspaceDialog title={editing === 'new' ? 'Tạo khoản thu tiện ích' : 'Sửa khoản thu tiện ích'} busy={busy} onClose={() => setEditing(null)}>
      <form className="form-stack" onSubmit={e => { e.preventDefault(); void run(async () => {
        let id = editing
        if (editing === 'new') id = (await request<{id: number}>('/api/utilities','POST',draft)).id
        else await request('/api/utilities/' + editing,'PUT',draft)
        setEditing(null); await refresh(); await open(Number(id)); setNotice('Đã lưu khoản thu nháp. Phân bổ số tiền cho các hộ để phát hành.')
      }) }}>
        {error && <p role="alert">{error}</p>}
        <label>Dịch vụ <select value={draft.type} onChange={e => setDraft({...draft,type:e.target.value})}>{Object.entries(labels).map(([k,v]) => <option key={k} value={k}>{v}</option>)}</select></label>
        {(['month','reference','issuedOn','dueOn','total','note'] as const).map((key,index) => <label key={key}>{['Kỳ thu','Mã hóa đơn','Ngày phát hành','Hạn thanh toán','Tổng hóa đơn','Ghi chú'][index]}
          <input required={key !== 'note'} type={key === 'month' ? 'month' : key === 'issuedOn' || key === 'dueOn' ? 'date' : key === 'total' ? 'number' : 'text'}
            min={key === 'total' ? '0' : undefined} step={key === 'total' ? '0.01' : undefined} value={draft[key]}
            onChange={e => setDraft({...draft,[key]:e.target.value})}/></label>)}
        <button className="primary-button" disabled={busy}>Lưu và phân bổ</button>
      </form>
    </WorkspaceDialog>}
    {detail && <WorkspaceDialog title={'Khoản thu ' + detail.reference_code} busy={busy} onClose={() => setDetail(null)}>
      {error && <p role="alert">{error}</p>}
      <p>Tổng hóa đơn {money(detail.total_amount)}</p>
      {!detail.fee_id ? <>
        <p>Nhập số tiền phải đóng cho từng hộ cần thu, sau đó chọn Xem trước. Có thể bỏ trống các hộ chưa áp dụng.</p>
        {!homes.length && <p role="status">Chưa có hộ đang hoạt động để phân bổ.</p>}
        {homes.map(h => <label className="field" key={h.id}>{h.code} · Số tiền (đ)<input type="number" min="0" step="0.01" value={amounts[Number(h.id)] ?? ''} onChange={e => { setAmounts({...amounts,[h.id]:e.target.value}); setPreview(null); setError('') }}/></label>)}
        <button className="secondary-button" disabled={busy || !homes.length} onClick={() => {
          if (!lines().length) { setError('Vui lòng nhập số tiền cho ít nhất một hộ trước khi xem trước.'); return }
          void run(async () => setPreview(await request<Preview>('/api/utilities/' + detail.id + '/preview','POST',lines())))
        }}>Xem trước</button>
        {preview && <><p>Đã phân bổ {money(preview.allocated)}. Chênh lệch {money(preview.difference)}.</p>
          <button className="primary-button" disabled={busy} onClick={() => void run(async () => {
            await request('/api/utilities/' + detail.id + '/publish','POST',lines()); setDetail(null); await refresh(); await onUpdated?.(); setNotice('Đã phát hành khoản thu tiện ích và cập nhật công nợ.')
          })}>Xác nhận phát hành</button></>}
      </> : <>
        {detail.lines.map(l => <p key={l.household_id}>{l.code} · {money(l.effective_amount)} <button className="secondary-button" onClick={() => { setAdjust(l.household_id); setNewAmount(String(l.effective_amount)); setReason('') }}>Sửa phí của hộ</button></p>)}
        {adjust !== null && <form className="form-stack" onSubmit={e => { e.preventDefault(); void run(async () => {
          await request('/api/utilities/' + detail.id + '/households/' + adjust + '/adjust','POST',{ amount:newAmount,reason }); await open(detail.id); await onUpdated?.(); setNotice('Đã điều chỉnh phí của hộ và lưu lịch sử.')
        }) }}><label>Số tiền mới <input required type="number" min="0" step="0.01" value={newAmount} onChange={e => setNewAmount(e.target.value)}/></label>
          <label>Lý do <input required maxLength={500} value={reason} onChange={e => setReason(e.target.value)}/></label><button disabled={busy} className="primary-button">Lưu điều chỉnh</button></form>}
        <h3>Lịch sử điều chỉnh</h3>{detail.adjustments.map(a => <p key={a.id}>{money(a.old_amount)} → {money(a.new_amount)} · {a.reason}</p>)}
      </>}
    </WorkspaceDialog>}
  </div>
}
