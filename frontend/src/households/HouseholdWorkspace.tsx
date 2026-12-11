import { useEffect, useLayoutEffect, useId, useRef, type ReactNode } from 'react'

export default function HouseholdWorkspace({ title, step, busy, onBack, onClose, children }: {
  title: string; step: string | null; busy: boolean; onBack: () => void; onClose: () => void; children: ReactNode
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  const body = useRef<HTMLDivElement>(null)
  const heading = useRef<HTMLHeadingElement>(null)
  const scroll = useRef(0)
  const stepOpener = useRef<HTMLElement | null>(null)
  const titleId = useId()
  useEffect(() => {
    const opener = document.activeElement instanceof HTMLElement ? document.activeElement : null
    const element = dialog.current!
    element.showModal()
    heading.current?.focus()
    return () => { element.close(); if (opener?.isConnected) opener.focus() }
  }, [])
  useLayoutEffect(() => {
    if (!body.current) return
    body.current.scrollTop = step ? 0 : scroll.current
    if (step) {
      const target = body.current.querySelector<HTMLElement>('[data-workspace-step] [data-cancel]') ?? body.current.querySelector<HTMLElement>('[data-workspace-step] input, [data-workspace-step] textarea')
      target?.focus({ preventScroll: true })
    } else stepOpener.current?.focus({ preventScroll: true })
  }, [step])
  return <dialog ref={dialog} className="household-workspace" aria-labelledby={titleId}
    onClickCapture={event => {
      if (!step) { scroll.current = body.current?.scrollTop ?? 0; stepOpener.current = event.target instanceof Element ? event.target.closest('button') : null }
    }} onCancel={event => { event.preventDefault(); if (!busy) { if (step) onBack(); else onClose() } }}>
    <header className="household-workspace-header"><h2 ref={heading} tabIndex={-1} id={titleId}>{title}</h2>
      <button type="button" aria-label="Đóng chi tiết hộ" disabled={busy} onClick={onClose}>×</button></header>
    {step && <div className="household-step-heading"><button type="button" disabled={busy} onClick={onBack}>← Quay lại thông tin hộ</button><h3>{step}</h3></div>}
    <div className="household-workspace-body" ref={body}>
      {children}
    </div>
  </dialog>
}
