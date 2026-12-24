import { request } from '../api.ts'

export const feeActions = {
  edit: (id: number, body: { name: string; description: string | null; dueDate?: string; unitPrice?: string; feeTypeId?: number; month?: string }) => request(`/api/fees/${id}`, 'PUT', body),
  remove: (id: number) => request(`/api/fees/${id}`, 'DELETE'),
  publish: (id: number, rows: unknown) => request(`/api/fees/${id}/publish`, 'POST', rows),
  notices: <T>(id: number) => request<T>(`/api/fees/${id}/notices`),
}
