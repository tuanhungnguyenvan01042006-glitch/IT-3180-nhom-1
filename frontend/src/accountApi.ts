export type Account = { id: number; username: string; full_name: string; phone_number?: string | null; status: string; roles: string[] }
export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) { super(message); this.status = status }
}
export async function api<T>(path: string, method = 'GET', body?: unknown): Promise<T> {
  const headers: Record<string, string> = {}
  if (method !== 'GET') {
    const csrfResponse = await fetch('/api/auth/csrf')
    if (!csrfResponse.ok) throw new ApiError(csrfResponse.status, 'Không thể bắt đầu yêu cầu.')
    const csrf: { token: string; headerName: string } = await csrfResponse.json()
    headers[csrf.headerName] = csrf.token
    headers['Content-Type'] = 'application/json'
  }
  const response = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  if (!response.ok) throw new ApiError(response.status, response.status === 401 ? 'Số điện thoại hoặc mật khẩu không hợp lệ, hoặc tài khoản chưa được cấp quyền.' : response.status === 403 ? 'Bạn không có quyền thực hiện thao tác này.' : response.status === 409 ? 'Tên đăng nhập hoặc số điện thoại đã tồn tại.' : 'Không thể thực hiện yêu cầu. Vui lòng kiểm tra thông tin và thử lại.')
  if (response.status === 204 || response.headers.get('content-length') === '0') return undefined as T
  const text = await response.text()
  return text ? JSON.parse(text) as T : undefined as T
}
