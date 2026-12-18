import { useEffect, useState } from 'react'
import { request } from '../api'
import { type Household } from '../households/householdApi'
import WorkspaceDialog from '../components/WorkspaceDialog'
import '../components/service-workspace.css'

type Vehicle = { id: number; householdId: number; householdCode: string; plate: string; type: string; startsOn: string; endsOn: string | null }
type Draft = { householdId: string; plate: string; type: string; startsOn: string; endsOn: string }
type Line = { householdId: string; householdCode: string; bikes: number; cars: number; bikeRate: string; carRate: string; amount: string }
const blank = (): Draft => ({ householdId: '', plate: '', type: 'MOTORBIKE', startsOn: '', endsOn: '' })
const money = (v: string) => Number(v).toLocaleString('vi-VN') + ' đ'
export default function ParkingPage() {
  const [vehicles,setVehicles] = useState<Vehicle[]>([])
  const [homes,setHomes] = useState<Household[]>([])
  const [draft,setDraft] = useState<Draft>(blank)
  const [dialog,setDialog] = useState<number | 'new' | null>(null)
  const [search,setSearch] = useState('')
  const [error,setError] = useState('')
  const [notice,setNotice] = useState('')
  const [busy,setBusy] = useState(false)
  const [tab,setTab] = useState<'vehicles' | 'fees'>('vehicles')
  const [month,setMonth] = useState('')
  const [cutoff,setCutoff] = useState('')
  const [dueDate,setDueDate] = useState('')
  const [lines,setLines] = useState<Line[] | null>(null)
  const refresh = async () => { setVehicles(await request<Vehicle[]>('/api/parking/vehicles')) }
  useEffect(() => {
    void refresh().catch(e => setError(e.message))
    void (async () => {
      const first = await request<{items: Household[]; totalPages: number}>('/api/households?size=100&status=ACTIVE')
      const all = [...first.items]
      for (let i=1;i<first.totalPages;i++) all.push(...(await request<{items: Household[]}>(`/api/households?size=100&status=ACTIVE&page=${i}`)).items)
      setHomes(all)
    })().catch(e => setError(e.message))
  }, [])
  async function run(action: () => Promise<void>) {
    if (busy) return
    setBusy(true); setError(''); setNotice('')
    try { await action() } catch(e) { setError(e instanceof Error ? e.message : 'Có lỗi xảy ra.') } finally { setBusy(false) }
  }
  function edit(v?: Vehicle) {
    setError(''); setDialog(v?.id ?? 'new')
    setDraft(v ? { householdId: String(v.householdId), plate: v.plate, type: v.type, startsOn: v.startsOn, endsOn: v.endsOn ?? '' } : blank())
  }
  async function save() {
    await request('/api/parking/vehicles' + (dialog === 'new' ? '' : '/' + dialog), dialog === 'new' ? 'POST' : 'PUT',
      { ...draft, householdId: Number(draft.householdId), endsOn: draft.endsOn || null })
    setDialog(null); await refresh(); setNotice('Đã lưu phương tiện.')
  }
  const filtered = vehicles.filter(v => (v.plate + ' ' + v.householdCode).toUpperCase().replace(/[ .-]/g,'').includes(search.toUpperCase().replace(/[ .-]/g,'')))
  const changePeriod = (setter: (v: string) => void, value: string) => { setter(value); setLines(null) }
  return <section className="service-workspace">
    <header className="page-heading"><div><p className="eyebrow">QUẢN LÝ KHOẢN THU</p><h1>Quản lý gửi xe</h1><p>Theo dõi phương tiện của hộ và phát hành phí gửi xe hàng tháng.</p></div>
      {tab === 'vehicles' && <button className="primary-button" onClick={() => edit()}><span aria-hidden="true">＋</span> Thêm phương tiện</button>}</header>
    <nav className="service-tabs" aria-label="Quản lý gửi xe"><button aria-pressed={tab === 'vehicles'} onClick={() => setTab('vehicles')}><span className="service-tab-icon" aria-hidden="true">▤</span><span><strong>Phương tiện</strong><small>Danh sách xe theo hộ</small></span></button>
      <button aria-pressed={tab === 'fees'} onClick={() => setTab('fees')}><span className="service-tab-icon" aria-hidden="true">▦</span><span><strong>Phí gửi xe</strong><small>Quy trình thu hàng tháng</small></span></button></nav>
    {error && <p className="form-error" role="alert">{error}</p>}
    {notice && <p className="form-notice" role="status">{notice}</p>}
    {tab === 'vehicles' ? <>
      <section className="form-card service-panel"><div className="service-panel-head"><h2>Danh sách phương tiện</h2><p>Tra cứu phương tiện theo biển số hoặc mã hộ gia đình.</p>
      <div className="service-toolbar"><span className="count-badge">{filtered.length} phương tiện</span><label className="field" htmlFor="plate-search">Tìm biển số hoặc mã hộ<input id="plate-search" placeholder="Nhập biển số hoặc mã hộ" value={search} onChange={e => setSearch(e.target.value)} /></label></div></div>
      {filtered.length > 0 && <div className="table-wrap"><table><thead><tr><th>Hộ</th><th>Biển số</th><th>Loại</th><th>Hiệu lực</th><th>Thao tác</th></tr></thead><tbody>
      {filtered.map(v => <tr key={v.id}><td>{v.householdCode}</td><td>{v.plate}</td><td>{v.type === 'CAR' ? 'Ô tô' : 'Xe máy'}</td><td>{v.startsOn} – {v.endsOn ?? 'Chưa kết thúc'}</td><td><button className="secondary-button" onClick={() => edit(v)}>Sửa / ngừng</button></td></tr>)}
      </tbody></table></div>}{!filtered.length && <div className="empty-state">Không có phương tiện phù hợp.</div>}</section>
    </> : <>
      <section className="form-card service-panel"><div className="service-panel-head"><h2>Phát hành phí gửi xe</h2><p>Chọn kỳ thu và ngày chốt để xem trước số tiền của từng hộ.</p></div><div className="service-panel-body">
      <div className="form-stack">
        <label>Kỳ thu <input type="month" value={month} onChange={e => changePeriod(setMonth,e.target.value)} /></label>
        <label>Ngày chốt <input type="date" value={cutoff} onChange={e => changePeriod(setCutoff,e.target.value)} /></label>
        <label>Hạn đóng <input type="date" value={dueDate} onChange={e => changePeriod(setDueDate,e.target.value)} /></label>
        <button className="primary-button" disabled={busy || !month || !cutoff || !dueDate} onClick={() => void run(async () => setLines(await request<Line[]>('/api/parking/preview','POST',{ month,cutoff,dueDate })))}>Xem trước</button>
      </div>
      {lines && <><div className="table-wrap"><table><thead><tr><th>Hộ</th><th>Xe máy</th><th>Ô tô</th><th>Số tiền</th></tr></thead><tbody>{lines.map(l => <tr key={l.householdId}><td>{l.householdCode}</td><td>{l.bikes}</td><td>{l.cars}</td><td>{money(l.amount)}</td></tr>)}</tbody></table></div>
        <p>Tổng {money(String(lines.reduce((n,l) => n + Number(l.amount),0)))}</p>
        <button className="primary-button" disabled={busy || !lines.length} onClick={() => void run(async () => {
          await request('/api/parking/publish','POST',{ request: { month,cutoff,dueDate }, expected: lines }); setLines(null); setNotice('Đã phát hành phí gửi xe.')
        })}>Xác nhận phát hành</button></>}</div></section>
    </>}
    {dialog !== null && <WorkspaceDialog title={dialog === 'new' ? 'Thêm phương tiện' : 'Sửa hoặc ngừng đăng ký'} busy={busy} onClose={() => setDialog(null)}>
      <form className="form-stack" onSubmit={e => { e.preventDefault(); void run(save) }}>
        {error && <p className="form-error" role="alert">{error}</p>}
        <label>Hộ gia đình <select required value={draft.householdId} onChange={e => setDraft({...draft,householdId:e.target.value})}><option value="">Chọn hộ</option>{homes.map(h => <option key={h.id} value={h.id}>{h.code}</option>)}</select></label>
        <label>Biển số <input required maxLength={20} value={draft.plate} onChange={e => setDraft({...draft,plate:e.target.value})}/></label>
        <label>Loại xe <select value={draft.type} onChange={e => setDraft({...draft,type:e.target.value})}><option value="MOTORBIKE">Xe máy</option><option value="CAR">Ô tô</option></select></label>
        <label>Ngày bắt đầu <input type="date" required value={draft.startsOn} onChange={e => setDraft({...draft,startsOn:e.target.value})}/></label>
        <label>Ngày cuối hiệu lực (để trống nếu đang đăng ký) <input type="date" min={draft.startsOn} value={draft.endsOn} onChange={e => setDraft({...draft,endsOn:e.target.value})}/></label>
        <button className="primary-button" disabled={busy}>Lưu phương tiện</button>
      </form>
    </WorkspaceDialog>}
  </section>
}
