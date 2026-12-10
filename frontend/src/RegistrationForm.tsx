import { useState, type FormEvent } from 'react'
import { registerAccount } from './registrationApi'

function RegistrationForm() {
  const [fullName, setFullName] = useState('')
  const [username, setUsername] = useState('')
  const [phoneNumber, setPhoneNumber] = useState('')
  const [password, setPassword] = useState('')
  const [confirmation, setConfirmation] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [success, setSuccess] = useState(false)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (submitting) return
    setError('')
    if (!fullName.trim() || fullName.length > 100) return setError('Vui lòng nhập họ tên, tối đa 100 ký tự.')
    if (!/^[A-Za-z0-9_.]{3,50}$/.test(username)) return setError('Tên đăng nhập cần 3–50 ký tự chữ, số, dấu chấm hoặc gạch dưới.')
    if (!/^[0-9]{10,15}$/.test(phoneNumber)) return setError('Số điện thoại cần gồm 10–15 chữ số.')
    if (!password.trim() || password.length < 8 || new TextEncoder().encode(password).length > 72) return setError('Mật khẩu cần ít nhất 8 ký tự và tối đa 72 byte UTF-8.')
    if (password !== confirmation) return setError('Mật khẩu xác nhận không khớp.')
    setSubmitting(true)
    try {
      await registerAccount({ fullName: fullName.trim(), username, phoneNumber, password })
      setPassword(''); setConfirmation(''); setSuccess(true)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Có lỗi xảy ra. Vui lòng thử lại.')
    } finally { setSubmitting(false) }
  }

  if (success) return <section className="form-card auth-card success" aria-live="polite"><div className="success-icon" aria-hidden="true">✓</div><p className="card-kicker">ĐĂNG KÝ THÀNH CÔNG</p><h2>Đã gửi yêu cầu tài khoản</h2><p>Tài khoản của bạn đang chờ Admin kích hoạt và cấp quyền. Vui lòng liên hệ Ban quản trị để được hỗ trợ.</p><button className="secondary-button" type="button" onClick={() => { setSuccess(false); setUsername(''); setFullName(''); setPhoneNumber('') }}>Đăng ký tài khoản khác</button></section>

  return (
    <section className="form-card auth-card" aria-labelledby="form-title">
      <p className="card-kicker">BẮT ĐẦU TẠI ĐÂY</p>
      <h2 id="form-title">Tạo tài khoản</h2>
      <p className="form-description">Điền thông tin bên dưới để gửi yêu cầu đăng ký.</p>
      <form onSubmit={handleSubmit} noValidate className="registration-form">
        <label htmlFor="fullName">Họ và tên</label>
        <input id="fullName" name="fullName" autoComplete="name" maxLength={100} value={fullName} onChange={e => setFullName(e.target.value)} required />
        <label htmlFor="username">Tên đăng nhập</label>
        <input id="username" name="username" autoComplete="username" maxLength={50} value={username} onChange={e => setUsername(e.target.value)} aria-describedby="username-hint" required />
        <p className="field-hint" id="username-hint">3–50 ký tự chữ, số, dấu chấm hoặc gạch dưới.</p>
        <label htmlFor="phoneNumber">Số điện thoại</label>
        <input id="phoneNumber" name="phoneNumber" type="tel" inputMode="numeric" autoComplete="tel" maxLength={15} value={phoneNumber} onChange={e => setPhoneNumber(e.target.value)} aria-describedby="phone-hint" required />
        <p className="field-hint" id="phone-hint">Nhập 10–15 chữ số, dùng để đăng nhập.</p>
        <label htmlFor="password">Mật khẩu</label>
        <input id="password" name="password" type="password" autoComplete="new-password" value={password} onChange={e => setPassword(e.target.value)} aria-describedby="password-hint" required />
        <p className="field-hint" id="password-hint">Ít nhất 8 ký tự, tối đa 72 byte UTF-8.</p>
        <label htmlFor="confirmation">Xác nhận mật khẩu</label>
        <input id="confirmation" name="confirmation" type="password" autoComplete="new-password" value={confirmation} onChange={e => setConfirmation(e.target.value)} required />
        {error && <p className="form-error" role="alert">{error}</p>}
        <button className="primary-button" type="submit" disabled={submitting}>{submitting ? 'Đang gửi yêu cầu…' : 'Đăng ký tài khoản'} <span aria-hidden="true">→</span></button>
      </form>
      <p className="card-footnote">Tài khoản sẽ được Admin xem xét và cấp quyền.</p>
    </section>
  )
}
export default RegistrationForm
