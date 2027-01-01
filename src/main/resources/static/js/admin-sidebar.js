document.addEventListener('DOMContentLoaded', () => {
  const sidebar = document.querySelector('.admin-shell > .side');
  const toggle = sidebar?.querySelector('.side-toggle');
  if (!sidebar || !toggle) return;
  toggle.addEventListener('click', () => {
    const collapsed = sidebar.classList.toggle('is-collapsed');
    toggle.setAttribute('aria-expanded', String(!collapsed));
    toggle.setAttribute('aria-label', collapsed ? 'Expand sidebar' : 'Collapse sidebar');
  });
});
