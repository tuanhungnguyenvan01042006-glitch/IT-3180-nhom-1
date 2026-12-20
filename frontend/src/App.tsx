import PaymentClaimsPage from './payments/PaymentClaimsPage'
import ResidentPortal from './resident-portal/ResidentPortal'
import ResidentParking from './resident-portal/ResidentParking'
import UtilityPage from './utility/UtilityPage'
import ParkingPage from './parking/ParkingPage'
import ParkingFeesPage from './parking/ParkingFeesPage'
import { useEffect, useState, type FormEvent, type ReactNode } from 'react'
import RegistrationForm from './RegistrationForm'
import { api, type Account } from './accountApi'
import './App.css'
import ApartmentPage from './apartments/ApartmentPage'
import HouseholdPage from './households/HouseholdPage'
import ResidencePage from './residence/ResidencePage'
import ChangesPage from './changes/ChangesPage'
import ContributionPage from './contributions/ContributionPage'
import PaymentPage from './payments/PaymentPage'
import UnifiedStatisticsPage from './statistics/MandatoryOverview'
import { ExistingStatisticsPage } from './statistics/UnifiedStatisticsPage'
import ResidentStatisticsPage from './statistics/ResidentStatisticsPage'
import DashboardPage from './statistics/DashboardPage'

const roleNames: Record<string, string> = { ADMIN: 'Admin', MANAGER: 'Quản trị viên', RESIDENT: 'Cư dân' }
const statusNames: Record<string, string> = { PENDING: 'Chờ duyệt', ACTIVE: 'Hoạt động', LOCKED: 'Đã khóa' }
function roleLabel(role: string) { return roleNames[role] ?? role }
function initials(name: string) { return name.trim().split(/\s+/).slice(-2).map(part => part[0]).join('').toUpperCase() || 'BM' }

function Icon({ name, size = 19 }: { name: 'profile' | 'users' | 'logout' | 'shield' | 'lock' | 'arrow' | 'check' | 'parking'; size?: number }) {
  const paths: Record<typeof name, ReactNode> = {
    profile: <><circle cx="12" cy="8" r="3.5"/><path d="M5 20a7 7 0 0 1 14 0"/></>,
    users: <><circle cx="9" cy="8" r="3"/><path d="M3 20a6 6 0 0 1 12 0M17 5a3 3 0 0 1 0 6M17 14a5 5 0 0 1 4 6"/></>,
    logout: <><path d="M10 4H5v16h5M14 8l4 4-4 4M8 12h10"/></>,
    shield: <><path d="M12 3 5 6v5c0 5 3 8 7 10 4-2 7-5 7-10V6l-7-3Z"/><path d="m9 12 2 2 4-4"/></>,
    lock: <><rect x="5" y="10" width="14" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3M12 14v3"/></>,
    arrow: <path d="M5 12h14m-5-5 5 5-5 5"/>,
    parking: <><path d="M3 17h18M5 17l1-7 3-4h6l3 4 1 7M6 11h12M7 17v3m10-3v3"/></>,
    check: <path d="m5 12 4 4L19 6"/>,
  }
  return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name]}</svg>
}

function Brand({ light = false }: { light?: boolean }) {
  return <div className={`brand ${light ? 'brand-light' : ''}`}><span className="brand-mark" aria-hidden="true"><span /></span><span className="brand-copy"><strong>BlueMoon</strong><small>QUẢN LÝ CHUNG CƯ</small></span></div>
}

function App() {
  const [account, setAccount] = useState<Account | null>(null)
  const [loading, setLoading] = useState(true)
  const [page, setPage] = useState<'payment-claims' | 'resident-portal' | 'resident-parking' | 'parking-fees' | 'utility' | 'parking' | 'login' | 'register' | 'profile' | 'users' | 'apartments' | 'households' | 'residence' | 'changes' | 'contributions' | 'payments' | 'statistics' | 'voluntary-statistics' | 'household-statistics' | 'time-statistics' | 'resident-statistics' | 'dashboard'>('login')
  const [collectionOpen, setCollectionOpen] = useState(false)
  const [statisticsOpen, setStatisticsOpen] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [users, setUsers] = useState<Account[]>([])
  const [residentHomes, setResidentHomes] = useState<{id: number; code: string}[]>([])
  const [phoneNumber, setPhoneNumber] = useState('')
  const [password, setPassword] = useState('')
  const [fullName, setFullName] = useState('')
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [residentMenuOpen, setResidentMenuOpen] = useState(false)
  const pageTitle: Record<typeof page, string> = { 'payment-claims': 'Xác nhận thanh toán', 'resident-portal': 'Khoản thu của hộ', 'resident-parking': 'Đăng ký phương tiện', 'parking-fees': 'Phí gửi xe', utility: 'Phí điện, nước và Internet', parking: 'Quản lý nhà xe', login: 'Đăng nhập', register: 'Đăng ký', profile: 'Hồ sơ cá nhân', users: 'Quản lý tài khoản', apartments: 'Căn hộ', households: 'Hộ gia đình và nhân khẩu', residence: 'Tạm trú, tạm vắng', changes: 'Biến động nhân khẩu', contributions: 'Đóng góp tự nguyện', payments: 'Phí bắt buộc', statistics: 'Thống kê thu phí bắt buộc', 'voluntary-statistics': 'Thống kê đóng góp tự nguyện', 'household-statistics': 'Thống kê theo hộ', 'time-statistics': 'Thống kê theo thời gian', 'resident-statistics': 'Thống kê dân cư', dashboard: 'Tổng quan' }
  const collectionActive = page === 'payments' || page === 'contributions' || page === 'payment-claims' || page === 'parking-fees'
  const collectionExpanded = collectionOpen || collectionActive
  const statisticsActive = page === 'statistics' || page === 'voluntary-statistics'
  const statisticsExpanded = statisticsOpen || statisticsActive
  const canManageResidents = account?.roles.some(role => role === 'ADMIN' || role === 'MANAGER') ?? false

  useEffect(() => {
    const expired = () => { if (!account) return; setAccount(null); setPage('login'); setError('Phiên đăng nhập đã hết. Vui lòng đăng nhập lại.') }
    window.addEventListener('bluemoon:unauthenticated', expired)
    return () => window.removeEventListener('bluemoon:unauthenticated', expired)
  }, [account])

  useEffect(() => { api<Account>('/api/account/me').then(a => { setAccount(a); setFullName(a.full_name); setPage(a.roles.includes('RESIDENT') ? 'resident-portal' : 'dashboard') }).catch(() => {}).finally(() => setLoading(false)) }, [])
  async function run(action: () => Promise<void>) { if (busy) return; setBusy(true); setError(''); setNotice(''); try { await action() } catch (e) { setError(e instanceof Error ? e.message : 'Không thể kết nối máy chủ.') } finally { setBusy(false) } }
  async function login(e: FormEvent) { e.preventDefault(); await run(async () => { if (!/^[0-9]{10,15}$/.test(phoneNumber)) throw new Error('Số điện thoại cần gồm 10–15 chữ số.'); const a = await api<Account>('/api/auth/login', 'POST', { phoneNumber, password }); setAccount(a); setFullName(a.full_name); setPassword(''); setPage(a.roles.includes('RESIDENT') ? 'resident-portal' : 'dashboard') }) }
  async function logout() { await run(async () => { await api('/api/auth/logout', 'POST'); setAccount(null); setPage('login') }) }
  async function openUsers() { await run(async () => { setUsers(await api<Account[]>('/api/admin/users')); setResidentHomes(await api<{id: number; code: string}[]>('/api/admin/resident-households')); setPage('users') }) }
  async function updateUser(user: Account) { await run(async () => { await api(`/api/admin/users/${user.id}`, 'PUT', { status: user.status, roles: user.roles, householdId: user.roles.includes('RESIDENT') ? user.householdId : null }); setUsers(await api<Account[]>('/api/admin/users')); setNotice('Đã cập nhật tài khoản.') }) }
  function go(next: 'login' | 'register' | 'profile') { setError(''); setNotice(''); setPage(next) }

  if (loading) return <main className="loading-screen" role="status"><span className="spinner" /> Đang tải thông tin tài khoản...</main>

  if (!account) return <main className="auth-page">
    <div className="auth-top"><Brand /><span className="auth-top-label">Cổng quản lý chung cư</span></div>
    <div className="auth-layout">
      <section className="auth-intro"><p className="eyebrow">HỆ THỐNG QUẢN LÝ BLUEMOON</p><h1>Quản lý chung cư<br/><span>đơn giản hơn.</span></h1><p>Không gian làm việc dành cho Ban quản trị và các thành viên được cấp quyền.</p></section>
      <div className="auth-content">
        {page === 'register' ? <><RegistrationForm /><p className="auth-switch">Đã có tài khoản? <button className="text-button" onClick={() => go('login')}>Đăng nhập</button></p></> : <><section className="form-card auth-card"><div className="card-kicker">CHÀO MỪNG TRỞ LẠI</div><h2>Đăng nhập</h2><p className="form-description">Nhập thông tin tài khoản để tiếp tục.</p>{error && <p className="form-error" role="alert">{error}</p>}{notice && <p className="form-notice" role="status">{notice}</p>}<form onSubmit={login} className="form-stack"><div className="field"><label htmlFor="login-phone">Số điện thoại</label><input id="login-phone" type="tel" inputMode="numeric" autoComplete="username" maxLength={15} placeholder="Nhập số điện thoại" required value={phoneNumber} onChange={e => setPhoneNumber(e.target.value)} /></div><div className="field"><label htmlFor="login-password">Mật khẩu</label><input id="login-password" type="password" autoComplete="current-password" placeholder="Nhập mật khẩu" required value={password} onChange={e => setPassword(e.target.value)} /></div><button className="primary-button full-width" disabled={busy}>{busy ? 'Đang đăng nhập...' : 'Đăng nhập'} <Icon name="arrow" size={17}/></button></form></section><p className="auth-switch">Chưa có tài khoản? <button className="text-button" onClick={() => go('register')}>Đăng ký tài khoản</button></p></>}
      </div>
    </div><footer className="auth-footer"><span>© BlueMoon · Hệ thống quản lý chung cư</span><span>Dành cho thành viên được cấp quyền</span></footer>
  </main>

  return <div className="app-shell">
    <aside className="sidebar"><Brand light/><div className="sidebar-section">KHÔNG GIAN LÀM VIỆC</div><nav aria-label="Điều hướng chính" className="sidebar-nav">{account.roles.includes('RESIDENT') && <button className={page === 'resident-portal' ? 'nav-item active' : 'nav-item'} onClick={() => setPage('resident-portal')}><Icon name="users"/> Khoản thu của hộ</button>}{account.roles.includes('RESIDENT') && <button className={page === 'resident-parking' ? 'nav-item active' : 'nav-item'} aria-current={page === 'resident-parking' ? 'page' : undefined} onClick={() => { setPage('resident-parking'); setError(''); setNotice('') }}><Icon name="parking"/> Đăng ký phương tiện</button>}{canManageResidents && <button className={page === 'dashboard' ? 'nav-item active' : 'nav-item'} aria-current={page === 'dashboard' ? 'page' : undefined} onClick={() => { setPage('dashboard'); setError(''); setNotice('') }}><Icon name="users"/> Tổng quan</button>}<button className={page === 'profile' ? 'nav-item active' : 'nav-item'} aria-current={page === 'profile' ? 'page' : undefined} onClick={() => go('profile')}><Icon name="profile"/> Hồ sơ cá nhân</button>{account.roles.includes('ADMIN') && <button className={page === 'users' ? 'nav-item active' : 'nav-item'} aria-current={page === 'users' ? 'page' : undefined} onClick={openUsers} disabled={busy}><Icon name="users"/> Quản lý tài khoản</button>}{canManageResidents && <>
      <button className={page === 'apartments' ? 'nav-item active' : 'nav-item'} aria-current={page === 'apartments' ? 'page' : undefined} onClick={() => { setPage('apartments'); setError(''); setNotice('') }}><Icon name="users"/> Căn hộ</button>
      <div className="nav-group"><button type="button" className={`nav-item nav-group-toggle${['households', 'residence', 'changes', 'resident-statistics'].includes(page) ? ' nav-group-current' : ''}`} aria-expanded={residentMenuOpen} aria-controls="resident-navigation" onClick={() => setResidentMenuOpen(open => !open)}><Icon name="users"/><span>Quản lý dân cư</span><span className="nav-group-arrow" aria-hidden="true">{residentMenuOpen ? '⌃' : '⌄'}</span></button>
        <div id="resident-navigation" className="nav-submenu" hidden={!residentMenuOpen}>
          <button className={page === 'households' ? 'nav-item active' : 'nav-item'} aria-current={page === 'households' ? 'page' : undefined} onClick={() => { setPage('households'); setError(''); setNotice('') }}>Hộ gia đình và nhân khẩu</button>
          <button className={page === 'residence' ? 'nav-item active' : 'nav-item'} aria-current={page === 'residence' ? 'page' : undefined} onClick={() => { setPage('residence'); setError(''); setNotice('') }}>Tạm trú, tạm vắng</button>
          <button className={page === 'changes' ? 'nav-item active' : 'nav-item'} aria-current={page === 'changes' ? 'page' : undefined} onClick={() => { setPage('changes'); setError(''); setNotice('') }}>Biến động nhân khẩu</button>
          <button className={page === 'resident-statistics' ? 'nav-item active' : 'nav-item'} aria-current={page === 'resident-statistics' ? 'page' : undefined} onClick={() => { setPage('resident-statistics'); setError(''); setNotice('') }}>Thống kê dân cư</button>
        </div>
      </div>
      <button className={page === 'utility' ? 'nav-item active' : 'nav-item'} onClick={() => { setPage('utility'); setError(''); setNotice('') }}><Icon name="users"/> Phí điện, nước, Internet</button>
      <button className={page === 'parking' ? 'nav-item active' : 'nav-item'} onClick={() => { setPage('parking'); setError(''); setNotice('') }}><Icon name="parking"/> Quản lý nhà xe</button>
      <div className="collection-nav-group" onMouseEnter={() => setCollectionOpen(true)} onMouseLeave={() => { if (!collectionActive) setCollectionOpen(false) }} onFocus={() => setCollectionOpen(true)} onBlur={event => { if (!event.currentTarget.contains(event.relatedTarget as Node | null) && !collectionActive) setCollectionOpen(false) }}>
        <button type="button" className={collectionActive ? 'nav-item collection-parent active' : 'nav-item collection-parent'} aria-expanded={collectionExpanded} aria-controls="collection-subnav" onClick={() => setCollectionOpen(true)}><Icon name="users"/><span>Quản lý khoản thu</span><span aria-hidden="true">{collectionExpanded ? '⌃' : '⌄'}</span></button>
        <div id="collection-subnav" className="collection-subnav" hidden={!collectionExpanded}>
          <button type="button" className={page === 'payment-claims' ? 'nav-item active' : 'nav-item'} aria-current={page === 'payment-claims' ? 'page' : undefined} onClick={() => { setPage('payment-claims'); setError(''); setNotice('') }}>Xác nhận thanh toán</button>
          <button type="button" className={page === 'payments' ? 'nav-item active' : 'nav-item'} aria-current={page === 'payments' ? 'page' : undefined} onClick={() => { setPage('payments'); setError(''); setNotice('') }}>Phí bắt buộc</button>
          <button type="button" className={page === 'parking-fees' ? 'nav-item active' : 'nav-item'} aria-current={page === 'parking-fees' ? 'page' : undefined} onClick={() => { setPage('parking-fees'); setError(''); setNotice('') }}>Phí gửi xe</button>
          <button type="button" className={page === 'contributions' ? 'nav-item active' : 'nav-item'} aria-current={page === 'contributions' ? 'page' : undefined} onClick={() => { setPage('contributions'); setError(''); setNotice('') }}>Đóng góp tự nguyện</button>
        </div>
      </div>
      <div className="collection-nav-group" onMouseEnter={() => setStatisticsOpen(true)} onMouseLeave={() => { if (!statisticsActive) setStatisticsOpen(false) }} onFocus={() => setStatisticsOpen(true)} onBlur={event => { if (!event.currentTarget.contains(event.relatedTarget as Node | null) && !statisticsActive) setStatisticsOpen(false) }}>
        <button type="button" className={statisticsActive ? 'nav-item collection-parent active' : 'nav-item collection-parent'} aria-expanded={statisticsExpanded} aria-controls="statistics-subnav" onClick={() => setStatisticsOpen(!statisticsExpanded)}><Icon name="users"/><span>Thống kê khoản thu</span><span aria-hidden="true">{statisticsExpanded ? '⌃' : '⌄'}</span></button>
        <div id="statistics-subnav" className="collection-subnav" hidden={!statisticsExpanded}>
          <button type="button" className={page === 'statistics' ? 'nav-item active' : 'nav-item'} aria-current={page === 'statistics' ? 'page' : undefined} onClick={() => { setPage('statistics'); setError(''); setNotice('') }}>Thu phí bắt buộc</button>
          <button type="button" className={page === 'voluntary-statistics' ? 'nav-item active' : 'nav-item'} aria-current={page === 'voluntary-statistics' ? 'page' : undefined} onClick={() => { setPage('voluntary-statistics'); setError(''); setNotice('') }}>Đóng góp tự nguyện</button>
        </div>
      </div>
    </>}</nav><div className="sidebar-bottom"><span className="sidebar-badge"><Icon name="shield" size={16}/></span><div><strong>BlueMoon v1.0</strong><small>Cổng thông tin quản trị</small></div></div></aside>
    <div className="workspace"><header className="topbar"><div className="breadcrumb"><span>BlueMoon</span><span className="breadcrumb-slash">/</span><>{collectionActive && <><span>Quản lý khoản thu</span><span className="breadcrumb-slash">/</span></>}{statisticsActive && <><span>Thống kê khoản thu</span><span className="breadcrumb-slash">/</span></>}<strong>{pageTitle[page]}</strong></></div><div className="topbar-actions"><div className="topbar-user"><span className="avatar">{initials(account.full_name)}</span><span className="user-meta"><strong>{account.full_name}</strong><small>{account.roles.map(roleLabel).join(', ')}</small></span></div><button className="logout-button" onClick={logout} disabled={busy} aria-label="Đăng xuất"><Icon name="logout"/><span>Đăng xuất</span></button></div></header>
      <main className="main-content">{(page === 'users' || page === 'profile') && <div className="page-heading"><div><p className="eyebrow">QUẢN LÝ TÀI KHOẢN</p><h1>{pageTitle[page]}</h1><p>{page === 'users' ? 'Xem và quản lý quyền truy cập của các thành viên.' : page === 'profile' ? 'Quản lý thông tin cá nhân và bảo mật tài khoản của bạn.' : ''}</p></div><div className="page-heading-icon"><Icon name={page === 'users' ? 'users' : 'profile'} size={23}/></div></div>}
        {error && <p className="form-error page-message" role="alert">{error}</p>}{notice && <p className="form-notice page-message" role="status"><Icon name="check" size={17}/> {notice}</p>}
        {page === 'profile' && <><div className="identity-card"><span className="identity-avatar">{initials(account.full_name)}</span><div className="identity-text"><h2>{account.full_name}</h2><p>{account.phone_number || "Chưa cập nhật số điện thoại"}</p></div><span className="status-badge status-active"><span/>Đang hoạt động</span></div><div className="account-grid"><section className="form-card"><div className="card-heading"><span className="card-icon"><Icon name="profile"/></span><div><h2>Thông tin cá nhân</h2><p>Cập nhật thông tin hiển thị của bạn.</p></div></div><form className="form-stack" onSubmit={e => { e.preventDefault(); void run(async () => { const a = await api<Account>('/api/account/me', 'PUT', { fullName }); setAccount(a); setNotice('Đã cập nhật thông tin.') }) }}><div className="field"><label htmlFor="profile-name">Họ và tên</label><input id="profile-name" maxLength={100} required value={fullName} onChange={e => setFullName(e.target.value)} /></div><div className="field"><label htmlFor="profile-phone">Số điện thoại</label><input id="profile-phone" type="tel" value={account.phone_number ?? ""} placeholder="Chưa cập nhật" readOnly /><p className="field-hint">Số điện thoại không thể thay đổi tại đây.</p></div><div className="field"><span className="field-label">Vai trò</span><div className="role-tags">{account.roles.map(role => <span className="role-tag" key={role}>{roleLabel(role)}</span>)}</div></div><div className="card-actions"><button className="primary-button" disabled={busy}>Lưu thông tin</button></div></form></section><section className="form-card"><div className="card-heading"><span className="card-icon"><Icon name="lock"/></span><div><h2>Đổi mật khẩu</h2><p>Giữ tài khoản của bạn an toàn.</p></div></div><form className="form-stack" onSubmit={e => { e.preventDefault(); void run(async () => { if (new TextEncoder().encode(newPassword).length > 72) throw new Error('Mật khẩu tối đa 72 byte UTF-8.'); await api('/api/account/password', 'POST', { currentPassword, newPassword }); setCurrentPassword(''); setNewPassword(''); setAccount(null); setPage('login'); setNotice('Đã đổi mật khẩu. Vui lòng đăng nhập lại.') }) }}><div className="field"><label htmlFor="current-password">Mật khẩu hiện tại</label><input id="current-password" type="password" autoComplete="current-password" placeholder="Nhập mật khẩu hiện tại" required value={currentPassword} onChange={e => setCurrentPassword(e.target.value)} /></div><div className="field"><label htmlFor="new-password">Mật khẩu mới</label><input id="new-password" type="password" autoComplete="new-password" placeholder="Nhập mật khẩu mới" required minLength={8} value={newPassword} onChange={e => setNewPassword(e.target.value)} /><p className="field-hint">Ít nhất 8 ký tự và tối đa 72 byte UTF-8.</p></div><div className="info-box"><Icon name="shield" size={18}/><span>Bạn sẽ đăng nhập lại sau khi đổi mật khẩu.</span></div><div className="card-actions"><button className="secondary-button" disabled={busy}>Đổi mật khẩu</button></div></form></section></div></>}
        {page === 'users' && account.roles.includes('ADMIN') && <section className="form-card users-card"><div className="list-heading"><div><h2>Danh sách tài khoản</h2><p>Quản lý trạng thái và vai trò của từng thành viên.</p></div><span className="count-badge">{users.length} tài khoản</span></div>{users.length === 0 ? <div className="empty-state">Chưa có tài khoản nào để hiển thị.</div> : <div className="users-list">{users.map(user => <UserEditor key={`${user.id}-${user.status}-${user.roles.join(',')}`} user={user} self={user.id === account.id} busy={busy} homes={residentHomes} save={updateUser} />)}</div>}</section>}
        {account.roles.includes('RESIDENT') && page === 'resident-portal' && <ResidentPortal />}
        {account.roles.includes('RESIDENT') && page === 'resident-parking' && <ResidentParking />}
        {canManageResidents && page === 'payment-claims' && <PaymentClaimsPage />}
        {canManageResidents && page === 'utility' && <UtilityPage />}
        {canManageResidents && page === 'parking' && <ParkingPage />}
        {canManageResidents && page === 'parking-fees' && <ParkingFeesPage />}
        {canManageResidents && page === 'apartments' && <ApartmentPage />}
        {canManageResidents && page === 'households' && <HouseholdPage />}
        {canManageResidents && page === 'residence' && <ResidencePage />}
        {canManageResidents && page === 'changes' && <ChangesPage />}
        {canManageResidents && page === 'contributions' && <ContributionPage />}
        {canManageResidents && page === 'payments' && <PaymentPage />}
        {canManageResidents && page === 'statistics' && <UnifiedStatisticsPage />}
        {canManageResidents && page === 'voluntary-statistics' && <ExistingStatisticsPage />}
        {canManageResidents && page === 'resident-statistics' && <ResidentStatisticsPage />}
        {canManageResidents && page === 'dashboard' && <DashboardPage onNavigate={destination => { setPage(destination === 'time-statistics' ? 'statistics' : destination); if (['households', 'residence', 'changes', 'resident-statistics'].includes(destination)) setResidentMenuOpen(true) }} />}
      </main><footer className="workspace-footer"><span>BlueMoon · Hệ thống quản lý chung cư</span><span>Không gian quản trị</span></footer></div>
  </div>
}

export function UserEditor({ user, self, busy, homes = [], save }: { user: Account; self: boolean; busy: boolean; homes?: {id: number; code: string}[]; save: (u: Account) => Promise<void> }) {
  const [draft, setDraft] = useState(user)
  const changed = draft.status !== user.status || draft.householdId !== user.householdId || [...draft.roles].sort().join(',') !== [...user.roles].sort().join(',')
  return <article className="user-row"><div className="user-row-person"><span className="user-avatar">{initials(user.full_name)}</span><div><strong>{user.full_name}</strong><p>@{user.username} {self && <span className="self-tag">Bạn</span>}</p></div><span className={`status-badge status-${user.status.toLowerCase()}`}><span/>{statusNames[user.status] ?? user.status}</span></div><div className="user-row-controls"><div className="field user-status"><label htmlFor={`status-${user.id}`}>Trạng thái</label><select id={`status-${user.id}`} value={draft.status} disabled={self || busy} onChange={e => setDraft({ ...draft, status: e.target.value })}><option value="PENDING">Chờ duyệt</option><option value="ACTIVE">Hoạt động</option><option value="LOCKED">Đã khóa</option></select></div><fieldset disabled={self || busy} className="role-fieldset"><legend>Vai trò</legend><div className="role-options">{['ADMIN', 'MANAGER', 'RESIDENT'].map(role => <label className="role-option" key={role}><input type="checkbox" checked={draft.roles.includes(role)} onChange={e => setDraft({ ...draft, householdId: null, roles: role === 'RESIDENT' ? (e.target.checked ? ['RESIDENT'] : []) : e.target.checked ? [...draft.roles.filter(r => r !== 'RESIDENT'), role] : draft.roles.filter(r => r !== role) })} />{roleLabel(role)}</label>)}</div></fieldset>{draft.roles.includes('RESIDENT') && <label className="field">Hộ đại diện<select disabled={self || busy} value={draft.householdId ?? ''} onChange={e => setDraft({ ...draft, householdId: e.target.value ? Number(e.target.value) : null })}><option value="">Chọn hộ</option>{homes.map(h => <option key={h.id} value={h.id}>{h.code}</option>)}</select></label>}<button className="secondary-button save-user" disabled={self || busy || !changed || (draft.roles.includes('RESIDENT') && !draft.householdId)} onClick={() => { if (window.confirm(`Xác nhận thay đổi trạng thái hoặc quyền của tài khoản ${user.username}?`)) void save(draft) }}>Lưu thay đổi</button></div>{self && <p className="self-hint">Bạn không thể thay đổi quyền của chính mình.</p>}</article>
}
export default App
