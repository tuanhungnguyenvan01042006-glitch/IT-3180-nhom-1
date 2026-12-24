import { useState } from 'react'
import ParkingPage from './ParkingPage'
import ParkingRequestsPage from './ParkingRequestsPage'
import PaymentPage from '../payments/PaymentPage'
import '../payments/payments.css'

export default function ParkingWorkspace({ canApprove, initialView = 'vehicles', initialFeeView = 'current', onViewChange }: { canApprove: boolean; initialView?: 'vehicles' | 'requests' | 'fees'; initialFeeView?: 'current' | 'statistics'; onViewChange?: (view: 'vehicles' | 'requests' | 'fees') => void }) {
  const [page, setPage] = useState<'vehicles' | 'requests' | 'fees'>(initialView)
  function navigate(view: 'vehicles' | 'requests' | 'fees') { setPage(view); onViewChange?.(view) }
  return <section className="service-workspace payments-internal">
    <header className="page-heading"><div><p className="eyebrow">KHÔNG GIAN QUẢN TRỊ</p><h1>Quản lý nhà xe</h1><p>Theo dõi phương tiện và xử lý yêu cầu đăng ký, hủy xe của cư dân.</p></div>
    </header>
    <nav className="payment-subpages" aria-label="Các trang con của quản lý nhà xe">
      <button type="button" className="payment-subpage-link" aria-current={page === 'vehicles' ? 'page' : undefined} onClick={() => navigate('vehicles')}>Danh sách phương tiện</button>
      {canApprove && <button type="button" className="payment-subpage-link" aria-current={page === 'requests' ? 'page' : undefined} onClick={() => navigate('requests')}>Duyệt yêu cầu xe</button>}
      <button type="button" className="payment-subpage-link" aria-current={page === 'fees' ? 'page' : undefined} onClick={() => navigate('fees')}>Phí gửi xe</button>
    </nav>
    {page === 'fees' ? <PaymentPage category="PARKING" initialView={initialFeeView} /> : page === 'requests' && canApprove ? <ParkingRequestsPage embedded /> : <ParkingPage embedded />}
  </section>
}
