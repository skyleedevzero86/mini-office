import { useCallback, useEffect, useRef, useState, type HTMLAttributes, type ReactNode, type RefObject } from 'react'

type CarouselProps = HTMLAttributes<HTMLDivElement> & {
  children: ReactNode
  trackRef?: RefObject<HTMLDivElement | null>
}

export function Carousel({ children, className, trackRef, ...rest }: CarouselProps) {
  const ownRef = useRef<HTMLDivElement>(null)
  const ref = trackRef ?? ownRef
  const [edge, setEdge] = useState({ start: true, end: true })

  const update = useCallback(() => {
    const el = ref.current
    if (!el) return
    setEdge({ start: el.scrollLeft <= 4, end: el.scrollLeft + el.clientWidth >= el.scrollWidth - 4 })
  }, [ref])

  useEffect(() => {
    const el = ref.current
    if (!el) return
    update()
    const observer = new ResizeObserver(update)
    observer.observe(el)
    Array.from(el.children).forEach((child) => observer.observe(child))
    el.addEventListener('scroll', update, { passive: true })
    return () => {
      observer.disconnect()
      el.removeEventListener('scroll', update)
    }
  }, [ref, update, children])

  const move = (direction: 1 | -1) => {
    const el = ref.current
    if (el) el.scrollBy({ left: direction * el.clientWidth * 0.85, behavior: 'smooth' })
  }

  return (
    <div className="carousel">
      <div ref={ref} className={`${className ?? ''} carousel-track`} {...rest}>{children}</div>
      {!edge.start && <button type="button" className="carousel-btn prev" onClick={() => move(-1)} aria-label="앞으로 넘기기">‹</button>}
      {!edge.end && <button type="button" className="carousel-btn next" onClick={() => move(1)} aria-label="뒤로 넘기기">›</button>}
    </div>
  )
}
