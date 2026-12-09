import { useEffect, useState, type FormEvent } from 'react'
import RegistrationForm from './RegistrationForm'
import { api, type Account } from './accountApi'
import './App.css'
import ApartmentPage from './apartments/ApartmentPage'
import HouseholdPage from './households/HouseholdPage'
import ResidencePage from './residence/ResidencePage'
import ChangesPage from './changes/ChangesPage'

function App() {
  const [account, setAccount] = useState<Account | null>(null)
  const [loading, setLoading] = useState(true)
  const [page, setPage] = useState<'login' | 'register' | 'profile' | 'users' | 'apartments' | 'households' | 'residence' | 'changes'>('login')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [users, setUsers] = useState<Account[]>([])
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [fullName, setFullName] = useState('')
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const canManageResidents = account?.roles.some(role => role === 'ADMIN' || role === 'MANAGER') ?? false

  useEffect(() => {
    const expired = () => { if (!account) return; setAccount(null); setPage('login'); setError('Phiên đăng nhập đã hết. Vui lòng đăng nhập lại.') }
    window.addEventListener('bluemoon:unauthenticated', expired)
    return () => window.removeEventListener('bluemoon:unauthenticated', expired)
  }, [account])

  useEffect(() => { api<Account>('/api/account/me').then(a => { setAccount(a); setFullName(a.full_name); setPage('profile') }).catch(() => {}).finally(() => setLoading(false)) }, [])
  async function run(action: () => Promise<void>) { if (busy) return; setBusy(true); setError(''); setNotice(''); try { await action() } catch (e) { setError(e instanceof Error ? e.message : 'Không thể kết nối máy chủ.') } finally { setBusy(false) } }
  async function login(e: FormEvent) { e.preventDefault(); await run(async () => { const a = await api<Account>('/api/auth/login', 'POST', { username, password }); setAccount(a); setFullName(a.full_name); setPassword(''); setPage('profile') }) }
  async function logout() { await run(async () => { await api('/api/auth/logout', 'POST'); setAccount(null); setPage('login') }) }
  async function openUsers() { await run(async () => { setUsers(await api<Account[]>('/api/admin/users')); setPage('users') }) }
  async function updateUser(user: Account) { await run(async () => { await api(`/api/admin/users/${user.id}`, 'PUT', { status: user.status, roles: user.roles }); setUsers(await api<Account[]>('/api/admin/users')); setNotice('Đã cập nhật tài khoản.') }) }

  if (loading) return <main className="page-inner">Đang tải…</main>
  return <main className="registration-page"><div className="page-inner">
    <div className="brand"><span className="brand-mark" aria-hidden="true">◒</span><span>BlueMoon<small>QUẢN LÝ CHUNG CƯ</small></span></div>
    <nav className="account-nav" aria-label="Điều hướng tài khoản">
      {!account ? <><button onClick={() => { setPage('login'); setError('') }}>Đăng nhập</button><button onClick={() => { setPage('register'); setError('') }}>Đăng ký</button></> : <><button onClick={() => setPage('profile')}>Hồ sơ</button>{account.roles.includes('ADMIN') && <button onClick={openUsers}>Quản lý tài khoản</button>}<button onClick={logout} disabled={busy}>Đăng xuất</button></>}
    </nav>
    {canManageResidents && <nav className="account-nav" aria-label="Điều hướng dân cư">
      <button onClick={() => { setPage('apartments'); setError(''); setNotice('') }}>Căn hộ</button>
      <button onClick={() => { setPage('households'); setError(''); setNotice('') }}>Hộ gia đình và nhân khẩu</button>
      <button onClick={() => { setPage('residence'); setError(''); setNotice('') }}>Tạm trú, tạm vắng</button>
      <button onClick={() => { setPage('changes'); setError(''); setNotice('') }}>Biến động nhân khẩu</button>
    </nav>}
    {error && <p className="form-error" role="alert">{error}</p>}{notice && <p role="status">{notice}</p>}
    {!account && page === 'register' && <div className="registration-layout"><section className="intro"><p className="eyebrow">KHÔNG GIAN BAN QUẢN TRỊ</p><h1>Cùng chăm chút<br /><span>mái nhà BlueMoon.</span></h1><p>Tài khoản cần được Admin kích hoạt và cấp quyền sau khi đăng ký.</p></section><RegistrationForm /></div>}
    {!account && page !== 'register' && <section className="form-card account-card"><p className="eyebrow">CHÀO MỪNG TRỞ LẠI</p><h2>Đăng nhập</h2><p className="form-description">Sử dụng tài khoản đã được kích hoạt.</p><form onSubmit={login}><label htmlFor="login-name">Tên đăng nhập</label><input id="login-name" autoComplete="username" required value={username} onChange={e => setUsername(e.target.value)} /><label htmlFor="login-password">Mật khẩu</label><input id="login-password" type="password" autoComplete="current-password" required value={password} onChange={e => setPassword(e.target.value)} /><button className="primary-button" disabled={busy}>Đăng nhập</button></form><p className="card-footnote">Chưa có tài khoản? <button className="text-button" onClick={() => setPage('register')}>Đăng ký</button></p></section>}
    {account && page === 'profile' && <div className="account-grid"><section className="form-card"><p className="eyebrow">TÀI KHOẢN CỦA BẠN</p><h2>Thông tin cá nhân</h2><p className="form-description">{account.username} · {account.roles.join(', ')}</p><form onSubmit={e => { e.preventDefault(); void run(async () => { const a = await api<Account>('/api/account/me', 'PUT', { fullName }); setAccount(a); setNotice('Đã cập nhật thông tin.') }) }}><label htmlFor="profile-name">Họ và tên</label><input id="profile-name" maxLength={100} required value={fullName} onChange={e => setFullName(e.target.value)} /><button className="primary-button" disabled={busy}>Lưu thông tin</button></form></section><section className="form-card"><h2>Đổi mật khẩu</h2><p className="form-description">Bạn sẽ cần đăng nhập lại sau khi đổi mật khẩu.</p><form onSubmit={e => { e.preventDefault(); void run(async () => { if (new TextEncoder().encode(newPassword).length > 72) throw new Error('Mật khẩu tối đa 72 byte UTF-8.'); await api('/api/account/password', 'POST', { currentPassword, newPassword }); setCurrentPassword(''); setNewPassword(''); setAccount(null); setPage('login'); setNotice('Đã đổi mật khẩu. Vui lòng đăng nhập lại.') }) }}><label htmlFor="current-password">Mật khẩu hiện tại</label><input id="current-password" type="password" autoComplete="current-password" required value={currentPassword} onChange={e => setCurrentPassword(e.target.value)} /><label htmlFor="new-password">Mật khẩu mới</label><input id="new-password" type="password" autoComplete="new-password" required minLength={8} value={newPassword} onChange={e => setNewPassword(e.target.value)} /><button className="primary-button" disabled={busy}>Đổi mật khẩu</button></form></section></div>}
    {account && page === 'users' && account.roles.includes('ADMIN') && <section className="form-card users-card"><h2>Quản lý tài khoản</h2><p className="form-description">Chọn trạng thái và vai trò, sau đó lưu từng tài khoản.</p>{users.map(user => <UserEditor key={`${user.id}-${user.status}-${user.roles.join(',')}`} user={user} self={user.id === account.id} busy={busy} save={updateUser} />)}</section>}
    {canManageResidents && page === 'apartments' && <ApartmentPage />}
    {canManageResidents && page === 'households' && <HouseholdPage />}
    {canManageResidents && page === 'residence' && <ResidencePage />}
    {canManageResidents && page === 'changes' && <ChangesPage />}
    <footer>BlueMoon <span>·</span> Hệ thống quản lý chung cư</footer>
  </div></main>
}

export function UserEditor({ user, self, busy, save }: { user: Account; self: boolean; busy: boolean; save: (u: Account) => Promise<void> }) {
  const [draft, setDraft] = useState(user)
  return <div className="user-row"><div><strong>{user.full_name}</strong><p>{user.username}{self ? ' (bạn)' : ''}</p></div><label>Trạng thái<select value={draft.status} disabled={self || busy} onChange={e => setDraft({ ...draft, status: e.target.value })}><option value="PENDING">Chờ duyệt</option><option value="ACTIVE">Hoạt động</option><option value="LOCKED">Đã khóa</option></select></label><fieldset disabled={self || busy}><legend>Vai trò</legend>{['ADMIN', 'ACCOUNTANT', 'MANAGER'].map(role => <label className="role-option" key={role}><input type="checkbox" checked={draft.roles.includes(role)} onChange={e => setDraft({ ...draft, roles: e.target.checked ? [...draft.roles, role] : draft.roles.filter(r => r !== role) })} />{role}</label>)}</fieldset><button className="secondary-button" disabled={self || busy} onClick={() => save(draft)}>Lưu</button></div>
}
export default App
