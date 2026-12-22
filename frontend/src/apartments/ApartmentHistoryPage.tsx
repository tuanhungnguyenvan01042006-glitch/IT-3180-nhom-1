import { useEffect, useState } from 'react'
import { householdApi } from '../households/householdApi'
import { apartmentApi, type Apartment } from './apartmentApi'
import './apartments.css'

export default function ApartmentHistoryPage({ embedded = false }: { embedded?: boolean }) {
  const [apartments, setApartments] = useState<Apartment[]>([])
  const [id, setId] = useState('')
  const [rows, setRows] = useState<Awaited<ReturnType<typeof apartmentApi.history>>>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  useEffect(() => { const controller = new AbortController(); householdApi.apartments(controller.signal).then(result => { setApartments(result.items); if (result.items.length) setId(result.items[0].id) }).catch(e => { if (!controller.signal.aborted) setError(e instanceof Error ? e.message : 'Không tải được danh sách căn hộ.') }); return () => controller.abort() }, [])
  useEffect(() => {
    if (!id) return
    let current = true
    async function loadHistory() {
      setLoading(true); setError('')
      try {
        const result = await apartmentApi.history(id)
        if (!Array.isArray(result)) throw new Error('Không tải được lịch sử căn hộ. Vui lòng thử lại.')
        if (current) setRows(result)
      } catch (cause) {
        if (current) setError(cause instanceof Error ? cause.message : 'Không tải được lịch sử căn hộ.')
      } finally { if (current) setLoading(false) }
    }
    void loadHistory()
    return () => { current = false }
  }, [id])
  const month = (value: string | null) => value ? `${value.slice(5, 7)}/${value.slice(0, 4)}` : 'Chưa xác định'
  return <section className={embedded ? 'apartment-subpage' : 'apartments'} aria-labelledby="history-title"><div className="apartment-heading"><div>{embedded ? <h2 id="history-title">Lịch sử căn hộ</h2> : <><p className="eyebrow">DÂN CƯ · CĂN HỘ</p><h1 id="history-title">Lịch sử căn hộ</h1></>}<p>Tra cứu các hộ từng sinh sống theo căn hộ.</p></div></div>
    <div className="apartment-card"><div className="field"><label htmlFor="history-apartment">Chọn căn hộ</label><select id="history-apartment" value={id} onChange={event => { setRows([]); setId(event.target.value) }}><option value="">Chọn căn hộ</option>{apartments.map(a => <option key={a.id} value={a.id}>{a.apartmentNumber ?? a.code}</option>)}</select></div>
      {error && <p role="alert" className="alert">{error}</p>}{loading ? <p role="status">Đang tải lịch sử…</p> : !id ? <p>Chọn căn hộ để xem lịch sử cư trú.</p> : !error && (rows.length ? <div className="table-scroll"><table><thead><tr><th>Mã hộ</th><th>Chủ hộ khi chuyển đến</th><th>Tháng chuyển đến</th><th>Tháng chuyển đi</th></tr></thead><tbody>{rows.map(row => <tr key={row.id}><td>{row.household_code}</td><td>{row.head_name ?? 'Chưa xác định'}</td><td>{month(row.start_month)}</td><td>{row.end_month ? month(row.end_month) : 'Chưa ghi nhận'}</td></tr>)}</tbody></table></div> : <p>Chưa có lịch sử cư trú cho căn hộ này.</p>)}
      <p>Tháng chuyển đến được tính là đang ở; tháng chuyển đi không được tính.</p>
    </div></section>
}
