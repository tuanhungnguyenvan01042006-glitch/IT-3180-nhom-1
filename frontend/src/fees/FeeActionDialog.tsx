import { useEffect, useId, useRef, type ReactNode } from 'react'

export default function FeeActionDialog({ title, busy, onClose, children }: {
  title: string; busy: boolean; onClose: () => void; children: ReactNode
}) {
  const ref = useRef<HTMLDialogElement>(null)
  const titleId = useId()
  useEffect(() => {
    const dialog = ref.current!
    const opener = document.activeElement instanceof HTMLElement ? document.activeElement : null
    dialog.showModal()
    // Destructive confirmations start on Cancel; editing starts in the field.
    const target = dialog.querySelector<HTMLElement>('input') ?? dialog.querySelector<HTMLElement>('[data-cancel]')
    target?.focus()
    return () => { dialog.close(); if (opener?.isConnected) opener.focus() }
  }, [])
  return <dialog ref={ref} className="fee-dialog fee-action-dialog" aria-labelledby={titleId}
    onCancel={event => { event.preventDefault(); if (!busy) onClose() }}>
    <div className="fee-dialog-heading"><h2 id={titleId}>{title}</h2><button type="button"
      className="secondary-button fee-close-button" aria-label="Đóng hộp thoại" disabled={busy} onClick={onClose}>×</button></div>
    {children}
  </dialog>
}
