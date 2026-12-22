import { useCallback, useEffect, useState } from 'react'
import { request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'
import '../components/service-workspace.css'

type RegistrationRequest = { id: number; household_code: string; apartment_number: string | null; requester_name: string; plate: string; vehicle_type: string; start_month: string; status: string; reason: string | null }
export default function ParkingRequestsPage({ embedded = false }: { embedded?: boolean }) {
  const [rows, setRows] = useState<RegistrationRequest[]>([])
  const [filter, setFilter] = useState('PENDING')
  const [selected, setSelected] = useState<RegistrationRequest | null>(null)
  const [approve, setApprove] = useState(true)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const load = useCallback(async () => { setRows(await request<RegistrationRequest[]>('/api/parking/requests')) }, [])
  useEffect(() => { void load().catch(e => setError(e.message)) }, [load])
  return <section className="service-workspace">{!embedded && <header className="page-heading"><div><p className="eyebrow">QUẢN LÝ NHÀ XE</p><h1>Duyệt đăng ký xe</h1><p>Xét duyệt phương tiện theo hộ và tháng bắt đầu.</p></div></header>}
    {error && !selected && <p role="alert" className="form-error">{error}</p>}{notice && <p role="status" className="form-notice">{notice}</p>}
    <section className="form-card service-panel"><div className="service-panel-head"><label className="field">Trạng thái<select value={filter} onChange={e => setFilter(e.target.value)}><option value="PENDING">Chờ xét duyệt</option><option value="APPROVED">Đăng ký thành công</option><option value="REJECTED">Đã từ chối</option><option value="">Tất cả</option></select></label></div>
      <div className="table-wrap"><table><thead><tr><th>Hộ · Căn hộ</th><th>Người gửi</th><th>Biển số</th><th>Loại xe</th><th>Từ tháng</th><th>Trạng thái</th><th>Thao tác</th></tr></thead><tbody>{rows.filter(r => !filter || r.status === filter).map(r => <tr key={r.id}><td>{r.household_code} · {r.apartment_number ?? '—'}</td><td>{r.requester_name}</td><td>{r.plate}</td><td>{r.vehicle_type === 'CAR' ? 'Ô tô' : 'Xe máy'}</td><td>{r.start_month.split('-').reverse().join('/')}</td><td>{r.status === 'PENDING' ? 'Chờ xét duyệt' : r.status === 'APPROVED' ? 'Đăng ký thành công' : 'Đã từ chối'}{r.reason && <small> · {r.reason}</small>}</td><td>{r.status === 'PENDING' && <button className="secondary-button" onClick={() => { setSelected(r); setApprove(true); setReason(''); setError('') }}>Xét duyệt</button>}</td></tr>)}</tbody></table>{!rows.some(r => !filter || r.status === filter) && <p className="empty-state">Không có yêu cầu phù hợp.</p>}</div>
    </section>
    {selected && <WorkspaceDialog title="Xét duyệt đăng ký xe" busy={busy} onClose={() => setSelected(null)}><dl className="parking-review-summary"><div><dt>Hộ gia đình</dt><dd>{selected.household_code} · Căn {selected.apartment_number ?? '—'}</dd></div><div><dt>Phương tiện</dt><dd>{selected.plate} · {selected.vehicle_type === 'CAR' ? 'Ô tô' : 'Xe máy'}</dd></div><div><dt>Tháng bắt đầu</dt><dd>{selected.start_month.split('-').reverse().join('/')}</dd></div></dl><form className="form-stack parking-review-form" onSubmit={async e => { e.preventDefault(); if (busy) return; setBusy(true); setError(''); try { await request(`/api/parking/requests/${selected.id}/decision`, 'POST', { approve, reason }); setSelected(null); setNotice(approve ? 'Đã duyệt đăng ký xe.' : 'Đã từ chối yêu cầu.'); await load() } catch (cause) { setError(cause instanceof Error ? cause.message : 'Không xử lý được yêu cầu.') } finally { setBusy(false) } }}><div className="field"><label htmlFor="parking-review-result">Kết quả</label><select id="parking-review-result" disabled={busy} value={approve ? 'yes' : 'no'} onChange={e => setApprove(e.target.value === 'yes')}><option value="yes">Duyệt đăng ký</option><option value="no">Từ chối</option></select></div><div className="field"><label htmlFor="parking-review-reason">{approve ? 'Mô tả phản hồi (không bắt buộc)' : 'Lý do từ chối (bắt buộc)'}</label><textarea id="parking-review-reason" rows={4} disabled={busy} required={!approve} maxLength={500} value={reason} onChange={e => setReason(e.target.value)} /></div>{error && <p className="form-error" role="alert">{error}</p>}<div className="parking-review-actions"><button type="button" className="secondary-button" disabled={busy} onClick={() => setSelected(null)}>Hủy</button><button className="primary-button" disabled={busy}>{busy ? 'Đang lưu…' : approve ? 'Duyệt đăng ký' : 'Từ chối yêu cầu'}</button></div></form></WorkspaceDialog>}
  </section>
}
