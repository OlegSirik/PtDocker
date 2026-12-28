const RESERVED_ROOT_SEGMENTS = new Set(['forbidden', 'login', 'not-found']);

/** Tenant из первого сегмента текущего URL, если это не служебный путь. */
export function tenantFromLocation(pathname = window.location.pathname): string {
  const first = pathname.split('/').filter(Boolean)[0] || '';
  if (!first || RESERVED_ROOT_SEGMENTS.has(first)) {
    return '';
  }
  return first;
}

/** Tenant для маршрутов: сессия, иначе URL. Пустая строка даёт `//login` и ломает History.pushState. */
export function resolveTenantCode(...candidates: Array<string | null | undefined>): string {
  for (const candidate of candidates) {
    const value = (candidate || '').trim();
    if (value) {
      return value;
    }
  }
  return tenantFromLocation();
}
