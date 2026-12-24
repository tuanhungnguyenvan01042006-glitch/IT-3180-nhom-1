import { useEffect, useState } from 'react'
import { request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'
import type { Space } from '../parking/ParkingPage'
import '../components/service-workspace.css'

type Vehicle = { id: number; plate: string; type: string; startsOn: string; endsOn: string | null }
type RegistrationRequest = { id: number; request_kind: 'REGISTER' | 'CANCEL'; created_at: string; plate: string; vehicle_type: string; start_month: string; status: string; reason: string | null; household_code: string; apartment_number: string | null }
type Parking = { vehicles: Vehicle[]; spaces: Space[]; requests: RegistrationRequest[] }
const nextMonth = () => { const current = new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Ho_Chi_Minh',year:'numeric',month:'2-digit'}).format(new Date()); const [year,month]=current.split('-').map(Number); return `${month===12?year+1:year}-${String(month===12?1:month+1).padStart(2,'0')}` }
const name = (v: string) => v === 'CAR' ? 'Ô tô' : 'Xe máy'

export default function ResidentParking() {
  const [data,setData] = useState<Parking | null>(null)
  const [dialog,setDialog] = useState<'register' | Vehicle | null>(null)
  const [plate,setPlate] = useState('')
  const [type,setType] = useState('MOTORBIKE')
  const [startMonth,setStartMonth] = useState(nextMonth)
  const [busy,setBusy] = useState(false)
  const [error,setError] = useState('')
  const [notice,setNotice] = useState('')
  const refresh = () => request<Parking>('/api/resident-portal/vehicles').then(setData)
  useEffect(() => {
    const load = () => request<Parking>('/api/resident-portal/vehicles').then(setData)
      .catch(e => setError(e instanceof Error ? e.message : 'Không tải được nhà xe.'))
    void load()
    const timer = window.setInterval(() => { if (!document.hidden) void load() },30000)
    return () => window.clearInterval(timer)
  }, [])
  function open() { setStartMonth(nextMonth()); setPlate(''); setType('MOTORBIKE'); setError(''); setNotice(''); setDialog('register') }
  async function submit(e: React.FormEvent) {
    e.preventDefault()
    if (!dialog || busy) return
    setBusy(true); setError(''); setNotice('')
    try {
      if (dialog === 'register') await request('/api/resident-portal/vehicles','POST',{ plate,type,startMonth })
      else await request('/api/resident-portal/vehicles/' + dialog.id + '/stop','POST')
      setNotice(dialog === 'register' ? 'Đã gửi yêu cầu đăng ký. Vui lòng chờ Admin xét duyệt.' : 'Đã gửi yêu cầu hủy đăng ký. Phí chỉ được điều chỉnh sau khi Admin duyệt.')
      setDialog(null); await refresh()
    } catch(e) { setError(e instanceof Error ? e.message : 'Không thực hiện được yêu cầu.') }
    finally { setBusy(false) }
  }
  const selected = data?.spaces.find(s => s.type === type)
  return <section className="service-workspace">
    <header className="page-heading"><div><p className="eyebrow">KHÔNG GIAN CƯ DÂN</p><h1>Đăng ký phương tiện</h1><p>Quản lý xe của hộ và theo dõi chỗ trống trong nhà xe.</p></div>
      <button className="primary-button" onClick={open}>＋ Đăng ký xe</button></header>
    {error && !dialog && <p className="form-error" role="alert">{error}</p>}
    {notice && <p className="form-notice" role="status">{notice}</p>}
    {!data && !error && <p role="status">Đang tải phương tiện…</p>}
    {data && <section className="form-card service-panel"><div className="service-panel-head"><h2>Danh sách xe đã đăng ký</h2><p>Phí tháng hiện tại được giữ khi ngừng đăng ký.</p>
      <dl className="parking-capacity-summary" aria-label="Chỗ trống và giới hạn đăng ký của hộ">{data.spaces.map(s => <div key={s.type}><dt>{name(s.type)}</dt><dd>Còn <strong>{s.available.toLocaleString('vi-VN')}</strong> chỗ <span>· Hộ đã đăng ký {s.householdCount}/{s.householdLimit} xe</span></dd></div>)}</dl>
    </div>
      {data.vehicles.length ? <div className="table-wrap"><table><thead><tr><th>Biển số</th><th>Loại</th><th>Tháng bắt đầu</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
        <tbody>{data.vehicles.map(v => <tr key={v.id}><td>{v.plate}</td><td>{name(v.type)}</td><td>{v.startsOn.slice(0,7).split('-').reverse().join('/')}</td>
          <td>{v.endsOn ? (v.endsOn.slice(0,7) >= nextMonth() ? `Hủy từ ${v.endsOn.slice(0,7).split('-').reverse().join('/')}` : 'Đã hủy đăng ký') : data.requests.some(r => r.plate === v.plate && r.request_kind === 'CANCEL' && r.status === 'PENDING') ? 'Chờ duyệt hủy' : 'Đã đăng ký thành công'}</td><td>{!v.endsOn && <button disabled={data.requests.some(r => r.plate === v.plate && r.request_kind === 'CANCEL' && r.status === 'PENDING')} className="secondary-button" onClick={() => { setError(''); setNotice(''); setDialog(v) }}>Hủy đăng ký xe</button>}</td></tr>)}</tbody>
      </table></div> : <div className="empty-state">Hộ chưa đăng ký xe.</div>}
    </section>}
    {data && <section className="form-card service-panel"><div className="service-panel-head"><h2>Yêu cầu đăng ký / hủy đăng ký</h2><p>Theo dõi kết quả xét duyệt của hộ.</p></div>{data.requests.length ? <div className="table-wrap"><table><thead><tr><th>Biển số</th><th>Loại xe</th><th>Yêu cầu</th><th>Hiệu lực từ</th><th>Ngày lập đơn</th><th>Trạng thái</th><th>Mô tả</th></tr></thead><tbody>{data.requests.map(r => <tr key={r.id}><td>{r.plate}</td><td>{name(r.vehicle_type)}</td><td>{r.request_kind === 'CANCEL' ? 'Hủy đăng ký' : 'Đăng ký'}</td><td>{r.start_month.split('-').reverse().join('/')}</td><td>{new Date(r.created_at).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' })}</td><td>{r.status==='PENDING'?'Chờ xét duyệt':r.status==='APPROVED'?'Đã duyệt':'Đã từ chối'}</td><td className="parking-response">{r.reason || (r.status === 'APPROVED' ? 'Duyệt xe thành công.' : '—')}</td></tr>)}</tbody></table></div>:<div className="empty-state">Chưa có yêu cầu đăng ký.</div>}</section>}
    {dialog && <WorkspaceDialog title={dialog === 'register' ? 'Gửi yêu cầu đăng ký xe' : 'Gửi yêu cầu hủy đăng ký xe'} busy={busy} onClose={() => setDialog(null)}>
      <form className="form-stack" onSubmit={submit}>
        {error && <p className="form-error" role="alert">{error}</p>}
        {dialog === 'register' ? <>
          <label>Loại xe<select value={type} onChange={e => setType(e.target.value)}><option value="MOTORBIKE">Xe máy</option><option value="CAR">Ô tô</option></select></label>
          {selected && <small>Còn {selected.available} chỗ · Hộ đã đăng ký {selected.householdCount}/{selected.householdLimit}</small>}
          <label>Tháng bắt đầu<input type="month" required min={nextMonth()} value={startMonth} onChange={e => setStartMonth(e.target.value)} /></label>
          <label>Biển số<input required maxLength={20} value={plate} onChange={e => setPlate(e.target.value)} placeholder="Ví dụ 29A1-12345" /></label>
          <p>Phí tháng là {type === 'CAR' ? '1.200.000' : '70.000'} đ/xe. Chỉ tính phí sau khi được duyệt, từ tháng bắt đầu đã chọn. Thông tin hộ được tự động gửi kèm.</p>
        </> : <p>Hủy đăng ký xe {dialog.plate} từ tháng {nextMonth().split('-').reverse().join('/')}? Yêu cầu cần Admin duyệt. Phí tháng hiện tại được giữ nguyên; xe không tính phí từ tháng hủy sau khi được duyệt.</p>}
        <button className="primary-button" disabled={busy}>{dialog === 'register' ? 'Gửi yêu cầu' : 'Gửi yêu cầu hủy'}</button>
      </form>
    </WorkspaceDialog>}
  </section>
}
