import { request } from '../api.ts'
import type { ApartmentPage } from '../apartments/apartmentApi.ts'

export type Household = {
  id: string
  code: string
  apartmentId: string
  headResidentId: string | null
  status: 'DRAFT' | 'ACTIVE' | 'INACTIVE'
  startedOn: string | null
  endedOn: string | null
  note: string | null
  version: number
  apartmentCode?: string | null
  headName?: string | null
}
export type HouseholdPage = {
  items: Household[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}
export type Resident = {
  hasIdentityNumber?: boolean
  id: string
  householdId: string
  fullName: string
  dateOfBirth: string
  gender: 'MALE' | 'FEMALE' | 'OTHER' | 'UNSPECIFIED'
  relationship: 'HEAD' | 'SPOUSE' | 'CHILD' | 'PARENT' | 'SIBLING' | 'GRANDPARENT' | 'GRANDCHILD' | 'OTHER'
  status: 'ACTIVE' | 'INACTIVE'
  version: number
}
export type ResidentPage = {
  items: Resident[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}
export type HouseholdDraft = { apartmentId: string; note: string }
export type HouseholdFilters = { code: string; headName: string; apartmentCode: string; status: string }
export type ResidentDraft = {
  fullName: string
  dateOfBirth: string
  gender: Resident['gender']
  identityNumber: string
  relationship: Exclude<Resident['relationship'], 'HEAD'>
}

export function validateHouseholdDraft(draft: HouseholdDraft): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!draft.apartmentId) errors.apartmentId = 'Chọn căn hộ đang sử dụng.'
  if (draft.note.trim().length > 500) errors.note = 'Ghi chú không được quá 500 ký tự.'
  return errors
}

export function validateResidentDraft(draft: ResidentDraft): Record<string, string> {
  const errors: Record<string, string> = {}
  if (!draft.fullName.trim() || draft.fullName.trim().length > 120)
    errors.fullName = 'Họ tên phải từ 1 đến 120 ký tự.'
  const date = new Date(`${draft.dateOfBirth}T00:00:00`)
  const normalizedDate = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
  const now = new Date()
  const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
  if (!/^\d{4}-\d{2}-\d{2}$/.test(draft.dateOfBirth)
      || Number.isNaN(date.getTime()) || normalizedDate !== draft.dateOfBirth || draft.dateOfBirth > today)
    errors.dateOfBirth = 'Nhập ngày sinh hợp lệ, không ở tương lai.'
  if (draft.identityNumber.trim() && !/^\d{12}$/.test(draft.identityNumber.trim()))
    errors.identityNumber = 'CCCD phải gồm đúng 12 chữ số.'
  return errors
}

export const householdApi = {
  list: (page: number, signal?: AbortSignal, filters?: HouseholdFilters) => {
    const query = new URLSearchParams({ page: String(page), size: '10', sort: 'code,asc' })
    if (filters) for (const [key, value] of Object.entries(filters)) if (value.trim()) query.set(key, value.trim())
    return request<HouseholdPage>(`/api/households?${query}`, 'GET', undefined, signal)
  },
  apartments: async (signal?: AbortSignal) => {
    const first = await request<ApartmentPage>('/api/apartments?page=0&size=100&sort=code,asc', 'GET', undefined, signal)
    const items = [...first.items]
    for (let page = 1; page < first.totalPages; page++) {
      const next = await request<ApartmentPage>(`/api/apartments?page=${page}&size=100&sort=code,asc`, 'GET', undefined, signal)
      items.push(...next.items)
    }
    return { ...first, items }
  },
  get: (id: string, signal?: AbortSignal) =>
    request<Household>(`/api/households/${encodeURIComponent(id)}`, 'GET', undefined, signal),
  create: (draft: HouseholdDraft, head: ResidentDraft, startMonth: string) => request<Household>('/api/households', 'POST', {
    apartmentId: draft.apartmentId,
    startMonth,
    note: draft.note.trim() || null,
    head: { fullName: head.fullName.trim(), dateOfBirth: head.dateOfBirth, gender: head.gender, identityNumber: head.identityNumber.trim() || null },
  }),
  update: (household: Household, apartmentId: string, note: string) =>
    request<Household>(`/api/households/${encodeURIComponent(household.id)}`, 'PUT', {
      apartmentId,
      note: note.trim() || null,
      version: household.version,
    }),
  deactivate: (household: Household) =>
    request<void>(`/api/households/${encodeURIComponent(household.id)}?expectedVersion=${household.version}`, 'DELETE'),
  activate: (household: Household, headResidentId: string, startedOn: string) =>
    request<Household>(`/api/households/${encodeURIComponent(household.id)}/activate`, 'POST', {
      headResidentId,
      startedOn,
      version: household.version,
    }),
  residents: async (householdId: string, signal?: AbortSignal) => {
    const first = await request<ResidentPage>(
      `/api/residents?householdId=${encodeURIComponent(householdId)}&status=ACTIVE&page=0&size=100&sort=id,asc`,
      'GET', undefined, signal,
    )
    const items = [...first.items]
    for (let page = 1; page < first.totalPages; page++) {
      const next = await request<ResidentPage>(
        `/api/residents?householdId=${encodeURIComponent(householdId)}&status=ACTIVE&page=${page}&size=100&sort=id,asc`,
        'GET', undefined, signal,
      )
      items.push(...next.items)
    }
    return { ...first, items }
  },
  createResident: (householdId: string, draft: ResidentDraft) => request<Resident>(
    '/api/residents', 'POST', {
      householdId,
      fullName: draft.fullName.trim(),
      dateOfBirth: draft.dateOfBirth,
      gender: draft.gender,
      identityNumber: draft.identityNumber.trim() || null,
      relationship: draft.relationship,
    },
  ),
  residentPage: (householdId: string, page: number, status: string, signal?: AbortSignal) =>
    request<ResidentPage>(`/api/residents?${new URLSearchParams({ householdId, page: String(page), size: '10', sort: 'id,asc', ...(status ? { status } : {}) })}`, 'GET', undefined, signal),
  updateResident: (resident: Resident, draft: ResidentDraft, draftHousehold: boolean, replaceIdentity: boolean) =>
    request<Resident>(`/api/residents/${resident.id}`, 'PUT', {
      fullName: draft.fullName.trim(), dateOfBirth: draft.dateOfBirth, gender: draft.gender, version: resident.version,
      ...(draftHousehold ? { relationship: draft.relationship } : {}),
      ...(replaceIdentity ? { identityNumber: draft.identityNumber.trim() || null } : {}),
    }),
  deactivateResident: (resident: Resident) => request<void>(`/api/residents/${resident.id}?expectedVersion=${resident.version}`, 'DELETE'),
}
