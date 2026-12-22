import { useState } from 'react'
import ApartmentPage from './ApartmentPage'
import ApartmentHistoryPage from './ApartmentHistoryPage'
import './apartments.css'

export default function ApartmentWorkspace() {
  const [page, setPage] = useState<'list' | 'history'>('list')
  return <section className="apartments" aria-labelledby="apartment-workspace-title">
    <div className="apartment-heading"><div><p className="eyebrow">DÂN CƯ · CĂN HỘ</p><h1 id="apartment-workspace-title">Quản lý căn hộ</h1><p>Quản lý thông tin và tra cứu lịch sử cư trú của căn hộ.</p></div></div>
    <nav className="apartment-subpages" aria-label="Các trang con của căn hộ">
      <button type="button" className={page === 'list' ? 'primary' : ''} aria-current={page === 'list' ? 'page' : undefined} onClick={() => setPage('list')}>Danh sách căn hộ</button>
      <button type="button" className={page === 'history' ? 'primary' : ''} aria-current={page === 'history' ? 'page' : undefined} onClick={() => setPage('history')}>Lịch sử căn hộ</button>
    </nav>
    {page === 'list' ? <ApartmentPage embedded /> : <ApartmentHistoryPage embedded />}
  </section>
}
