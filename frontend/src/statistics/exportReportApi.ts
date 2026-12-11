export async function downloadExcel(path: string, fallbackName: string) {
  let response: Response
  try {
    response = await fetch(path, {
      method: 'GET',
      headers: { Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' },
      credentials: 'same-origin',
      signal: AbortSignal.timeout(30000),
    })
  } catch {
    throw new Error('Không thể kết nối máy chủ để xuất báo cáo.')
  }
  if (response.status === 401) {
    window.dispatchEvent(new Event('bluemoon:unauthenticated'))
  }
  if (!response.ok) {
    let message = 'Không thể xuất báo cáo Excel.'
    try {
      const value = await response.json() as { message?: string }
      if (value.message) message = value.message
    } catch {
      // Giữ thông báo mặc định nếu máy chủ không trả JSON.
    }
    throw new Error(message)
  }
  const blob = await response.blob()
  const disposition = response.headers.get('Content-Disposition') ?? ''
  const match = disposition.match(/filename="?([^";]+)"?/i)
  const filename = match?.[1] || fallbackName
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
