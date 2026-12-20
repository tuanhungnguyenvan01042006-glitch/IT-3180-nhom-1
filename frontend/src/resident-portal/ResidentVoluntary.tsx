import { useEffect, useState } from 'react'
import { request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'

type Campaign = { id: number; name: string; startsOn: string | null; endsOn: string | null; open: boolean; contributed: string }
type Receipt = { id: number; voluntary_fee_id: number; amount: number; recorded_at: string; status: string }
type Claim = { id: number; voluntary_fee_id: number | null; status: string; review_note: string | null; amount: number }
type Data = { householdCode: string; campaigns: Campaign[]; receipts: Receipt[] }
const money = (value: string | number) => Number(value).toLocaleString('vi-VN') + ' đ'
const date = (value: string | null) => value ? value.slice(0,10).split('-').reverse().join('/') : 'Chưa có'
const imageData = (file: File) => new Promise<string>((resolve,reject) => {
  const reader=new FileReader()
  reader.onload=()=>resolve(String(reader.result).split(',')[1])
  reader.onerror=()=>reject(new Error('Không đọc được ảnh.'))
  reader.readAsDataURL(file)
})

export default function ResidentVoluntary() {
  const [data,setData]=useState<Data | null>(null)
  const [claims,setClaims]=useState<Claim[]>([])
  const [selected,setSelected]=useState<Campaign | null>(null)
  const [amount,setAmount]=useState('')
  const [file,setFile]=useState<File | null>(null)
  const [error,setError]=useState('')
  const [notice,setNotice]=useState('')
  const [busy,setBusy]=useState(false)
  const load=async (signal?: AbortSignal) => {
    const [d,c]=await Promise.all([request<Data>('/api/resident-portal/voluntary','GET',undefined,signal),
      request<Claim[]>('/api/resident-portal/payment-claims','GET',undefined,signal)])
    if (!signal?.aborted) { setData(d); setClaims(c) }
  }
  useEffect(() => {
    const controller=new AbortController()
    const refresh=()=>void load(controller.signal).catch(e=>{ if (!controller.signal.aborted) setError(e instanceof Error ? e.message : 'Không tải được đóng góp.') })
    refresh()
    const timer=window.setInterval(()=>{ if (!document.hidden) refresh() },30000)
    return ()=>{ window.clearInterval(timer); controller.abort() }
  }, [])
  const latest=(id:number)=>claims.find(c=>Number(c.voluntary_fee_id)===id)
  async function submit(event: React.FormEvent) {
    event.preventDefault()
    if (!selected || !file || busy) return
    if (!['image/png','image/jpeg'].includes(file.type) || file.size>2097152) { setError('Chọn ảnh PNG hoặc JPEG tối đa 2 MB.'); return }
    setBusy(true); setError('')
    try {
      await request('/api/resident-portal/voluntary-claims','POST',{feeId:String(selected.id),amount,image:await imageData(file)})
      await load(); setSelected(null); setNotice('Đã gửi minh chứng đóng góp, vui lòng chờ quản lý duyệt.')
    } catch (e) { setError(e instanceof Error ? e.message : 'Không gửi được minh chứng.') }
    finally { setBusy(false) }
  }
  return <section className="form-card service-panel"><div className="service-panel-head"><h2>Đóng góp tự nguyện{data && ` · ${data.householdCode}`}</h2>
    <p>Chọn đợt đang nhận đóng góp và nhập số tiền bạn muốn ủng hộ.</p></div>
    {error && !selected && <p className="form-error" role="alert">{error}</p>}{notice && <p className="form-notice" role="status">{notice}</p>}
    {!data && !error && <p role="status">Đang tải đóng góp…</p>}
    {data && (data.campaigns.length ? <div className="table-wrap"><table><thead><tr><th>Đợt đóng góp</th><th>Thời gian</th><th>Hộ đã đóng</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
      <tbody>{data.campaigns.map(c=><tr key={c.id}><td>{c.name}</td><td>{date(c.startsOn)} – {date(c.endsOn)}</td><td>{money(c.contributed)}</td>
        <td>{latest(c.id)?.status==='PENDING' ? 'Chờ duyệt' : c.open ? 'Đang nhận' : 'Đã kết thúc'}</td><td>
          <button className="secondary-button" disabled={!c.open || latest(c.id)?.status==='PENDING'} onClick={()=>{ setSelected(c); setAmount(''); setFile(null); setError(''); setNotice('') }}>Gửi minh chứng</button></td></tr>)}</tbody></table></div>
      : <div className="empty-state">Chưa có đợt đóng góp đang mở hoặc lịch sử của hộ.</div>)}
    {data && data.receipts.length>0 && <div className="service-panel-head"><h2>Lịch sử đóng góp</h2>
      {data.receipts.map(r=><p key={r.id}>{data.campaigns.find(c=>c.id===Number(r.voluntary_fee_id))?.name ?? 'Đóng góp'} · {date(r.recorded_at)} · {money(r.amount)} · {r.status==='CANCELLED' ? 'Đã hủy' : 'Đã ghi nhận'}</p>)}</div>}
    {claims.some(c=>c.voluntary_fee_id && c.status==='REJECTED') && <div className="service-panel-head"><h2>Minh chứng bị từ chối</h2>
      {claims.filter(c=>c.voluntary_fee_id && c.status==='REJECTED').map(c=><p key={c.id}>{data?.campaigns.find(f=>f.id===Number(c.voluntary_fee_id))?.name} · {c.review_note}</p>)}</div>}
    {selected && <WorkspaceDialog title={selected.name} busy={busy} onClose={()=>setSelected(null)}>
      <form className="form-stack" onSubmit={submit}>{error && <p className="form-error" role="alert">{error}</p>}
        <label className="field">Số tiền đóng góp<input type="number" min="0.01" step="0.01" required value={amount} onChange={e=>setAmount(e.target.value)} /></label>
        <label className="field">Ảnh minh chứng hoặc mã QR<input type="file" accept="image/png,image/jpeg" required onChange={e=>setFile(e.target.files?.[0] ?? null)} /><small>PNG hoặc JPEG, tối đa 2 MB.</small></label>
        <button className="primary-button" disabled={busy || !file}>Xác nhận đã chuyển tiền</button>
      </form>
    </WorkspaceDialog>}
  </section>
}
