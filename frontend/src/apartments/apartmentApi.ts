import { request } from '../api.ts'

export type Apartment = { id: string; code: string; floor: number; area: string; status: 'ACTIVE' | 'INACTIVE'; version: number }
export type ApartmentPage = { items: Apartment[]; page: number; size: number; totalElements: number; totalPages: number }
export type ApartmentDraft = { code: string; floor: string; area: string }
export function validateDraft(draft: ApartmentDraft): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!/^[A-Za-z0-9][A-Za-z0-9-]{0,31}$/.test(draft.code.trim())) errors.code = 'Mã gồm 1–32 ký tự chữ, số hoặc dấu gạch ngang.'
  if (!/^[0-9]+$/.test(draft.floor) || Number(draft.floor) < 1 || Number(draft.floor) > 100) errors.floor = 'Tầng phải là số nguyên từ 1 đến 100.'
  if (!/^(?:0|[1-9][0-9]{0,7})(?:\.[0-9]{1,2})?$/.test(draft.area) || /^0(?:\.0{1,2})?$/.test(draft.area)) errors.area = 'Diện tích phải lớn hơn 0, tối đa 8 chữ số nguyên và 2 chữ số lẻ.'
  return errors
}
export const apartmentApi = {
  list: (page: number, signal?: AbortSignal) => request<ApartmentPage>(`/api/apartments?page=${page}&size=10&sort=code,asc`, 'GET', undefined, signal),
  get: (id: string) => request<Apartment>(`/api/apartments/${encodeURIComponent(id)}`),
  create: (draft: ApartmentDraft) => request<Apartment>('/api/apartments', 'POST', { code: draft.code.trim(), floor: Number(draft.floor), area: draft.area }),
  update: (value: Apartment, draft: ApartmentDraft) => request<Apartment>(`/api/apartments/${encodeURIComponent(value.id)}`, 'PUT', { floor: Number(draft.floor), area: draft.area, version: value.version }),
  deactivate: (value: Apartment) => request<void>(`/api/apartments/${encodeURIComponent(value.id)}?expectedVersion=${value.version}`, 'DELETE'),
}
