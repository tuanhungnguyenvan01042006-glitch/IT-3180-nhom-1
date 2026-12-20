import { useEffect, useState } from 'react'
import { request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'
import type { Space } from '../parking/ParkingPage'

type Vehicle = { id: number; plate: string; type: string; startsOn: string; endsOn: string | null }
type Parking = { vehicles: Vehicle[]; spaces: Space[] }
const name = (v: string) => v === 'CAR' ? 'Ô tô' : 'Xe máy'
const date = (v: string) => v.split('-').reverse().join('/')

export default function ResidentParking() {
  const [data,setData] = useState<Parking | null>(null)
  const [dialog,setDialog] = useState<'register' | Vehicle | null>(null)
  const [plate,setPlate] = useState('')
  const [type,setType] = useState('MOTORBIKE')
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
  function open() { setPlate(''); setType('MOTORBIKE'); setError(''); setNotice(''); setDialog('register') }
  async function submit(e: React.FormEvent) {
    e.preventDefault()
    if (!dialog || busy) return
    setBusy(true); setError(''); setNotice('')
    try {
      if (dialog === 'register') await request('/api/resident-portal/vehicles','POST',{ plate,type })
      else await request('/api/resident-portal/vehicles/' + dialog.id + '/stop','POST')
      setNotice(dialog === 'register' ? 'Đã đăng ký phương tiện. Phí được cập nhật theo kỳ áp dụng.' : 'Đã ngừng đăng ký. Phí tháng hiện tại được giữ nguyên.')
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
    {data && <><div className="parking-spaces">{data.spaces.map(s => <section className="form-card" key={s.type}>
      <h2>{name(s.type)}</h2><p>Còn {s.available.toLocaleString('vi-VN')} chỗ trong nhà xe</p>
      <small>Hộ đã đăng ký {s.householdCount}/{s.householdLimit} xe</small>
    </section>)}</div>
    <section className="form-card service-panel"><div className="service-panel-head"><h2>Danh sách xe</h2><p>Phí tháng hiện tại được giữ khi ngừng đăng ký.</p></div>
      {data.vehicles.length ? <div className="table-wrap"><table><thead><tr><th>Biển số</th><th>Loại</th><th>Ngày đăng ký</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
        <tbody>{data.vehicles.map(v => <tr key={v.id}><td>{v.plate}</td><td>{name(v.type)}</td><td>{date(v.startsOn)}</td>
          <td>{v.endsOn ? 'Đã ngừng' : 'Đang đăng ký'}</td><td>{!v.endsOn && <button className="secondary-button" onClick={() => { setError(''); setNotice(''); setDialog(v) }}>Ngừng đăng ký</button>}</td></tr>)}</tbody>
      </table></div> : <div className="empty-state">Hộ chưa đăng ký xe.</div>}
    </section></>}
    {dialog && <WorkspaceDialog title={dialog === 'register' ? 'Đăng ký phương tiện' : 'Ngừng đăng ký xe'} busy={busy} onClose={() => setDialog(null)}>
      <form className="form-stack" onSubmit={submit}>
        {error && <p className="form-error" role="alert">{error}</p>}
        {dialog === 'register' ? <>
          <label>Loại xe<select value={type} onChange={e => setType(e.target.value)}><option value="MOTORBIKE">Xe máy</option><option value="CAR">Ô tô</option></select></label>
          {selected && <small>Còn {selected.available} chỗ · Hộ đã đăng ký {selected.householdCount}/{selected.householdLimit}</small>}
          <label>Biển số<input required maxLength={20} value={plate} onChange={e => setPlate(e.target.value)} placeholder="Ví dụ 29A1-12345" /></label>
          <p>Phí tháng là {type === 'CAR' ? '1.200.000' : '70.000'} đ/xe. Sau hạn đóng, phí bắt đầu từ tháng sau.</p>
        </> : <p>Ngừng đăng ký xe {dialog.plate}? Phí tháng hiện tại được giữ nguyên, từ tháng sau không tính xe này.</p>}
        <button className="primary-button" disabled={busy}>{dialog === 'register' ? 'Xác nhận đăng ký' : 'Xác nhận ngừng'}</button>
      </form>
    </WorkspaceDialog>}
  </section>
}
