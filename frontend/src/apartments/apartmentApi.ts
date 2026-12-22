import { request } from '../api.ts'

export type Apartment = { id: string; code: string; apartmentNumber: string | null; floor: number; area: string; status: 'ACTIVE' | 'AVAILABLE' | 'OCCUPIED' | 'MAINTENANCE'; version: number }
export type ApartmentPage = { items: Apartment[]; page: number; size: number; totalElements: number; totalPages: number }
export type ApartmentDraft = { apartmentNumber: string; floor: string; area: string }
export type ApartmentFilters = { apartmentNumber: string; floor: string; minArea: string; maxArea: string; status: string }
export const emptyFilters: ApartmentFilters = { apartmentNumber: '', floor: '', minArea: '', maxArea: '', status: '' }
export function validateDraft(draft: ApartmentDraft): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!/^[A-Za-z0-9][A-Za-z0-9-]{0,31}$/.test(draft.apartmentNumber.trim())) errors.apartmentNumber = 'Số căn hộ gồm 1–32 ký tự chữ, số hoặc dấu gạch ngang.'
  if (!/^[0-9]+$/.test(draft.floor) || Number(draft.floor) < 6 || Number(draft.floor) > 30) errors.floor = 'Tầng phải là số nguyên từ 6 đến 30.'
  if (!/^(?:0|[1-9][0-9]{0,2})(?:\.[0-9]{1,2})?$/.test(draft.area) || Number(draft.area) < 40 || Number(draft.area) > 350) errors.area = 'Diện tích phải từ 40 đến 350 m², tối đa 2 chữ số thập phân.'
  return errors
}
export const apartmentApi = {
  list: (page: number, signal?: AbortSignal, filters: ApartmentFilters = emptyFilters) => {
    const query = new URLSearchParams({ page: String(page), size: '10', sort: 'apartmentNumber,asc' })
    for (const [key, value] of Object.entries(filters)) if (value.trim()) query.set(key, value.trim())
    return request<ApartmentPage>(`/api/apartments?${query}`, 'GET', undefined, signal)
  },
  get: (id: string) => request<Apartment>(`/api/apartments/${encodeURIComponent(id)}`),
  create: (draft: ApartmentDraft) => request<Apartment>('/api/apartments', 'POST', { apartmentNumber: draft.apartmentNumber.trim(), floor: Number(draft.floor), area: draft.area }),
  update: (value: Apartment, draft: ApartmentDraft) => request<Apartment>(`/api/apartments/${value.id}`, 'PUT', { apartmentNumber: draft.apartmentNumber.trim(), floor: Number(draft.floor), area: draft.area, version: value.version }),
  summary: () => request<{ total: number; available: number; occupied: number; maintenance: number }>('/api/apartments/summary'),
  history: (id: string) => request<Array<{id: number; household_code: string; start_month: string | null; end_month: string | null; head_name: string | null}>>(`/api/apartments/${encodeURIComponent(id)}/history`),
  maintenance: (value: Apartment) => request<Apartment>(`/api/apartments/${value.id}/maintenance?expectedVersion=${value.version}`, 'POST'),
  reopen: (value: Apartment) => request<Apartment>(`/api/apartments/${value.id}/reopen?expectedVersion=${value.version}`, 'POST'),
}
