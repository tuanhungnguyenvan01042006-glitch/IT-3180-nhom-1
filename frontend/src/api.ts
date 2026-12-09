export type FieldError = { field: string; code: string; message: string }
export class ApiError extends Error {
  status: number
  code: string
  fields: FieldError[]
  constructor(status: number, code: string, message: string, fields: FieldError[] = []) {
    super(message)
    this.status = status
    this.code = code
    this.fields = fields
  }
}

export async function request<T>(path: string, method = 'GET', body?: unknown, signal?: AbortSignal, extraHeaders?: Record<string, string>): Promise<T> {
  const headers: Record<string, string> = { ...extraHeaders, Accept: 'application/json' }
  if (!['GET', 'HEAD'].includes(method)) {
    const csrf = await request<{ token: string; headerName: string }>('/api/auth/csrf')
    if (typeof csrf.token !== 'string' || typeof csrf.headerName !== 'string') {
      throw new ApiError(503, 'UNAVAILABLE', 'Không thể xác thực yêu cầu. Vui lòng thử lại.')
    }
    headers[csrf.headerName] = csrf.token
    headers['Content-Type'] = 'application/json'
  }
  let response: Response
  try {
    response = await fetch(path, {
      method, headers, credentials: 'same-origin', signal: signal ? AbortSignal.any([signal, AbortSignal.timeout(15000)]) : AbortSignal.timeout(15000),
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, 'NETWORK_ERROR', 'Không thể kết nối máy chủ. Vui lòng thử lại.')
  }
  const text = await response.text()
  let value: unknown
  try { value = text ? JSON.parse(text) : undefined } catch { value = undefined }
  if (!response.ok) {
    if (response.status === 401 && path !== '/api/auth/login' && typeof window !== 'undefined') {
      window.dispatchEvent(new Event('bluemoon:unauthenticated'))
    }
    const error = value as { code?: string; message?: string; fieldErrors?: FieldError[] } | undefined
    const fallback = response.status === 401 ? 'Phiên đăng nhập đã hết hoặc bạn chưa đăng nhập.'
      : response.status === 403 ? 'Bạn không có quyền thực hiện thao tác này.'
        : response.status === 409 ? 'Dữ liệu đã thay đổi hoặc mã căn hộ đã tồn tại.'
          : 'Không thể thực hiện yêu cầu. Vui lòng thử lại.'
    throw new ApiError(response.status, typeof error?.code === 'string' ? error.code : 'REQUEST_FAILED',
      typeof error?.message === 'string' ? error.message : fallback,
      Array.isArray(error?.fieldErrors) ? error.fieldErrors : [])
  }
  if (text && value === undefined) throw new ApiError(503, 'INVALID_RESPONSE', 'Máy chủ trả dữ liệu không hợp lệ.')
  return value as T
}
