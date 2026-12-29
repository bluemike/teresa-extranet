import { FormEvent, useEffect, useState } from 'react'
import { api, datumCH, zeitCH } from '../api'
import { Kopfleiste } from './AppRahmen'

type KundeA = { id: string; name: string; kurz: string; entraTenantId: string; entraDomains: string; lokaleKontenErlaubt: boolean; personen: number }
type Person = { id: string; name: string; email: string; typ: string; rolle: string; anmeldung: string; status: string; zugangBis: string; letzteAnmeldung: string; zuteilungen?: { kundeId: string; rolle: string }[] }

const ROLLE: Record<string, string> = { ADMIN: 'Admin', EDITOR: 'Bearbeiten', LESER: 'Lesen', '': 'kein Zugang' }
const STATUS_FARBE: Record<string, [string, string]> = { AKTIV: ['var(--sage-2)', '#2F4023'], EINGELADEN: ['var(--blau-bg)', 'var(--blau)'], BEFRISTET: ['var(--orange-bg)', 'var(--orange)'], ABGELAUFEN: ['var(--grau-bg)', 'var(--grau)'], GESPERRT: ['var(--rot-bg)', 'var(--rot)'] }

export default function Verwaltung() {
  const [kunden, setKunden] = useState<KundeA[]>([])
  const [wahl, setWahl] = useState<string>('AYANTA')
  const [neuerKunde, setNeuerKunde] = useState(false)
  const laden = () => api<KundeA[]>('/api/admin/kunden').then(setKunden)
  useEffect(() => { document.title = 'Verwaltung · TERESA Extranet'; laden() }, [])
  return (
    <>
      <Kopfleiste />
      <div className="verwaltung">
        <nav aria-label="Bereiche">
          <button className={wahl === 'AYANTA' ? 'an' : ''} onClick={() => setWahl('AYANTA')}>Ayanta<small>Mitarbeitende und Zuteilungen</small></button>
          <div className="hinweis" style={{ padding: '12px 12px 4px', fontWeight: 600 }}>KUNDEN</div>
          {kunden.map(k => <button key={k.id} className={wahl === k.id ? 'an' : ''} onClick={() => setWahl(k.id)}>{k.name}<small>{k.entraTenantId ? 'Entra ID verbunden' : 'Lokale Konten'} · {k.personen} {k.personen === 1 ? 'Person' : 'Personen'}</small></button>)}
          <button className={wahl === 'NEU' ? 'an' : ''} onClick={() => setWahl('NEU')}>+ Kunde anlegen</button>
        </nav>
        <div className="seite-breit" style={{ flex: 1, margin: 0 }}>
          {wahl === 'AYANTA' && <Ayanta kunden={kunden} />}
          {wahl === 'NEU' && <KundeForm onGespeichert={id => { laden(); setWahl(id); setNeuerKunde(true) }} />}
          {neuerKunde && wahl !== 'NEU' && wahl !== 'AYANTA' && <div className="callout entscheid" style={{ alignItems: 'center' }}><span className="symbol">✓</span><div style={{ flex: 1 }}>Kunde angelegt. Sein Projekt steht jetzt für Seiten bereit.</div><a className="btn klein" href={`/k/${wahl}`}>Zum Projekt</a></div>}
          {kunden.filter(k => k.id === wahl).map(k => <KundeAnsicht key={k.id} kunde={k} onGeaendert={laden} />)}
        </div>
      </div>
    </>
  )
}

function Status({ s }: { s: string }) {
  const [bg, fg] = STATUS_FARBE[s] ?? STATUS_FARBE.AKTIV
  return <span className="chip" style={{ background: bg, color: fg }}>{s.charAt(0) + s.slice(1).toLowerCase()}</span>
}

function Ayanta({ kunden }: { kunden: KundeA[] }) {
  const [liste, setListe] = useState<Person[]>([])
  const [einladen, setEinladen] = useState(false)
  const laden = () => api<Person[]>('/api/admin/ayanta').then(setListe)
  useEffect(() => { laden() }, [])
  async function zuteilen(p: Person, kundeId: string, rolle: string) {
    try { await api(`/api/admin/personen/${p.id}/zuteilung`, { method: 'PUT', body: { kundeId, rolle } }); laden() } catch (e: any) { alert(e.message) }
  }
  async function rolle(p: Person, r: string) { try { await api(`/api/admin/personen/${p.id}`, { method: 'PUT', body: { rolle: r } }); laden() } catch (e: any) { alert(e.message) } }
  return (
    <>
      <div style={{ display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
        <div><h1 style={{ margin: 0 }}>Ayanta</h1><p className="hinweis" style={{ margin: '4px 0 0' }}>Mitarbeitende melden sich mit dem Ayanta-Microsoft-Konto an. Admins sehen alle Projekte, andere nur zugeteilte.</p></div>
        <button className="btn primaer" style={{ marginLeft: 'auto' }} onClick={() => setEinladen(true)}>+ Person einladen</button>
      </div>
      <div className="tabelle-box"><table className="tabelle">
        <thead><tr><th>Person</th><th>Grundrolle</th>{kunden.map(k => <th key={k.id}>{k.kurz}</th>)}<th>Status</th><th>Letzte Anmeldung</th></tr></thead>
        <tbody>{liste.map(p => (
          <tr key={p.id}>
            <td><b>{p.name}</b><div className="hinweis">{p.email} · {p.anmeldung === 'ENTRA' ? 'Entra ID' : 'Lokal'}</div></td>
            <td><select aria-label={`Grundrolle ${p.name}`} value={p.rolle === 'ADMIN' ? 'ADMIN' : 'EDITOR'} onChange={e => rolle(p, e.target.value)}><option value="ADMIN">Admin</option><option value="EDITOR">Mitarbeitende</option></select></td>
            {kunden.map(k => {
              const z = p.zuteilungen?.find(x => x.kundeId === k.id)?.rolle ?? ''
              return <td key={k.id}>{p.rolle === 'ADMIN' ? <span className="hinweis">alle</span> :
                <select aria-label={`${p.name} bei ${k.name}`} value={z} onChange={e => zuteilen(p, k.id, e.target.value)}>
                  <option value="">kein Zugang</option><option value="EDITOR">Bearbeiten</option><option value="LESER">Lesen</option></select>}</td>
            })}
            <td><Status s={p.status} /></td><td className="hinweis">{zeitCH(p.letzteAnmeldung)}</td>
          </tr>))}</tbody>
      </table></div>
      {einladen && <Einladen typ="AYANTA" onClose={() => { setEinladen(false); laden() }} />}
    </>
  )
}

function KundeAnsicht({ kunde, onGeaendert }: { kunde: KundeA; onGeaendert: () => void }) {
  const [reiter, setReiter] = useState<'PERSONEN' | 'ANMELDUNG' | 'PROTOKOLL'>('PERSONEN')
  const [personen, setPersonen] = useState<Person[]>([])
  const [protokoll, setProtokoll] = useState<{ zeit: string; person: string; aktion: string; detail: string }[]>([])
  const [einladen, setEinladen] = useState(false)
  const laden = () => api<Person[]>(`/api/admin/kunden/${kunde.id}/personen`).then(setPersonen)
  useEffect(() => { laden(); setReiter('PERSONEN') }, [kunde.id])
  useEffect(() => { if (reiter === 'PROTOKOLL') api(`/api/admin/kunden/${kunde.id}/protokoll`).then(setProtokoll) }, [reiter, kunde.id])
  async function aendern(p: Person, body: any) { try { await api(`/api/admin/personen/${p.id}`, { method: 'PUT', body }); laden() } catch (e: any) { alert(e.message) } }
  const kundenPersonen = personen.filter(p => p.typ !== 'AYANTA')
  return (
    <>
      <div style={{ display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
        <div><h1 style={{ margin: 0 }}>{kunde.name}</h1><p className="hinweis" style={{ margin: '4px 0 0' }}>{kunde.entraTenantId ? `Entra ID verbunden (${kunde.entraDomains}). Personen dieser Domain brauchen keine Einladung.` : 'Ohne Entra ID: Personen werden eingeladen und melden sich mit Passwort und Authenticator-App an.'}</p></div>
        <button className="btn primaer" style={{ marginLeft: 'auto' }} onClick={() => setEinladen(true)}>+ Person einladen</button>
      </div>
      <div className="reiter" role="tablist">
        {(['PERSONEN', 'ANMELDUNG', 'PROTOKOLL'] as const).map(r => <button key={r} role="tab" aria-selected={reiter === r} className={reiter === r ? 'an' : ''} onClick={() => setReiter(r)}>{{ PERSONEN: 'Personen', ANMELDUNG: 'Anmeldung', PROTOKOLL: 'Protokoll' }[r]}</button>)}
      </div>
      {reiter === 'PERSONEN' && <div className="tabelle-box"><table className="tabelle">
        <thead><tr><th>Person</th><th>Art</th><th>Anmeldung</th><th>Rolle</th><th>Status</th><th>Letzte Anmeldung</th><th></th></tr></thead>
        <tbody>{kundenPersonen.map(p => (
          <tr key={p.id}>
            <td><b>{p.name}</b><div className="hinweis">{p.email}</div></td>
            <td>{p.typ === 'DRITTE' ? <>Dritte{p.zugangBis && <div className="hinweis">bis {datumCH(p.zugangBis)}</div>}</> : 'Kunde'}</td>
            <td>{p.anmeldung === 'ENTRA' ? 'Entra ID' : 'Passwort + App'}</td>
            <td>{p.anmeldung === 'ENTRA' ? <span title="Wird über die App-Rolle im Entra ID des Kunden gesteuert">{ROLLE[p.rolle]} <span className="hinweis">(Entra)</span></span> :
              <select aria-label={`Rolle ${p.name}`} value={p.rolle} onChange={e => aendern(p, { rolle: e.target.value })}><option value="EDITOR">Bearbeiten</option><option value="LESER">Lesen</option></select>}</td>
            <td><Status s={p.status} /></td>
            <td className="hinweis">{zeitCH(p.letzteAnmeldung)}</td>
            <td><button className="btn klein" onClick={() => aendern(p, { gesperrt: p.status !== 'GESPERRT' })}>{p.status === 'GESPERRT' ? 'Entsperren' : 'Sperren'}</button></td>
          </tr>))}
          {kundenPersonen.length === 0 && <tr><td colSpan={7} className="hinweis">Noch keine Personen.</td></tr>}
        </tbody></table></div>}
      {reiter === 'ANMELDUNG' && <KundeForm kunde={kunde} onGespeichert={() => onGeaendert()} />}
      {reiter === 'PROTOKOLL' && <div className="tabelle-box"><table className="tabelle">
        <thead><tr><th>Zeit</th><th>Person</th><th>Aktion</th><th>Detail</th></tr></thead>
        <tbody>{protokoll.map((p, i) => <tr key={i}><td className="hinweis">{zeitCH(p.zeit)}</td><td>{p.person}</td><td>{p.aktion}</td><td>{p.detail}</td></tr>)}</tbody>
      </table></div>}
      {einladen && <Einladen typ="KUNDE" kunde={kunde} onClose={() => { setEinladen(false); laden(); onGeaendert() }} />}
    </>
  )
}

function KundeForm({ kunde, onGespeichert }: { kunde?: KundeA; onGespeichert: (id: string) => void }) {
  const [f, setF] = useState({ name: kunde?.name ?? '', kurz: kunde?.kurz ?? '', entraTenantId: kunde?.entraTenantId ?? '', entraDomains: kunde?.entraDomains ?? '', lokaleKontenErlaubt: kunde?.lokaleKontenErlaubt ?? true })
  const [meldung, setMeldung] = useState(''); const [fehler, setFehler] = useState('')
  async function speichern(e: FormEvent) {
    e.preventDefault(); setFehler(''); setMeldung('')
    try {
      if (kunde) { await api(`/api/admin/kunden/${kunde.id}`, { method: 'PUT', body: f }); setMeldung('Gespeichert.'); onGespeichert(kunde.id) }
      else { const r = await api('/api/admin/kunden', { method: 'POST', body: f }); onGespeichert(r.id) }
    } catch (err: any) { setFehler(err.message) }
  }
  return (
    <form className="kachel" onSubmit={speichern} style={{ maxWidth: 720 }}>
      <h2 style={{ margin: 0 }}>{kunde ? 'Anmeldung und Stammdaten' : 'Neuer Kunde'}</h2>
      {fehler && <div className="fehler">{fehler}</div>}
      {meldung && <div className="callout entscheid"><span className="symbol">✓</span><div>{meldung}</div></div>}
      <div className="raster2">
        <div className="feld"><label htmlFor="k-n">Name</label><input id="k-n" required value={f.name} onChange={e => setF({ ...f, name: e.target.value })} /></div>
        <div className="feld"><label htmlFor="k-k">Kürzel</label><input id="k-k" required value={f.kurz} onChange={e => setF({ ...f, kurz: e.target.value })} /></div>
      </div>
      <div className="feld"><label htmlFor="k-t">Entra-Tenant-ID des Kunden (leer = ohne Entra)</label><input id="k-t" value={f.entraTenantId} onChange={e => setF({ ...f, entraTenantId: e.target.value })} placeholder="00000000-0000-0000-0000-000000000000" /></div>
      <div className="feld"><label htmlFor="k-d">E-Mail-Domains (mit Komma getrennt)</label><input id="k-d" value={f.entraDomains} onChange={e => setF({ ...f, entraDomains: e.target.value })} placeholder="kunde.ch" /></div>
      <label className="check"><input type="checkbox" checked={f.lokaleKontenErlaubt} onChange={e => setF({ ...f, lokaleKontenErlaubt: e.target.checked })} /><span>Lokale Konten erlauben (z.B. für externe Dritte ohne Entra)</span></label>
      <p className="hinweis" style={{ margin: 0 }}>Für Entra: Die IT des Kunden erteilt einmal die Admin-Zustimmung für die App «TERESA Extranet» und weist Personen die App-Rollen «Extranet.Editor» oder «Extranet.Leser» zu.</p>
      <div><button className="btn primaer">{kunde ? 'Speichern' : 'Kunde anlegen'}</button></div>
    </form>
  )
}

function Einladen({ typ, kunde, onClose }: { typ: 'AYANTA' | 'KUNDE'; kunde?: KundeA; onClose: () => void }) {
  const [f, setF] = useState({ name: '', email: '', typ: typ as string, rolle: typ === 'AYANTA' ? 'EDITOR' : 'EDITOR', zugangBis: '' })
  const [link, setLink] = useState(''); const [fehler, setFehler] = useState(''); const [perMail, setPerMail] = useState(false)
  async function senden(e: FormEvent) {
    e.preventDefault(); setFehler('')
    try {
      const r = await api('/api/admin/einladungen', { method: 'POST', body: { ...f, kundeId: kunde?.id, zugangBis: f.zugangBis || null } })
      setLink(r.link.startsWith('http') ? r.link : window.location.origin + r.link); setPerMail(!!r.mailVersendet)
    } catch (err: any) { setFehler(err.message) }
  }
  return (
    <div className="schleier" onClick={e => { if (e.target === e.currentTarget) onClose() }}>
      <form className="dialog" role="dialog" aria-modal="true" aria-labelledby="ei-t" onSubmit={senden}>
        <h2 id="ei-t">Person einladen{kunde && ` · ${kunde.name}`}</h2>
        {fehler && <div className="fehler">{fehler}</div>}
        {link ? <>
          <div className="callout entscheid"><span className="symbol">✓</span><div>{perMail ? `Einladung per E-Mail an ${f.email} verschickt. Der Link gilt 7 Tage, hier zur Sicherheit auch zum Kopieren.` : 'Einladung erstellt. Der E-Mail-Versand ist nicht eingerichtet: Senden Sie diesen Link selbst. Er ist 7 Tage gültig.'}</div></div>
          <input readOnly value={link} onFocus={e => e.target.select()} style={{ height: 44, border: '1px solid #C9D1BE', borderRadius: 8, padding: '0 12px' }} />
          <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end' }}><button type="button" className="btn" onClick={() => navigator.clipboard.writeText(link)}>Link kopieren</button><button type="button" className="btn primaer" onClick={onClose}>Fertig</button></div>
        </> : <>
          <div className="raster2">
            <div className="feld"><label htmlFor="ei-n">Name</label><input id="ei-n" required autoFocus value={f.name} onChange={e => setF({ ...f, name: e.target.value })} /></div>
            <div className="feld"><label htmlFor="ei-e">E-Mail</label><input id="ei-e" type="email" required value={f.email} onChange={e => setF({ ...f, email: e.target.value })} /></div>
          </div>
          {typ === 'KUNDE' && <div className="feld"><label htmlFor="ei-a">Art</label><select id="ei-a" value={f.typ} onChange={e => setF({ ...f, typ: e.target.value })}><option value="KUNDE">Person des Kunden</option><option value="DRITTE">Externe Dritte (befristet)</option></select></div>}
          <div className="feld"><label htmlFor="ei-r">Rolle</label><select id="ei-r" value={f.rolle} onChange={e => setF({ ...f, rolle: e.target.value })}>
            {typ === 'AYANTA' && <option value="ADMIN">Admin (alle Projekte)</option>}<option value="EDITOR">Bearbeiten</option><option value="LESER">Lesen</option></select></div>
          {f.typ === 'DRITTE' && <div className="feld"><label htmlFor="ei-b">Zugang bis</label><input id="ei-b" type="date" required value={f.zugangBis} onChange={e => setF({ ...f, zugangBis: e.target.value })} /></div>}
          {kunde?.entraTenantId && <p className="hinweis" style={{ margin: 0 }}>Personen mit {kunde.entraDomains} brauchen keine Einladung: Sie melden sich direkt mit Entra ID an.</p>}
          <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end' }}><button type="button" className="btn" onClick={onClose}>Abbrechen</button><button className="btn primaer">Einladung erstellen</button></div>
        </>}
      </form>
    </div>
  )
}
