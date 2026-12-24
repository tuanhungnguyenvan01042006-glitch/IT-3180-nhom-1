import { request } from '../api'

export type UtilityType = 'ELECTRICITY' | 'WATER' | 'INTERNET'
export const utilityLabels: Record<UtilityType, string> = { ELECTRICITY: 'Điện', WATER: 'Nước', INTERNET: 'Internet' }
export type UtilityInvoice = { id: number; type: UtilityType; month: string; reference: string; issuedOn: string; dueOn: string; total: string; note: string | null; feeId: number | null }
export type UtilityDraft = { type: UtilityType; month: string; issuedOn: string; dueOn: string; note: string; lines?: UtilityLine[] }
export type UtilityLine = { householdId: number; amount: string }
export type UtilityPreview = { lines: UtilityLine[]; allocated: string; token: string }
export type UtilityDetail = { id: number; service_type: UtilityType; period_month: string; reference_code: string; issued_on: string; due_on: string; total_amount: string; note: string | null; fee_id: number | null; draftVersion: string | null; lines: { household_id: number; code: string; amount: string; effective_amount: string }[]; adjustments: { id: number; old_amount: string; new_amount: string; reason: string }[] }

export const utilityApi = {
  list: () => request<UtilityInvoice[]>('/api/utilities'),
  detail: (id: number) => request<UtilityDetail>(`/api/utilities/${id}`),
  create: (draft: UtilityDraft) => request<{ id: number }>('/api/utilities', 'POST', draft),
  edit: (id: number, draft: UtilityDraft) => request(`/api/utilities/${id}`, 'PUT', draft),
  remove: (id: number) => request(`/api/utilities/${id}`, 'DELETE'),
  issue: (id: number, draftVersion: string) => request(`/api/utilities/${id}/issue`, 'POST', { draftVersion }),
  allocations: (id: number, lines: UtilityLine[]) => request(`/api/utilities/${id}/allocations`, 'PUT', lines),
  preview: (id: number, lines: UtilityLine[]) => request<UtilityPreview>(`/api/utilities/${id}/preview`, 'POST', lines),
  publish: (id: number, lines: UtilityLine[], token: string) => request(`/api/utilities/${id}/publish`, 'POST', lines, undefined, { 'X-Utility-Preview': token }),
  adjust: (id: number, household: number, amount: string, reason: string) => request(`/api/utilities/${id}/households/${household}/adjust`, 'POST', { amount, reason }),
}
