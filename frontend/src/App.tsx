import './App.css'
import ApartmentPage from './apartments/ApartmentPage'

function App() {
  return (
    <div className="layout">
      <aside className="sidebar" aria-label="BlueMoon">
        <strong>BlueMoon</strong>
        <p>Quản lý chung cư</p>
      </aside>
      <main>
        <header><span>Ban quản trị</span></header>
        <ApartmentPage />
      </main>
    </div>
  )
}

export default App
