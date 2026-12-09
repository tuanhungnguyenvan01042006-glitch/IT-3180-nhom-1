import RegistrationForm from './RegistrationForm'
import './App.css'

function App() {
  return (
    <main className="registration-page">
      <div className="page-inner">
        <div className="brand"><span className="brand-mark" aria-hidden="true">◒</span><span>BlueMoon<small>QUẢN LÝ CHUNG CƯ</small></span></div>
        <div className="registration-layout">
          <section className="intro" aria-labelledby="intro-title">
            <p className="eyebrow">KHÔNG GIAN BAN QUẢN TRỊ</p>
            <h1 id="intro-title">Cùng chăm chút<br /><span>mái nhà BlueMoon.</span></h1>
            <p>Tạo tài khoản để kết nối với hệ thống quản lý cư dân và thu phí của chung cư.</p>
            <div className="approval-note"><span aria-hidden="true">✓</span><div><strong>Quyền truy cập được xét duyệt</strong><p>Sau khi đăng ký, tài khoản cần được Admin kích hoạt và cấp quyền.</p></div></div>
          </section>
          <RegistrationForm />
        </div>
        <footer>BlueMoon <span>·</span> Hệ thống quản lý chung cư</footer>
      </div>
    </main>
  )
}
export default App
