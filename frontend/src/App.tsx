import { useState } from 'react'
import './App.css'
import ApartmentPage from './apartments/ApartmentPage'
import HouseholdPage from './households/HouseholdPage'

function App() {
  const [section, setSection] = useState<'apartments' | 'households'>('apartments')
  return (
    <div className="layout">
      <aside className="sidebar" aria-label="BlueMoon">
        <strong>BlueMoon</strong>
        <p>Quản lý chung cư</p>
      </aside>
      <main>
        <header><span>Ban quản trị</span></header>
        <nav className="section-nav" aria-label="Quản lý cư dân">
          <button type="button" aria-pressed={section === 'apartments'} onClick={() => setSection('apartments')}>Căn hộ</button>
          <button type="button" aria-pressed={section === 'households'} onClick={() => setSection('households')}>Hộ gia đình</button>
        </nav>
        {section === 'apartments' ? <ApartmentPage /> : <HouseholdPage />}
      </main>
    </div>
  )
}

export default App
