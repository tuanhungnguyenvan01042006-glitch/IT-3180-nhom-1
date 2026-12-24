import PaymentClaimsPage from './payments/PaymentClaimsPage'
import ResidentPortal from './resident-portal/ResidentPortal'
import ResidentParking from './resident-portal/ResidentParking'
import ParkingWorkspace from './parking/ParkingWorkspace'
import { useEffect, useState, type FormEvent, type ReactNode } from 'react'
import CreateAccountPage from './CreateAccountPage'
import AccountManagementPage from './AccountManagementPage'
import { api, type Account } from './accountApi'
import './App.css'
import ApartmentWorkspace from './apartments/ApartmentWorkspace'
import HouseholdPage from './households/HouseholdPage'
import ResidencePage from './residence/ResidencePage'
import ResidentWorkspace from './changes/ResidentWorkspace'
import ContributionPage from './contributions/ContributionPage'
import PaymentPage from './payments/PaymentPage'
import DashboardPage from './statistics/DashboardPage'

const roleNames: Record<string, string> = { ADMIN: 'Admin', MANAGER: 'Quản trị viên', PARKING_MANAGER: 'Quản lý nhà xe', RESIDENT: 'Cư dân' }
function roleLabel(role: string) { return roleNames[role] ?? role }
function initials(name: string) { return name.trim().split(/\s+/).slice(-2).map(part => part[0]).join('').toUpperCase() || 'BM' }

function Icon({ name, size = 19 }: { name: 'profile' | 'users' | 'logout' | 'shield' | 'lock' | 'arrow' | 'check' | 'parking' | 'home' | 'building' | 'calendar' | 'movement' | 'chart' | 'receipt' | 'wallet' | 'gift' | 'bolt'; size?: number }) {
  const paths: Record<typeof name, ReactNode> = {
    profile: <><circle cx="12" cy="8" r="3.5"/><path d="M5 20a7 7 0 0 1 14 0"/></>,
    users: <><circle cx="9" cy="8" r="3"/><path d="M3 20a6 6 0 0 1 12 0M17 5a3 3 0 0 1 0 6M17 14a5 5 0 0 1 4 6"/></>,
    logout: <><path d="M10 4H5v16h5M14 8l4 4-4 4M8 12h10"/></>,
    shield: <><path d="M12 3 5 6v5c0 5 3 8 7 10 4-2 7-5 7-10V6l-7-3Z"/><path d="m9 12 2 2 4-4"/></>,
    lock: <><rect x="5" y="10" width="14" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3M12 14v3"/></>,
    arrow: <path d="M5 12h14m-5-5 5 5-5 5"/>,
    parking: <><path d="M3 17h18M5 17l1-7 3-4h6l3 4 1 7M6 11h12M7 17v3m10-3v3"/></>,
    check: <path d="m5 12 4 4L19 6"/>,
    home: <><path d="m3 10 9-7 9 7M5 9v12h14V9"/><path d="M9 21v-8h6v8"/></>,
    building: <><rect x="5" y="3" width="14" height="18" rx="2"/><path d="M9 7h1m4 0h1M9 11h1m4 0h1M9 15h1m4 0h1M10 21v-3h4v3"/></>,
    calendar: <><rect x="3" y="5" width="18" height="16" rx="2"/><path d="M7 3v4m10-4v4M3 11h18"/></>,
    movement: <><path d="M4 7h15m-4-4 4 4-4 4M20 17H5m4-4-4 4 4 4"/></>,
    chart: <><path d="M4 3v17h17M8 16v-5m5 5V6m5 10V9"/></>,
    receipt: <><path d="M6 3h12v18l-3-2-3 2-3-2-3 2V3Z"/><path d="M9 7h6m-6 4h6m-6 4h3"/></>,
    wallet: <><path d="M20 7V4H6a3 3 0 0 0 0 6h14v10H6a3 3 0 0 1-3-3V7"/><path d="M20 10h-5v6h5m-3-3h.01"/></>,
    gift: <><path d="M4 10h16v11H4zM3 6h18v4H3zM12 6v15"/><path d="M12 6H8a2 2 0 1 1 2-2l2 2Zm0 0h4a2 2 0 1 0-2-2l-2 2Z"/></>,
    bolt: <path d="m13 2-9 12h7l-1 8 10-13h-7l0-7Z"/>,
  }
  return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name]}</svg>
}

function Brand({ light = false }: { light?: boolean }) {
  return <div className={`brand ${light ? 'brand-light' : ''}`}><span className="brand-mark" aria-hidden="true"><span /></span><span className="brand-copy"><strong>BlueMoon</strong><small>QUẢN LÝ CHUNG CƯ</small></span></div>
}

function App() {
  const [account, setAccount] = useState<Account | null>(null)
  const [loading, setLoading] = useState(true)
  const [page, setPage] = useState<'payment-claims' | 'resident-portal' | 'resident-parking' | 'parking-fees' | 'parking-statistics' | 'utility' | 'utility-statistics' | 'parking' | 'parking-requests' | 'login' | 'create-account' | 'profile' | 'users' | 'apartments' | 'households' | 'residence' | 'changes' | 'contributions' | 'payments' | 'statistics' | 'voluntary-statistics' | 'household-statistics' | 'time-statistics' | 'resident-statistics' | 'dashboard'>('login')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [users, setUsers] = useState<Account[]>([])
  const [phoneNumber, setPhoneNumber] = useState('')
  const [password, setPassword] = useState('')
  const [fullName, setFullName] = useState('')
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const pageTitle: Record<typeof page, string> = { 'payment-claims': 'Xác nhận thanh toán', 'resident-portal': 'Khoản thu của hộ', 'resident-parking': 'Đăng ký phương tiện', 'parking-fees': 'Quản lý nhà xe', 'parking-statistics': 'Quản lý nhà xe', utility: 'Phí tiện ích', 'utility-statistics': 'Phí tiện ích', parking: 'Quản lý nhà xe', 'parking-requests': 'Duyệt yêu cầu xe', login: 'Đăng nhập', 'create-account': 'Tạo tài khoản', profile: 'Hồ sơ cá nhân', users: 'Quản lý tài khoản', apartments: 'Căn hộ', households: 'Hộ gia đình và nhân khẩu', residence: 'Tạm trú, tạm vắng', changes: 'Biến động nhân khẩu', contributions: 'Đóng góp tự nguyện', payments: 'Phí nội bộ', statistics: 'Phí nội bộ', 'voluntary-statistics': 'Đóng góp tự nguyện', 'household-statistics': 'Thống kê theo hộ', 'time-statistics': 'Thống kê theo thời gian', 'resident-statistics': 'Thống kê dân cư', dashboard: 'Tổng quan' }
  const collectionActive = ['voluntary-statistics', 'statistics', 'payments', 'contributions', 'payment-claims', 'utility', 'utility-statistics'].includes(page)
  const canManageParking = account?.roles.some(r => ['ADMIN','MANAGER','PARKING_MANAGER'].includes(r)) ?? false
  const canReviewParking = account?.roles.some(r => ['ADMIN','PARKING_MANAGER'].includes(r)) ?? false
  const canManageResidents = account?.roles.some(role => role === 'ADMIN' || role === 'MANAGER') ?? false

  useEffect(() => {
    const expired = () => { if (!account) return; setAccount(null); setPage('login'); setError('Phiên đăng nhập đã hết. Vui lòng đăng nhập lại.') }
    window.addEventListener('bluemoon:unauthenticated', expired)
    return () => window.removeEventListener('bluemoon:unauthenticated', expired)
  }, [account])

  useEffect(() => { api<Account>('/api/account/me').then(a => { setAccount(a); setFullName(a.full_name); setPage(a.roles.includes('RESIDENT') ? 'resident-portal' : a.roles.includes('PARKING_MANAGER') && !a.roles.some(r => r === 'ADMIN' || r === 'MANAGER') ? 'parking' : 'dashboard') }).catch(() => {}).finally(() => setLoading(false)) }, [])
  async function run(action: () => Promise<void>) { if (busy) return; setBusy(true); setError(''); setNotice(''); try { await action() } catch (e) { setError(e instanceof Error ? e.message : 'Không thể kết nối máy chủ.') } finally { setBusy(false) } }
  async function login(e: FormEvent) { e.preventDefault(); await run(async () => { if (!/^[0-9]{10,15}$/.test(phoneNumber)) throw new Error('Số điện thoại cần gồm 10–15 chữ số.'); const a = await api<Account>('/api/auth/login', 'POST', { phoneNumber, password }); setAccount(a); setFullName(a.full_name); setPassword(''); setPage(a.roles.includes('RESIDENT') ? 'resident-portal' : a.roles.includes('PARKING_MANAGER') && !a.roles.some(r => r === 'ADMIN' || r === 'MANAGER') ? 'parking' : 'dashboard') }) }
  async function logout() { await run(async () => { await api('/api/auth/logout', 'POST'); setAccount(null); setPage('login') }) }
  async function openUsers() { await run(async () => { setUsers(await api<Account[]>('/api/admin/users')); setPage('users') }) }

  function go(next: 'login' | 'create-account' | 'profile') { setError(''); setNotice(''); setPage(next) }
  function navItem(destination: typeof page, label: string, related: string[] = []) {
    const active = page === destination || related.includes(page)
    const icons = { dashboard: 'home', apartments: 'building', households: 'users', residence: 'calendar', changes: 'movement', 'resident-statistics': 'chart', 'payment-claims': 'check', payments: 'receipt', utility: 'bolt', contributions: 'gift', parking: 'parking', 'parking-requests': 'check', 'resident-portal': 'wallet', 'resident-parking': 'parking' } as const
    const icon = icons[destination as keyof typeof icons] ?? 'users'
    return <button type="button" className={active ? 'nav-item active' : 'nav-item'} aria-current={active ? 'page' : undefined} onClick={() => { setPage(destination); setError(''); setNotice('') }}><Icon name={icon}/><span>{label}</span></button>
  }


  if (loading) return <main className="loading-screen" role="status"><span className="spinner" /> Đang tải thông tin tài khoản...</main>

  if (!account) return <main className="auth-page">
    <div className="auth-top"><Brand /><span className="auth-top-label">Cổng quản lý chung cư</span></div>
    <div className="auth-layout">
      <section className="auth-intro"><p className="eyebrow">HỆ THỐNG QUẢN LÝ BLUEMOON</p><h1>Quản lý chung cư<br/><span>đơn giản hơn.</span></h1><p>Không gian làm việc dành cho Ban quản trị và các thành viên được cấp quyền.</p></section>
      <div className="auth-content">
        <section className="form-card auth-card"><div className="card-kicker">CHÀO MỪNG TRỞ LẠI</div><h2>Đăng nhập</h2><p className="form-description">Nhập thông tin tài khoản để tiếp tục.</p>{error && <p className="form-error" role="alert">{error}</p>}{notice && <p className="form-notice" role="status">{notice}</p>}<form onSubmit={login} className="form-stack"><div className="field"><label htmlFor="login-phone">Số điện thoại</label><input id="login-phone" type="tel" inputMode="numeric" autoComplete="username" maxLength={15} placeholder="Nhập số điện thoại" required value={phoneNumber} onChange={e => setPhoneNumber(e.target.value)} /></div><div className="field"><label htmlFor="login-password">Mật khẩu</label><input id="login-password" type="password" autoComplete="current-password" placeholder="Nhập mật khẩu" required value={password} onChange={e => setPassword(e.target.value)} /></div><button className="primary-button full-width" disabled={busy}>{busy ? 'Đang đăng nhập...' : 'Đăng nhập'} <Icon name="arrow" size={17}/></button></form></section><p className="auth-switch">Liên hệ Ban quản lý để được cấp tài khoản.</p>
      </div>
    </div><footer className="auth-footer"><span>© BlueMoon · Hệ thống quản lý chung cư</span><span>Dành cho thành viên được cấp quyền</span></footer>
  </main>

  return <div className="app-shell">
    <aside className="sidebar"><Brand light/><nav aria-label="Điều hướng chính" className="sidebar-nav sidebar-grouped">
      {account.roles.includes('RESIDENT') && <section className="sidebar-nav-section" aria-labelledby="nav-resident-title"><h2 id="nav-resident-title" className="sidebar-group-title">Dịch vụ cư dân</h2>{navItem('resident-portal', 'Khoản thu của hộ')}{navItem('resident-parking', 'Đăng ký phương tiện')}</section>}
      {canManageResidents && <>
        <section className="sidebar-nav-section" aria-labelledby="nav-overview-title"><h2 id="nav-overview-title" className="sidebar-group-title">Tổng quan &amp; căn hộ</h2>{navItem('dashboard', 'Tổng quan')}{navItem('apartments', 'Căn hộ')}</section>
        <section className="sidebar-nav-section" aria-labelledby="nav-population-title"><h2 id="nav-population-title" className="sidebar-group-title">Quản lý dân cư</h2>{navItem('households', 'Hộ gia đình và nhân khẩu')}{navItem('residence', 'Tạm trú, tạm vắng')}{navItem('changes', 'Biến động nhân khẩu', ['resident-statistics'])}</section>
        <section className="sidebar-nav-section" aria-labelledby="nav-fees-title"><h2 id="nav-fees-title" className="sidebar-group-title">Quản lý khoản thu</h2>{navItem('payment-claims', 'Xác nhận thanh toán')}{navItem('payments', 'Phí nội bộ', ['statistics'])}{navItem('utility', 'Phí tiện ích', ['utility-statistics'])}{navItem('contributions', 'Đóng góp tự nguyện', ['voluntary-statistics'])}</section>
      </>}
      {canManageParking && <>
        <section className="sidebar-nav-section" aria-labelledby="nav-parking-title"><h2 id="nav-parking-title" className="sidebar-group-title">Quản lý nhà xe</h2>{navItem('parking', 'Danh sách phương tiện')}{canReviewParking && navItem('parking-requests', 'Duyệt yêu cầu xe')}{navItem('parking-fees', 'Phí gửi xe', ['parking-statistics'])}</section>
      </>}
      {account.roles.includes('ADMIN') && <section className="sidebar-nav-section" aria-labelledby="nav-admin-title"><h2 id="nav-admin-title" className="sidebar-group-title">Quản trị hệ thống</h2><button type="button" className={page === 'users' ? 'nav-item active' : 'nav-item'} aria-current={page === 'users' ? 'page' : undefined} disabled={busy} onClick={openUsers}><Icon name="shield"/><span>Quản lý tài khoản</span></button>{navItem('create-account', 'Tạo tài khoản')}</section>}
    </nav><div className="sidebar-bottom"><span className="sidebar-badge"><Icon name="shield" size={16}/></span><div><strong>BlueMoon v1.0</strong><small>Cổng thông tin quản trị</small></div></div></aside>
    <div className="workspace"><header className="topbar"><div className="breadcrumb"><span>BlueMoon</span><span className="breadcrumb-slash">/</span><>{collectionActive && <><span>Quản lý khoản thu</span><span className="breadcrumb-slash">/</span></>}<strong>{pageTitle[page]}</strong></></div><div className="topbar-actions"><button type="button" className="topbar-user profile-shortcut" aria-label="Mở hồ sơ cá nhân" title="Hồ sơ cá nhân" aria-current={page === 'profile' ? 'page' : undefined} onClick={() => go('profile')}><span className="avatar">{initials(account.full_name)}</span><span className="user-meta"><strong>{account.full_name}</strong><small>{account.roles.map(roleLabel).join(', ')}</small></span></button><button className="logout-button" onClick={logout} disabled={busy} aria-label="Đăng xuất"><Icon name="logout"/><span>Đăng xuất</span></button></div></header>
      <main className="main-content">{(page === 'users' || page === 'profile') && <div className="page-heading"><div><p className="eyebrow">QUẢN LÝ TÀI KHOẢN</p><h1>{pageTitle[page]}</h1><p>{page === 'users' ? 'Xem danh sách và quản lý hoạt động tài khoản.' : page === 'profile' ? 'Quản lý thông tin cá nhân và bảo mật tài khoản của bạn.' : ''}</p></div><div className="page-heading-icon"><Icon name={page === 'users' ? 'users' : 'profile'} size={23}/></div></div>}
        {error && <p className="form-error page-message" role="alert">{error}</p>}{notice && <p className="form-notice page-message" role="status"><Icon name="check" size={17}/> {notice}</p>}
        {page === 'profile' && <><div className="identity-card"><span className="identity-avatar">{initials(account.full_name)}</span><div className="identity-text"><h2>{account.full_name}</h2><p>{account.phone_number || "Chưa cập nhật số điện thoại"}</p></div><span className="status-badge status-active"><span/>Đang hoạt động</span></div>{account.home && <section className="form-card profile-home"><h2>Thông tin căn hộ</h2><dl className="parking-capacity-summary"><div><dt>Căn hộ (số nhà)</dt><dd>{account.home.apartmentNumber || 'Chưa cập nhật'}</dd></div><div><dt>Mã căn hộ</dt><dd>{account.home.apartmentCode}</dd></div><div><dt>Mã hộ gia đình</dt><dd>{account.home.householdCode}</dd></div><div><dt>Thành viên đang cư trú</dt><dd>{account.home.memberCount} người</dd></div></dl></section>}<div className="account-grid"><section className="form-card"><div className="card-heading"><span className="card-icon"><Icon name="profile"/></span><div><h2>Thông tin cá nhân</h2><p>Cập nhật thông tin hiển thị của bạn.</p></div></div><form className="form-stack" onSubmit={e => { e.preventDefault(); void run(async () => { const a = await api<Account>('/api/account/me', 'PUT', { fullName }); setAccount(a); setNotice('Đã cập nhật thông tin.') }) }}><div className="field"><label htmlFor="profile-name">Họ và tên</label><input id="profile-name" maxLength={100} required value={fullName} onChange={e => setFullName(e.target.value)} /></div><div className="field"><label htmlFor="profile-phone">Số điện thoại</label><input id="profile-phone" type="tel" value={account.phone_number ?? ""} placeholder="Chưa cập nhật" readOnly /><p className="field-hint">Số điện thoại không thể thay đổi tại đây.</p></div><div className="field"><span className="field-label">Vai trò</span><div className="role-tags">{account.roles.map(role => <span className="role-tag" key={role}>{roleLabel(role)}</span>)}</div></div><div className="card-actions"><button className="primary-button" disabled={busy}>Lưu thông tin</button></div></form></section><section className="form-card"><div className="card-heading"><span className="card-icon"><Icon name="lock"/></span><div><h2>Đổi mật khẩu</h2><p>Giữ tài khoản của bạn an toàn.</p></div></div><form className="form-stack" onSubmit={e => { e.preventDefault(); void run(async () => { if (new TextEncoder().encode(newPassword).length > 72) throw new Error('Mật khẩu tối đa 72 byte UTF-8.'); await api('/api/account/password', 'POST', { currentPassword, newPassword }); setCurrentPassword(''); setNewPassword(''); setAccount(null); setPage('login'); setNotice('Đã đổi mật khẩu. Vui lòng đăng nhập lại.') }) }}><div className="field"><label htmlFor="current-password">Mật khẩu hiện tại</label><input id="current-password" type="password" autoComplete="current-password" placeholder="Nhập mật khẩu hiện tại" required value={currentPassword} onChange={e => setCurrentPassword(e.target.value)} /></div><div className="field"><label htmlFor="new-password">Mật khẩu mới</label><input id="new-password" type="password" autoComplete="new-password" placeholder="Nhập mật khẩu mới" required minLength={8} value={newPassword} onChange={e => setNewPassword(e.target.value)} /><p className="field-hint">Ít nhất 8 ký tự và tối đa 72 byte UTF-8.</p></div><div className="info-box"><Icon name="shield" size={18}/><span>Bạn sẽ đăng nhập lại sau khi đổi mật khẩu.</span></div><div className="card-actions"><button className="secondary-button" disabled={busy}>Đổi mật khẩu</button></div></form></section></div></>}
        {page === 'create-account' && account.roles.includes('ADMIN') && <CreateAccountPage />}
        {page === 'users' && account.roles.includes('ADMIN') && <AccountManagementPage users={users} selfId={account.id} onUpdated={async () => setUsers(await api<Account[]>('/api/admin/users'))} />}
        {account.roles.includes('RESIDENT') && page === 'resident-portal' && <ResidentPortal />}
        {account.roles.includes('RESIDENT') && page === 'resident-parking' && <ResidentParking />}
        {canManageResidents && page === 'payment-claims' && <PaymentClaimsPage />}
        {canManageResidents && page === 'utility' && <PaymentPage key="utility" category="UTILITY" />}
        {canManageResidents && page === 'utility-statistics' && <PaymentPage key="utility-statistics" category="UTILITY" initialView="statistics" />}
        {canManageParking && ['parking', 'parking-requests', 'parking-fees', 'parking-statistics'].includes(page) && <ParkingWorkspace key={page} initialView={page === 'parking-requests' ? 'requests' : page === 'parking-fees' || page === 'parking-statistics' ? 'fees' : 'vehicles'} initialFeeView={page === 'parking-statistics' ? 'statistics' : 'current'} onViewChange={view => setPage(view === 'requests' ? 'parking-requests' : view === 'fees' ? 'parking-fees' : 'parking')} canApprove={canReviewParking} />}
        {canManageResidents && page === 'apartments' && <ApartmentWorkspace />}
        {canManageResidents && page === 'households' && <HouseholdPage />}
        {canManageResidents && page === 'residence' && <ResidencePage />}
        {canManageResidents && (page === 'changes' || page === 'resident-statistics') && <ResidentWorkspace key={page} initialPage={page === 'resident-statistics' ? 'statistics' : 'changes'} />}
        {canManageResidents && page === 'contributions' && <ContributionPage />}
        {canManageResidents && page === 'payments' && <PaymentPage key="standard" category="STANDARD" />}
        {canManageResidents && page === 'statistics' && <PaymentPage key="standard-statistics" category="STANDARD" initialView="statistics" />}
        {canManageResidents && page === 'voluntary-statistics' && <ContributionPage initialView="statistics" />}
        {canManageResidents && page === 'dashboard' && <DashboardPage onNavigate={destination => { setPage(destination) }} />}
      </main><footer className="workspace-footer"><span>BlueMoon · Hệ thống quản lý chung cư</span><span>Không gian quản trị</span></footer></div>
  </div>
}

export default App
