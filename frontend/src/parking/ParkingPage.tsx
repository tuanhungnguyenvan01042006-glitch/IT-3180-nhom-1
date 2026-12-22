import { useEffect, useState } from 'react'
import { request } from '../api'
import '../components/service-workspace.css'

type Vehicle = { id: number; householdCode: string; plate: string; type: string; startsOn: string; endsOn: string | null }
export type Space = { type: string; capacity: number; occupied: number; available: number; householdCount: number; householdLimit: number }
const name = (v: string) => v === 'CAR' ? 'Ô tô' : 'Xe máy'
const date = (v: string) => v.split('-').reverse().join('/')

export default function ParkingPage({ embedded = false }: { embedded?: boolean }) {
  const [vehicles,setVehicles] = useState<Vehicle[]>([])
  const [spaces,setSpaces] = useState<Space[]>([])
  const [search,setSearch] = useState('')
  const [error,setError] = useState('')
  useEffect(() => {
    const load = () => Promise.all([request<Vehicle[]>('/api/parking/vehicles'),request<Space[]>('/api/parking/spaces')])
      .then(([v,s]) => { setVehicles(v); setSpaces(s); setError('') })
      .catch(e => setError(e instanceof Error ? e.message : 'Không tải được nhà xe.'))
    void load()
    const timer = window.setInterval(() => { if (!document.hidden) void load() },30000)
    return () => window.clearInterval(timer)
  }, [])
  const filtered = vehicles.filter(v => (v.plate + ' ' + v.householdCode).toUpperCase().replace(/[ .-]/g,'').includes(search.toUpperCase().replace(/[ .-]/g,'')))
  return <section className="service-workspace parking-management">
    {!embedded && <header className="page-heading"><div><p className="eyebrow">KHÔNG GIAN QUẢN TRỊ</p><h1>Quản lý nhà xe</h1><p>Theo dõi chỗ trống và phương tiện do cư dân đăng ký.</p></div></header>}
    {error && <p className="form-error" role="alert">{error}</p>}
    <section className="form-card service-panel"><div className="service-panel-head parking-list-heading">
      <div className="parking-list-title"><div><h2>Danh sách phương tiện <span className="parking-vehicle-count">{filtered.length} phương tiện</span></h2><p>Tra cứu phương tiện theo biển số hoặc mã hộ.</p></div>
        <label className="field parking-search">Tìm biển số hoặc mã hộ<input placeholder="Nhập biển số hoặc mã hộ" value={search} onChange={e => setSearch(e.target.value)} /></label>
      </div>
      <dl className="parking-capacity-summary" aria-label="Tình trạng chỗ đỗ xe">{spaces.map(s => <div key={s.type}><dt>{name(s.type)}</dt><dd><strong>{s.available.toLocaleString('vi-VN')}</strong> / {s.capacity.toLocaleString('vi-VN')} chỗ trống <span>· Đang dùng {s.occupied.toLocaleString('vi-VN')}</span></dd></div>)}</dl>
    </div>
      {filtered.length ? <div className="table-wrap"><table><thead><tr><th>Hộ</th><th>Biển số</th><th>Loại</th><th>Ngày đăng ký</th><th>Ngày ngừng</th></tr></thead><tbody>
        {filtered.map(v => <tr key={v.id}><td>{v.householdCode}</td><td>{v.plate}</td><td>{name(v.type)}</td><td>{date(v.startsOn)}</td><td>{v.endsOn ? date(v.endsOn) : 'Đang đăng ký'}</td></tr>)}
      </tbody></table></div> : <div className="empty-state">Không có phương tiện phù hợp.</div>}
    </section>
  </section>
}
