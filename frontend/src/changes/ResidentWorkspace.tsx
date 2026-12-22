import { useState } from 'react'
import ChangesPage from './ChangesPage'
import ResidentStatisticsPage from '../statistics/ResidentStatisticsPage'
import '../households/households.css'
import '../apartments/apartments.css'

export default function ResidentWorkspace({ initialPage = 'changes' }: { initialPage?: 'changes' | 'statistics' }) {
  const [page, setPage] = useState(initialPage)
  return <section className="households" aria-labelledby="resident-workspace-title">
    <div className="household-heading"><div><p className="eyebrow">DÂN CƯ</p><h1 id="resident-workspace-title">Biến động nhân khẩu</h1><p>Tra cứu lịch sử thay đổi và thống kê dân cư.</p></div></div>
    <nav className="apartment-subpages" aria-label="Các mục biến động và thống kê dân cư">
      <button type="button" className={page === 'changes' ? 'primary' : ''} aria-current={page === 'changes' ? 'page' : undefined} onClick={() => setPage('changes')}>Biến động nhân khẩu</button>
      <button type="button" className={page === 'statistics' ? 'primary' : ''} aria-current={page === 'statistics' ? 'page' : undefined} onClick={() => setPage('statistics')}>Thống kê dân cư</button>
    </nav>
    <div hidden={page !== 'changes'}><ChangesPage embedded /></div>
    <div hidden={page !== 'statistics'}><ResidentStatisticsPage /></div>
  </section>
}
