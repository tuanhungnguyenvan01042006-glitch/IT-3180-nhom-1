import './App.css'

function App() {
  return (
    <div className="layout">
      <aside className="sidebar" aria-label="BlueMoon">
        <strong>BlueMoon</strong>
        <p>Quản lý chung cư</p>
      </aside>
      <main>
        <header><span>Ban quản trị</span></header>
        <section className="content">
          <p className="eyebrow">BLUE MOON · V1.0</p>
          <h1>Không gian quản trị</h1>
          <p>Hệ thống quản lý dân cư và thu phí đang được xây dựng.</p>
        </section>
      </main>
    </div>
  )
}

export default App
