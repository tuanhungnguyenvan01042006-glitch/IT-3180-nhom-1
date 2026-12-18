import type { Apartment } from '../apartments/apartmentApi'
import type { HouseholdPage as Page } from './householdApi'

export default function HouseholdList({ data, apartments, page, loading, error, busy, onPageChange, onManage }: {
  data: Page | null
  apartments: Apartment[]
  page: number
  loading: boolean
  error: string
  busy: boolean
  onPageChange: (page: number) => void
  onManage: (id: string) => void
}) {
  const apartmentCode = (id: string) => apartments.find(value => value.id === id)?.apartmentNumber ?? id

  return <section className="household-card" aria-label="Danh sách hộ gia đình" aria-busy={loading}>
    <div className="card-heading"><h2>Danh sách hộ</h2><span>{data?.totalElements ?? 0} hộ</span></div>
    {loading ? <p role="status">Đang tải danh sách…</p> : !error && data?.items.length === 0 ? <p className="empty">Chưa có hộ gia đình.</p> : !error && <>
      <div className="table-scroll"><table><thead><tr><th scope="col">Mã hộ</th><th scope="col">Căn hộ</th><th scope="col">Trạng thái</th><th scope="col">Chủ hộ</th><th scope="col">Thao tác</th></tr></thead>
        <tbody>{data?.items.map(value => <tr key={value.id}>
          <th scope="row">{value.code}</th><td>{value.apartmentCode ?? apartmentCode(value.apartmentId)}</td>
          <td><span className={`badge ${value.status.toLowerCase()}`}>{value.status === 'ACTIVE' ? 'Đang hoạt động' : value.status === 'DRAFT' ? 'Bản nháp' : 'Ngừng sử dụng'}</span></td>
          <td>{value.headName ?? (value.headResidentId ? 'Đã gán' : 'Chưa gán')}</td>
          <td><button onClick={() => onManage(value.id)} disabled={busy}>Quản lý</button></td>
        </tr>)}</tbody></table></div>
      <nav className="pagination" aria-label="Phân trang hộ"><button onClick={() => onPageChange(page - 1)} disabled={page === 0 || busy}>Trang trước</button>
        <span>Trang {page + 1} / {Math.max(1, data?.totalPages ?? 1)}</span>
        <button onClick={() => onPageChange(page + 1)} disabled={!data || page + 1 >= data.totalPages || busy}>Trang sau</button></nav>
    </>}
  </section>
}
