import { useEffect, useId, useLayoutEffect, useRef, type ReactNode } from 'react'
import './workspace-dialog.css'

/** A single dialog for a list and its detail/edit steps. */
export default function WorkspaceDialog({ title, step = null, backLabel = 'Quay lại', busy, onBack, onClose, children, inline = false }: {
  title: string; step?: string | null; backLabel?: string; busy: boolean
  onBack?: () => void; onClose: () => void; children: ReactNode; inline?: boolean
}) {
  const ref = useRef<HTMLDialogElement>(null)
  const body = useRef<HTMLDivElement>(null)
  const heading = useRef<HTMLHeadingElement>(null)
  const scroll = useRef(0)
  const listOpener = useRef<HTMLElement | null>(null)
  const id = useId()
  useEffect(() => {
    if (inline) return
    const element = ref.current!
    const opener = document.activeElement instanceof HTMLElement ? document.activeElement : null
    element.showModal()
    heading.current?.focus()
    return () => { element.close(); if (opener?.isConnected) opener.focus() }
  }, [inline])
  useLayoutEffect(() => {
    if (body.current) body.current.scrollTop = step ? 0 : scroll.current
    if (!step && listOpener.current?.isConnected) listOpener.current.focus({ preventScroll: true })
    else heading.current?.focus({ preventScroll: true })
  }, [step])
  useEffect(() => {
    if (inline) return
    const element = ref.current!
    const cancel = (event: Event) => {
      event.preventDefault()
      event.stopPropagation()
      if (!busy) { if (step && onBack) onBack(); else onClose() }
    }
    element.addEventListener('cancel', cancel)
    return () => element.removeEventListener('cancel', cancel)
  }, [busy, step, onBack, onClose, inline])
  if (inline) return <section aria-label={title}>
    {step && onBack && <div className="workspace-dialog-back"><button type="button" className="secondary-button" disabled={busy} onClick={onBack}>← {backLabel}</button></div>}
    <div ref={body}>{children}</div>
  </section>
  return <dialog ref={ref} className="workspace-dialog" aria-labelledby={id}
    onKeyDown={event => {
      // Handle each step before the browser's close request, including repeated Escape presses.
      if (event.key === 'Escape') {
        event.preventDefault(); event.stopPropagation()
        if (!busy && !event.repeat) { if (step && onBack) onBack(); else onClose() }
      }
    }}
    onClickCapture={event => {
      if (!step) { scroll.current = body.current?.scrollTop ?? 0; listOpener.current = event.target instanceof Element ? event.target.closest('button') : null }
    }}>
    <header className="workspace-dialog-header"><h2 ref={heading} id={id} tabIndex={-1}>{title}</h2>
      <button type="button" className="secondary-button" aria-label="Đóng hộp thoại" disabled={busy} onClick={onClose}>×</button></header>
    {step && onBack && <div className="workspace-dialog-back"><button type="button" className="secondary-button" disabled={busy} onClick={onBack}>← {backLabel}</button></div>}
    <div className="workspace-dialog-body" ref={body}>{children}</div>
  </dialog>
}
