import { request } from '../api.ts'

export type Residence = {
  id: string; residentId: string | null; residentName: string | null; householdId: string; householdCode: string | null; apartmentNumber: string | null; type: 'TEMPORARY_STAY' | 'TEMPORARY_ABSENCE'
  startDate: string; endDate: string | null; status: 'SCHEDULED' | 'ACTIVE' | 'ENDED' | 'CANCELLED'
  note: string | null; cancelledAt: string | null; cancelReason: string | null; version: number
}
export type ResidencePage = { items: Residence[]; page: number; size: number; totalElements: number; totalPages: number }
export type ResidenceDraft = { residentId: string; type: Residence['type']; startDate: string; endDate: string; note: string }
export type GuestDraft = { householdId: string; fullName: string; dateOfBirth: string; identityNumber: string; startDate: string; endDate: string; note: string }
export function businessToday() {
  const parts = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).formatToParts(new Date())
  return `${parts.find(p => p.type === 'year')!.value}-${parts.find(p => p.type === 'month')!.value}-${parts.find(p => p.type === 'day')!.value}`
}
export function validDate(value: string) {
  const parsed = new Date(`${value}T00:00:00Z`)
  return /^\d{4}-\d{2}-\d{2}$/.test(value) && !Number.isNaN(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value
}
export function validateResidence(draft: ResidenceDraft) {
  const errors: Record<string, string> = {}
  if (!draft.residentId) errors.residentId = 'Chọn nhân khẩu.'
  if (!validDate(draft.startDate)) errors.startDate = 'Ngày bắt đầu không hợp lệ.'
  if (draft.endDate && (!validDate(draft.endDate) || draft.endDate < draft.startDate)) errors.endDate = 'Ngày kết thúc phải hợp lệ và không trước ngày bắt đầu.'
  if (draft.note.trim().length > 500) errors.note = 'Ghi chú tối đa 500 ký tự.'
  return errors
}
export const residenceApi = {
  list: (page: number, filters: Record<string, string>, signal?: AbortSignal) => {
    const query = new URLSearchParams({ page: String(page), size: '10', sort: 'startDate,desc' })
    for (const [key, value] of Object.entries(filters)) if (value) query.set(key, value)
    return request<ResidencePage>(`/api/residence-records?${query}`, 'GET', undefined, signal)
  },
  create: (draft: ResidenceDraft) => request<Residence>('/api/residence-records', 'POST', { ...draft, endDate: draft.endDate || null, note: draft.note.trim() || null }),
  createGuest: (draft: GuestDraft) => request<Residence>('/api/residence-records/guests', 'POST', { ...draft, fullName: draft.fullName.trim(), identityNumber: draft.identityNumber.trim(), note: draft.note.trim() || null }),
  end: (record: Residence, endDate: string) => request<Residence>(`/api/residence-records/${record.id}/end`, 'POST', { endDate, version: record.version }),
  cancel: (record: Residence, reason: string) => request<Residence>(`/api/residence-records/${record.id}/cancel`, 'POST', { reason: reason.trim(), version: record.version }),
}
