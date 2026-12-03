(() => {
  const sidebar = document.querySelector('.admin-sidebar')
  const toggle = document.querySelector('.sidebar-toggle')
  const overlay = document.querySelector('.sidebar-overlay')
  const content = document.querySelector('.admin-main')
  const topbar = document.querySelector('.admin-topbar')
  let previousFocus
  function closeMenu(restore = true) {
    document.body.classList.remove('admin-menu-open')
    toggle?.setAttribute('aria-expanded', 'false')
    overlay.hidden = true
    content?.removeAttribute('inert')
    topbar?.removeAttribute('inert')
    sidebar?.removeAttribute('role')
    sidebar?.removeAttribute('aria-modal')
    if (restore) previousFocus?.focus()
  }
  toggle?.addEventListener('click', () => {
    previousFocus = document.activeElement
    document.body.classList.add('admin-menu-open')
    toggle.setAttribute('aria-expanded', 'true')
    overlay.hidden = false
    content?.setAttribute('inert', '')
    topbar?.setAttribute('inert', '')
    sidebar?.setAttribute('role', 'dialog')
    sidebar?.setAttribute('aria-modal', 'true')
    sidebar?.querySelector('.sidebar-close')?.focus()
  })
  document.querySelector('.sidebar-close')?.addEventListener('click', () => closeMenu())
  overlay?.addEventListener('click', () => closeMenu())
  document.addEventListener('keydown', event => {
    if (!document.body.classList.contains('admin-menu-open')) return
    if (event.key === 'Escape') { event.preventDefault(); closeMenu(); return }
    if (event.key === 'Tab') {
      const focusable = [...sidebar.querySelectorAll('a[href],button,input:not([type=hidden])')].filter(item => item.getClientRects().length)
      const first = focusable[0], last = focusable.at(-1)
      if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last?.focus() }
      else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first?.focus() }
    }
  })
  matchMedia('(min-width: 1024px)').addEventListener('change', event => { if (event.matches) closeMenu(false) })
  const calendar = document.querySelector('.admin-calendar')
  if (!calendar) return
  const [year,month,day] = calendar.dataset.today.split('-').map(Number)
  const today = new Date(year,month-1,day,12)
  const displayed = new Date(year,month-1,1,12)
  function renderCalendar() {
    calendar.querySelector('.calendar-title').textContent = new Intl.DateTimeFormat('es-PE', {month:'long',year:'numeric'}).format(displayed)
    const grid = calendar.querySelector('.calendar-days')
    grid.replaceChildren()
    const offset = (displayed.getDay()+6)%7
    const days = new Date(displayed.getFullYear(),displayed.getMonth()+1,0).getDate()
    for (let i=0;i<offset;i++) { const blank=document.createElement('span'); blank.setAttribute('aria-hidden','true'); grid.append(blank) }
    for (let number=1;number<=days;number++) {
      const date = new Date(displayed.getFullYear(),displayed.getMonth(),number,12)
      const iso = `${date.getFullYear()}-${String(date.getMonth()+1).padStart(2,'0')}-${String(number).padStart(2,'0')}`
      const link = document.createElement('a')
      link.textContent = number
      link.href = `/admin/orders?date=${iso}`
      link.setAttribute('aria-label', `Ver pedidos del ${new Intl.DateTimeFormat('es-PE',{dateStyle:'long'}).format(date)}`)
      if (date.getTime() === today.getTime()) { link.className='calendar-today'; link.setAttribute('aria-current','date') }
      grid.append(link)
    }
  }
  calendar.querySelector('.calendar-previous').addEventListener('click',()=>{displayed.setMonth(displayed.getMonth()-1);renderCalendar()})
  calendar.querySelector('.calendar-next').addEventListener('click',()=>{displayed.setMonth(displayed.getMonth()+1);renderCalendar()})
  renderCalendar()
})()
