import { useState } from 'react'
import ParkingPage from './ParkingPage'
import ParkingRequestsPage from './ParkingRequestsPage'
import '../payments/payments.css'

export default function ParkingWorkspace({ canApprove, onOpenFees, initialView = 'vehicles', onViewChange }: { canApprove: boolean; onOpenFees: () => void; initialView?: 'vehicles' | 'requests'; onViewChange?: (view: 'vehicles' | 'requests') => void }) {
  const [page, setPage] = useState<'vehicles' | 'requests'>(initialView)
  function navigate(view: 'vehicles' | 'requests') { setPage(view); onViewChange?.(view) }
  return <section className="service-workspace payments-internal">
    <header className="page-heading"><div><p className="eyebrow">KHÔNG GIAN QUẢN TRỊ</p><h1>Quản lý nhà xe</h1><p>Theo dõi phương tiện và xử lý yêu cầu đăng ký, hủy xe của cư dân.</p></div>
      <button type="button" className="parking-fees-link" onClick={onOpenFees}>Phát hành phí gửi xe <span aria-hidden="true">↗</span></button>
    </header>
    <nav className="payment-subpages" aria-label="Các trang con của quản lý nhà xe">
      <button type="button" className="payment-subpage-link" aria-current={page === 'vehicles' ? 'page' : undefined} onClick={() => navigate('vehicles')}>Danh sách phương tiện</button>
      {canApprove && <button type="button" className="payment-subpage-link" aria-current={page === 'requests' ? 'page' : undefined} onClick={() => navigate('requests')}>Duyệt yêu cầu xe</button>}
    </nav>
    {page === 'requests' && canApprove ? <ParkingRequestsPage embedded /> : <ParkingPage embedded />}
  </section>
}
