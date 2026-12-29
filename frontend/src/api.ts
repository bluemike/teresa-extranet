// Kleine Fetch-Hilfe: Cookies der Sitzung, Pflicht-Header gegen CSRF, Fehlertext aus der Antwort.
export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message) }
}

export async function api<T = any>(pfad: string, opt: { method?: string; body?: unknown } = {}): Promise<T> {
  const res = await fetch(pfad, {
    method: opt.method ?? 'GET',
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json', 'X-Extranet': '1' },
    body: opt.body === undefined ? undefined : JSON.stringify(opt.body),
  })
  if (!res.ok) {
    let text = res.status === 401 ? 'Bitte anmelden.' : res.status === 403 ? 'Keine Berechtigung.' : 'Fehler ' + res.status
    try { const j = await res.json(); if (j.message) text = j.message; else if (j.detail) text = j.detail } catch { /* leer */ }
    if (res.status === 401 && !pfad.startsWith('/api/auth/')) window.location.href = '/login'
    throw new ApiError(res.status, text)
  }
  return res.json() as Promise<T>
}

export type Kunde = { id: string; name: string; kurz: string; rolle: string }
export type Ich = { id: string; name: string; email: string; typ: string; admin: boolean; kunden: Kunde[] }
export type Knoten = { id: string; parentId: string | null; position: number; titel: string; intern: boolean; vorlage: boolean }
export type Seite = {
  id: string; kundeId: string; parentId: string | null; titel: string; inhalt: any; intern: boolean; vorlage: boolean
  geaendert: string; geaendertVon: string; bearbeitbar: boolean
}

export const datumCH = (iso: string) => {
  if (!iso) return ''
  const [j, m, t] = iso.slice(0, 10).split('-')
  return `${t}.${m}.${j}`
}
export const zeitCH = (iso: string) => iso ? new Date(iso).toLocaleString('de-CH', { dateStyle: 'medium', timeStyle: 'short' }) : ''

/** Datei als Anhang einer Seite hochladen (multipart, mit Pflicht-Header). */
export async function hochladen(seiteId: string, datei: File): Promise<Anhang> {
  const fd = new FormData()
  fd.append('datei', datei)
  const res = await fetch(`/api/seiten/${seiteId}/anhaenge`, { method: 'POST', credentials: 'same-origin', headers: { 'X-Extranet': '1' }, body: fd })
  if (!res.ok) {
    let text = res.status === 413 ? 'Die Datei ist zu gross (höchstens 20 MB).' : 'Hochladen fehlgeschlagen (' + res.status + ').'
    try { const j = await res.json(); if (j.message) text = j.message } catch { /* leer */ }
    throw new ApiError(res.status, text)
  }
  return res.json()
}

export type Anhang = { id: string; name: string; typ: string; groesse: number; erstellt?: string; von?: string; bild: boolean; url?: string }
export const groesse = (b: number) => b < 1024 ? `${b} B` : b < 1024 * 1024 ? `${Math.round(b / 1024)} KB` : `${(b / 1024 / 1024).toFixed(1)} MB`
