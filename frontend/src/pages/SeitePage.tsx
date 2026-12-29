import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, Anhang, groesse, hochladen, Seite, zeitCH } from '../api'
import type { Editor as TEditor } from '@tiptap/react'
import Editor from '../editor/Editor'
import Kopieren from '../components/Kopieren'
import type { BaumDaten } from './Projekt'
import { useIch } from './AppRahmen'

type Version = { id: string; titel: string; erstellt: string; autor: string }

export default function SeitePage({ baum, onBaumGeaendert, onNeu }: { baum: BaumDaten | null; onBaumGeaendert: () => void; onNeu: (p: string) => void }) {
  const { kundeId, seiteId } = useParams()
  const ich = useIch()
  const nav = useNavigate()
  const [seite, setSeite] = useState<Seite | null>(null)
  const [fehler, setFehler] = useState('')
  const [titel, setTitel] = useState('')
  const [stand, setStand] = useState<'GESPEICHERT' | 'AENDERUNG' | 'SPEICHERT' | 'FEHLER'>('GESPEICHERT')
  const [personen, setPersonen] = useState<{ id: string; name: string }[]>([])
  const [rand, setRand] = useState<'' | 'VERSIONEN'>('')
  const [versionen, setVersionen] = useState<Version[]>([])
  const [vorschau, setVorschau] = useState<{ id: string; titel: string; inhalt: any } | null>(null)
  const [kopie, setKopie] = useState(false)
  const [beob, setBeob] = useState<{ beobachtet: boolean; mitUnterseiten: boolean; geerbtVon: string } | null>(null)
  const [anhaenge, setAnhaenge] = useState<Anhang[]>([])
  const [laedtHoch, setLaedtHoch] = useState('')
  const [zielAnhang, setZielAnhang] = useState(false)
  const editorRef = useRef<TEditor | null>(null)
  const offen = useRef<{ titel: string; inhalt: any } | null>(null)
  const timer = useRef<number | undefined>(undefined)

  useEffect(() => {
    setSeite(null); setFehler(''); setRand(''); setVorschau(null)
    api<Seite>(`/api/seiten/${seiteId}`).then(s => { setSeite(s); setTitel(s.titel); setStand('GESPEICHERT'); document.title = s.titel + ' · TERESA Extranet' })
      .catch(e => setFehler(e.message))
    return () => { speichernJetzt() }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [seiteId])
  useEffect(() => { api(`/api/kunden/${kundeId}/personen`).then(setPersonen) }, [kundeId])
  useEffect(() => {
    setBeob(null); setAnhaenge([])
    api(`/api/seiten/${seiteId}/beobachten`).then(setBeob).catch(() => {})
    api<Anhang[]>(`/api/seiten/${seiteId}/anhaenge`).then(setAnhaenge).catch(() => {})
  }, [seiteId])

  async function beobachten(an: boolean, mitUnterseiten: boolean) {
    setBeob(await api(`/api/seiten/${seiteId}/beobachten`, an ? { method: 'PUT', body: { mitUnterseiten } } : { method: 'DELETE' }))
  }

  async function dateienHochladen(dateien: File[], insText: boolean) {
    for (const f of dateien) {
      setLaedtHoch(f.name)
      try {
        const a = await hochladen(seiteId!, f)
        setAnhaenge(l => [...l, a])
        const ed = editorRef.current
        if (insText && ed && seite?.bearbeitbar) {
          if (a.bild) ed.chain().focus().setImage({ src: `/api/anhaenge/${a.id}`, alt: a.name }).run()
          else ed.chain().focus().insertContent([{ type: 'text', text: a.name, marks: [{ type: 'link', attrs: { href: `/api/anhaenge/${a.id}?download=true` } }] }, { type: 'text', text: ' ' }]).run()
        }
      } catch (e: any) { alert(`${f.name}: ${e.message}`) }
    }
    setLaedtHoch('')
  }
  async function anhangLoeschen(a: Anhang) {
    if (!confirm(`Anhang «${a.name}» löschen? Verweise im Text funktionieren danach nicht mehr.`)) return
    try { await api(`/api/anhaenge/${a.id}`, { method: 'DELETE' }); setAnhaenge(l => l.filter(x => x.id !== a.id)) } catch (e: any) { alert(e.message) }
  }
  useEffect(() => {
    const vorVerlassen = (e: BeforeUnloadEvent) => { if (offen.current) { speichernJetzt(); e.preventDefault() } }
    window.addEventListener('beforeunload', vorVerlassen)
    return () => window.removeEventListener('beforeunload', vorVerlassen)
  })

  function speichernJetzt() {
    window.clearTimeout(timer.current)
    const d = offen.current
    if (!d) return
    offen.current = null
    const id = seiteId
    setStand('SPEICHERT')
    api(`/api/seiten/${id}`, { method: 'PUT', body: d })
      .then(() => { setStand(offen.current ? 'AENDERUNG' : 'GESPEICHERT'); if (d.titel !== seite?.titel) onBaumGeaendert() })
      .catch(() => { setStand('FEHLER'); offen.current = offen.current ?? d })
  }
  function geaendert(teil: Partial<{ titel: string; inhalt: any }>) {
    offen.current = { titel: teil.titel ?? offen.current?.titel ?? titel, inhalt: teil.inhalt ?? offen.current?.inhalt ?? seite!.inhalt }
    if (teil.inhalt) seite!.inhalt = teil.inhalt
    setStand('AENDERUNG')
    window.clearTimeout(timer.current)
    timer.current = window.setTimeout(speichernJetzt, 1200)
  }

  async function versionenZeigen() {
    speichernJetzt()
    setRand(rand === 'VERSIONEN' ? '' : 'VERSIONEN')
    setVersionen(await api(`/api/seiten/${seiteId}/versionen`))
  }
  async function wiederherstellen(vid: string) {
    if (!confirm('Diese Version wiederherstellen? Der aktuelle Stand bleibt als Version erhalten.')) return
    await api(`/api/versionen/${vid}/wiederherstellen`, { method: 'POST' })
    const s = await api<Seite>(`/api/seiten/${seiteId}`)
    setSeite(s); setTitel(s.titel); setVorschau(null); setRand(''); onBaumGeaendert()
  }
  async function eigenschaft(k: 'intern' | 'vorlage', v: boolean) {
    try {
      await api(`/api/seiten/${seiteId}/eigenschaften`, { method: 'PUT', body: { intern: k === 'intern' ? v : seite!.intern, vorlage: k === 'vorlage' ? v : seite!.vorlage } })
      setSeite({ ...seite!, [k]: v }); onBaumGeaendert()
    } catch (e: any) { alert(e.message) }
  }
  async function loeschen() {
    if (!confirm(`Seite «${seite!.titel}» mit allen Unterseiten löschen?`)) return
    try { await api(`/api/seiten/${seiteId}`, { method: 'DELETE' }); offen.current = null; onBaumGeaendert(); nav(`/k/${kundeId}`) } catch (e: any) { alert(e.message) }
  }

  if (fehler) return <div className="inhalt"><div className="fehler">{fehler}</div></div>
  if (!seite) return <div className="inhalt">Laden …</div>

  const pfad: { id: string; titel: string }[] = []
  let p = baum?.seiten.find(s => s.id === seite.parentId)
  while (p) { pfad.unshift(p); const pp = p.parentId; p = baum?.seiten.find(s => s.id === pp) }
  const unterseiten = baum?.seiten.filter(s => s.parentId === seite.id).sort((a, b) => a.position - b.position) ?? []
  const bearbeitbar = seite.bearbeitbar && !vorschau
  const standText = { GESPEICHERT: 'Gespeichert', AENDERUNG: 'Änderungen …', SPEICHERT: 'Speichert …', FEHLER: 'Nicht gespeichert, neuer Versuch folgt' }[stand]

  return (
    <>
      <div className="inhalt">
        <nav className="pfad" aria-label="Pfad">{pfad.map(x => <span key={x.id}><Link to={`/k/${kundeId}/s/${x.id}`}>{x.titel}</Link> / </span>)}</nav>
        {vorschau && <div className="callout warnung" style={{ alignItems: 'center' }}><span className="symbol">!</span><div style={{ flex: 1 }}>Sie sehen eine frühere Version.</div>
          <button className="btn klein" onClick={() => wiederherstellen(vorschau.id)}>Wiederherstellen</button><button className="btn klein" onClick={() => setVorschau(null)}>Zurück zum aktuellen Stand</button></div>}
        <input className="titel-eingabe" aria-label="Seitentitel" value={vorschau ? vorschau.titel : titel} readOnly={!bearbeitbar}
          onChange={e => { setTitel(e.target.value); geaendert({ titel: e.target.value }) }} />
        <div className="meta">
          <span>Zuletzt geändert {zeitCH(seite.geaendert)}{seite.geaendertVon && ` von ${seite.geaendertVon}`}</span>
          {seite.bearbeitbar && <span aria-live="polite" className="chip" style={{ background: stand === 'FEHLER' ? 'var(--rot-bg)' : 'var(--sage-2)', color: stand === 'FEHLER' ? 'var(--rot)' : '#2F4023' }}>{standText}</span>}
          {seite.intern && <span className="chip" style={{ background: 'var(--orange-bg)', color: 'var(--orange)' }}>intern, nur Ayanta</span>}
          {seite.vorlage && <span className="chip" style={{ background: 'var(--grau-bg)', color: 'var(--grau)' }}>Vorlage</span>}
          {!seite.bearbeitbar && <span className="chip" style={{ background: 'var(--grau-bg)', color: 'var(--grau)' }}>Nur lesen</span>}
        </div>
        <Editor key={(vorschau?.id ?? seite.id) + seite.geaendert} inhalt={vorschau ? vorschau.inhalt : seite.inhalt} bearbeitbar={bearbeitbar} personen={personen} onAenderung={j => geaendert({ inhalt: j })}
          editorRef={editorRef} onDateien={seite.bearbeitbar ? f => dateienHochladen(f, true) : undefined} />
        <input id="anhang-waehlen" type="file" multiple hidden onChange={e => { const f = Array.from(e.target.files ?? []); e.target.value = ''; if (f.length) dateienHochladen(f, true) }} />
        <section className={`anhaenge ${zielAnhang ? 'ziel' : ''}`} aria-label="Anhänge"
          onDragOver={e => { if (seite.bearbeitbar && e.dataTransfer.types.includes('Files')) { e.preventDefault(); setZielAnhang(true) } }}
          onDragLeave={() => setZielAnhang(false)}
          onDrop={e => { e.preventDefault(); setZielAnhang(false); const f = Array.from(e.dataTransfer.files); if (f.length) dateienHochladen(f, false) }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <span className="hinweis" style={{ fontWeight: 600 }}>Anhänge{anhaenge.length > 0 && ` (${anhaenge.length})`}</span>
            {seite.bearbeitbar && <label className="btn klein" style={{ marginLeft: 'auto' }}>Datei hochladen
              <input type="file" multiple hidden onChange={e => { const f = Array.from(e.target.files ?? []); e.target.value = ''; if (f.length) dateienHochladen(f, false) }} /></label>}
          </div>
          {laedtHoch && <div className="hinweis" aria-live="polite">Lädt hoch: {laedtHoch} …</div>}
          {anhaenge.length === 0 && !laedtHoch && <div className="hinweis">{seite.bearbeitbar ? 'Dateien hierher ziehen oder hochladen (bis 20 MB). Bilder können Sie auch direkt in den Text ziehen.' : 'Keine Anhänge.'}</div>}
          {anhaenge.map(a => (
            <div className="anhang" key={a.id}>
              <span className="symbol" aria-hidden="true">{a.bild ? <img src={`/api/anhaenge/${a.id}`} alt="" /> : (a.name.split('.').pop() ?? '').slice(0, 4).toUpperCase()}</span>
              <a href={`/api/anhaenge/${a.id}?download=true`}>{a.name}</a>
              <span className="hinweis">{groesse(a.groesse)}{a.von && ` · ${a.von}`}{a.erstellt && ` · ${zeitCH(a.erstellt)}`}</span>
              <span className="aktionen">
                {a.bild && <a className="btn klein" href={`/api/anhaenge/${a.id}`} target="_blank" rel="noopener">Ansehen</a>}
                {seite.bearbeitbar && <button className="btn klein" onClick={() => anhangLoeschen(a)} aria-label={`${a.name} löschen`}>Löschen</button>}
              </span>
            </div>
          ))}
        </section>
        {unterseiten.length > 0 && <div style={{ marginTop: 32, borderTop: '1px solid var(--linie)', paddingTop: 12 }}>
          <div className="hinweis" style={{ fontWeight: 600 }}>Unterseiten</div>
          {unterseiten.map(u => <div key={u.id} style={{ padding: '4px 0' }}><Link to={`/k/${kundeId}/s/${u.id}`}>{u.titel}</Link></div>)}
        </div>}
      </div>
      <aside className="seitenrand" aria-label="Seitenaktionen">
        {beob && <div className={`beobachten ${beob.beobachtet || beob.geerbtVon ? 'an' : ''}`}>
          <button className={beob.beobachtet ? 'btn' : 'btn primaer'} onClick={() => beobachten(!beob.beobachtet, beob.mitUnterseiten)}>
            {beob.beobachtet ? 'Nicht mehr beobachten' : 'Beobachten'}</button>
          {beob.beobachtet && <label className="check"><input type="checkbox" checked={beob.mitUnterseiten} onChange={e => beobachten(true, e.target.checked)} /><span>Auch Unterseiten</span></label>}
          <span className="hinweis">{beob.beobachtet ? 'Sie erhalten Änderungen per E-Mail.' : beob.geerbtVon ? `Wird über «${beob.geerbtVon}» beobachtet.` : 'Änderungen per E-Mail erhalten.'}</span>
        </div>}
        {seite.bearbeitbar && <button className="btn" onClick={() => onNeu(seite.id)}>+ Unterseite</button>}
        <button className="btn" onClick={() => { speichernJetzt(); setKopie(true) }}>Seite kopieren</button>
        <button className="btn" onClick={versionenZeigen}>Versionen</button>
        {seite.bearbeitbar && <>
          <label className="check" style={{ marginTop: 8 }}><input type="checkbox" checked={seite.vorlage} onChange={e => eigenschaft('vorlage', e.target.checked)} /><span>Als Vorlage anbieten</span></label>
          {ich.typ === 'AYANTA' && <label className="check"><input type="checkbox" checked={seite.intern} onChange={e => eigenschaft('intern', e.target.checked)} /><span>Intern (nur Ayanta, inkl. Unterseiten)</span></label>}
          <button className="btn" style={{ color: 'var(--rot)', marginTop: 8 }} onClick={loeschen}>Seite löschen</button>
        </>}
        {rand === 'VERSIONEN' && <div style={{ marginTop: 12, display: 'flex', flexDirection: 'column', gap: 4 }}>
          <div className="hinweis" style={{ fontWeight: 600 }}>Versionen</div>
          {versionen.map((v, i) => (
            <button key={v.id} className="btn klein" style={{ justifyContent: 'flex-start', flexDirection: 'column', alignItems: 'flex-start', height: 'auto', padding: 8 }}
              onClick={async () => { if (i === 0) { setVorschau(null); return } const d = await api(`/api/versionen/${v.id}`); setVorschau({ id: v.id, ...d }) }}>
              <span>{zeitCH(v.erstellt)}{i === 0 && ' (aktuell)'}</span><small className="hinweis">{v.autor}</small>
            </button>
          ))}
        </div>}
      </aside>
      {kopie && <Kopieren seite={seite} onClose={() => setKopie(false)} onKopiert={(k, id) => { setKopie(false); if (k === kundeId) onBaumGeaendert(); nav(`/k/${k}/s/${id}`) }} />}
    </>
  )
}
