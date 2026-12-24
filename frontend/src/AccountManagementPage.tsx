import { useState } from 'react'
import { api, type Account } from './accountApi'
import ActionDialog from './fees/FeeActionDialog'
import './fees/fees.css'

const roleNames: Record<string, string> = { ADMIN: 'Admin', MANAGER: 'Quản trị viên', PARKING_MANAGER: 'Quản lý nhà xe', RESIDENT: 'Cư dân' }
const statusNames: Record<string, string> = { ACTIVE: 'Hoạt động', PENDING: 'Chờ duyệt', LOCKED: 'Đã dừng hoạt động' }
export default function AccountManagementPage({ users, selfId, onUpdated }: { users: Account[]; selfId: number; onUpdated: () => Promise<void> }) {
  const [group, setGroup] = useState<'staff' | 'residents'>('staff')
  const [page, setPage] = useState(0)
  const [selected, setSelected] = useState<Account | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const filtered = users.filter(user => group === 'residents' ? user.roles.includes('RESIDENT') : !user.roles.includes('RESIDENT'))
  const size = 10
  const pages = Math.max(1, Math.ceil(filtered.length / size))
  const current = Math.min(page, pages - 1)
  async function deactivate() {
    if (!selected || busy) return
    setBusy(true); setError('')
    try { await api(`/api/admin/users/${selected.id}/deactivate`, 'POST'); await onUpdated(); setNotice(`Đã dừng tài khoản ${selected.username}.`); setSelected(null) }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'Không thể dừng tài khoản.') }
    finally { setBusy(false) }
  }
  return <section className="form-card users-card account-management">
    <nav className="payment-subpages account-list-tabs" aria-label="Nhóm tài khoản">{(['staff', 'residents'] as const).map(value => <button key={value} type="button" className={group === value ? 'primary-button' : 'secondary-button'} aria-current={group === value ? 'page' : undefined} onClick={() => { setGroup(value); setPage(0); setNotice('') }}>{value === 'staff' ? 'Admin & Quản lý' : 'Cư dân'} <span>({users.filter(user => value === 'residents' ? user.roles.includes('RESIDENT') : !user.roles.includes('RESIDENT')).length})</span></button>)}</nav>
    <div className="list-heading"><div><h2>{group === 'staff' ? 'Tài khoản Admin & Quản lý' : 'Tài khoản cư dân'}</h2><p>Tra cứu tài khoản và dừng quyền truy cập khi cần.</p></div><span className="count-badge">{filtered.length} tài khoản</span></div>
    {notice && <p className="form-notice" role="status">{notice}</p>}
    <div className="account-table-scroll"><table className="account-table"><thead><tr><th scope="col">STT</th><th scope="col">Họ và tên</th><th scope="col">Tên đăng nhập</th><th scope="col">{group === 'residents' ? 'Mã hộ gia đình' : 'Vai trò'}</th><th scope="col">Trạng thái</th><th scope="col">Thao tác</th></tr></thead><tbody>{filtered.slice(current * size, (current + 1) * size).map((user, index) => <tr key={user.id}><td>{current * size + index + 1}</td><th scope="row">{user.full_name}{user.id === selfId && <span className="self-tag">Bạn</span>}</th><td>{user.username}</td><td>{group === 'residents' ? user.householdCode ?? 'Chưa liên kết hộ' : user.roles.map(role => roleNames[role] ?? role).join(', ') || 'Chưa cấp vai trò'}</td><td><span className={`account-state account-state-${user.status.toLowerCase()}`}>{statusNames[user.status] ?? user.status}</span></td><td>{user.id === selfId ? <span className="account-self-note">Đang đăng nhập</span> : user.status === 'LOCKED' ? <span className="account-self-note">—</span> : <button type="button" className="secondary-button account-stop-button" disabled={busy} onClick={() => { setSelected(user); setError(''); setNotice('') }}>Dừng hoạt động</button>}</td></tr>)}</tbody></table></div>
    {!filtered.length && <p className="empty-state">Chưa có tài khoản.</p>}
    <nav className="account-pagination" aria-label="Phân trang tài khoản"><span>{filtered.length ? `${current * size + 1}–${Math.min((current + 1) * size, filtered.length)} / ${filtered.length} tài khoản` : '0 tài khoản'}</span><div><button className="secondary-button" disabled={current === 0} onClick={() => setPage(current - 1)}>Trước</button>{Array.from({ length: pages }, (_, i) => i).filter(i => i === 0 || i === pages - 1 || Math.abs(i - current) <= 1).map((i, index, shown) => <span key={i}>{index > 0 && i - shown[index - 1] > 1 && <span className="account-page-ellipsis">…</span>}<button className={i === current ? 'primary-button' : 'secondary-button'} aria-label={`Trang ${i + 1}`} aria-current={i === current ? 'page' : undefined} onClick={() => setPage(i)}>{i + 1}</button></span>)}<button className="secondary-button" disabled={current >= pages - 1} onClick={() => setPage(current + 1)}>Sau</button></div></nav>
    {selected && <ActionDialog title="Dừng hoạt động tài khoản?" busy={busy} onClose={() => setSelected(null)}><p>Tài khoản <strong>{selected.full_name} ({selected.username})</strong> sẽ không thể truy cập hệ thống. Phiên đăng nhập hiện tại của tài khoản cũng sẽ hết hiệu lực.</p>{error && <p role="alert" className="form-error">{error}</p>}<div className="fee-actions"><button type="button" className="secondary-button" data-cancel disabled={busy} onClick={() => setSelected(null)}>Hủy</button><button type="button" className="primary-button account-confirm-stop" disabled={busy} onClick={() => void deactivate()}>{busy ? 'Đang xử lý…' : 'Dừng hoạt động'}</button></div></ActionDialog>}
  </section>
}
