import { useEffect, useState, type FormEvent } from 'react'
import { api } from './accountApi'

type Home = { id: number; code: string }
type Member = { id: number; fullName: string; dateOfBirth: string }
export default function CreateAccountPage() {
  const [role, setRole] = useState('MANAGER')
  const [homes, setHomes] = useState<Home[]>([])
  const [loading, setLoading] = useState(true)
  const [householdId, setHouseholdId] = useState('')
  const [residentId, setResidentId] = useState('')
  const [members, setMembers] = useState<Member[]>([])
  const [membersLoading, setMembersLoading] = useState(false)
  const [membersError, setMembersError] = useState('')
  const [membersRetry, setMembersRetry] = useState(0)
  const [username, setUsername] = useState('')
  const [fullName, setFullName] = useState('')
  const [phoneNumber, setPhoneNumber] = useState('')
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  useEffect(() => {
    let active = true
    api<Home[]>('/api/admin/resident-households').then(data => { if (active) setHomes(data) }).catch(cause => { if (active) setError(cause instanceof Error ? cause.message : 'Không tải được danh sách hộ.') }).finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [])
  useEffect(() => {
    if (role !== 'RESIDENT' || !householdId) return
    let active = true
    setMembersLoading(true); setMembersError('')
    api<Member[]>(`/api/admin/resident-households/${householdId}/members`).then(data => { if (active) setMembers(data) }).catch(cause => { if (active) setMembersError(cause instanceof Error ? cause.message : 'Không tải được thành viên trong hộ.') }).finally(() => { if (active) setMembersLoading(false) })
    return () => { active = false }
  }, [role, householdId, membersRetry])
  async function submit(event: FormEvent) {
    event.preventDefault()
    if (busy) return
    setError(''); setNotice('')
    if (role === 'RESIDENT' && (membersLoading || !householdId || !members.some(member => String(member.id) === residentId))) { setError('Vui lòng chọn hộ gia đình và thành viên trong hộ.'); return }
    if (new TextEncoder().encode(password).length > 72) { setError('Mật khẩu tối đa 72 byte UTF-8.'); return }
    setBusy(true)
    try {
      await api('/api/admin/users', 'POST', { account: { username, fullName: fullName.trim(), phoneNumber, password }, role, householdId: role === 'RESIDENT' ? Number(householdId) : null, residentId: role === 'RESIDENT' ? Number(residentId) : null })
      setNotice(`Đã tạo tài khoản ${username}. Người dùng có thể đăng nhập bằng số điện thoại đã khai báo.`)
      setUsername(''); setFullName(''); setPhoneNumber(''); setPassword(''); setHouseholdId(''); setResidentId(''); setMembers([])
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Không thể tạo tài khoản.') }
    finally { setBusy(false) }
  }
  return <section className="create-account-page"><div className="page-heading"><div><p className="eyebrow">QUẢN TRỊ HỆ THỐNG</p><h1>Tạo tài khoản</h1><p>Cấp tài khoản truy cập cho quản lý hoặc đại diện hộ gia đình.</p></div></div>
    <section className="form-card create-account-card"><h2>Thông tin tài khoản</h2><p className="form-description">Tài khoản có hiệu lực ngay sau khi tạo. Người dùng đăng nhập bằng số điện thoại.</p>
      {notice && <p className="form-notice" role="status">{notice}</p>}{error && <p className="form-error" role="alert">{error}</p>}
      <form className="form-stack" onSubmit={submit}><fieldset disabled={busy} className="create-account-fields">
        <label className="field">Loại tài khoản<select value={role} onChange={event => { setRole(event.target.value); setHouseholdId(''); setResidentId(''); setFullName(''); setMembers([]); setMembersError(''); setMembersLoading(false); setNotice('') }}><option value="MANAGER">Quản lý</option><option value="PARKING_MANAGER">Quản lý nhà xe</option><option value="RESIDENT">Cư dân</option></select></label>
        {role === 'RESIDENT' && <label className="field">Mã hộ gia đình<select required disabled={loading} value={householdId} onChange={event => { setHouseholdId(event.target.value); setResidentId(''); setFullName(''); setMembers([]); setMembersError(''); setMembersLoading(Boolean(event.target.value)) }}><option value="">{loading ? 'Đang tải hộ gia đình…' : 'Chọn mã hộ gia đình'}</option>{homes.map(home => <option key={home.id} value={home.id}>{home.code}</option>)}</select><small>Mỗi hộ có một tài khoản đại diện. Chỉ chọn được hộ đang hoạt động.</small></label>}
        {role === 'RESIDENT' ? <div className="field"><label htmlFor="account-member">Họ và tên</label><select id="account-member" required disabled={!householdId || membersLoading || !members.length} value={residentId} onChange={event => { setResidentId(event.target.value); setFullName(members.find(member => String(member.id) === event.target.value)?.fullName ?? '') }}><option value="">{!householdId ? 'Chọn mã hộ gia đình trước' : membersLoading ? 'Đang tải thành viên…' : membersError ? 'Không tải được thành viên' : !members.length ? 'Hộ chưa có thành viên đang cư trú' : 'Chọn thành viên trong hộ'}</option>{members.map(member => <option key={member.id} value={member.id}>{member.fullName} · Sinh năm {member.dateOfBirth.slice(0, 4)}</option>)}</select>{membersError ? <div role="alert"><p className="form-error">{membersError}</p><button type="button" className="text-button" onClick={() => setMembersRetry(value => value + 1)}>Tải lại thành viên</button></div> : <small>Chọn người sử dụng tài khoản trong các thành viên đang cư trú của hộ.</small>}</div> : <label className="field">Họ và tên<input required maxLength={100} autoComplete="off" value={fullName} onChange={event => setFullName(event.target.value)} /></label>}
        <div className="create-account-grid"><label className="field">Tên đăng nhập<input required pattern="[A-Za-z0-9_.]{3,50}" minLength={3} maxLength={50} autoComplete="off" value={username} onChange={event => setUsername(event.target.value)} /><small>3–50 ký tự: chữ, số, dấu chấm hoặc gạch dưới.</small></label>
        <label className="field">Số điện thoại<input required type="tel" pattern="[0-9]{10,15}" maxLength={15} autoComplete="off" value={phoneNumber} onChange={event => setPhoneNumber(event.target.value)} /></label></div>
        <label className="field">Mật khẩu ban đầu<input required type="password" minLength={8} maxLength={72} autoComplete="new-password" value={password} onChange={event => setPassword(event.target.value)} /><small>Tối thiểu 8 ký tự. Người dùng có thể đổi trong Hồ sơ cá nhân.</small></label>
        <div className="create-account-actions"><button className="primary-button" disabled={busy || (role === 'RESIDENT' && (loading || membersLoading || !householdId || !residentId))}>{busy ? 'Đang tạo…' : 'Tạo tài khoản'}</button></div>
      </fieldset></form>
    </section></section>
}
