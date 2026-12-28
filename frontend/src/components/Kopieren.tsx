import { FormEvent, useEffect, useState } from 'react'
import { api, Knoten, Seite } from '../api'
import { useIch } from '../pages/AppRahmen'

export default function Kopieren({ seite, onClose, onKopiert }: { seite: Seite; onClose: () => void; onKopiert: (kundeId: string, id: string) => void }) {
  const ich = useIch()
  const ziele = ich.kunden.filter(k => k.rolle !== 'LESER')
  const [kunde, setKunde] = useState(ziele.find(k => k.id === seite.kundeId)?.id ?? ziele[0]?.id ?? '')
  const [seiten, setSeiten] = useState<Knoten[]>([])
  const [parent, setParent] = useState<string>(seite.parentId ?? '')
  const [titel, setTitel] = useState('Kopie von ' + seite.titel)
  const [unterseiten, setUnterseiten] = useState(false)
  const [reset, setReset] = useState(true)
  const [internWeg, setInternWeg] = useState(true)
  const [fehler, setFehler] = useState('')
  const fremd = kunde !== seite.kundeId

  useEffect(() => {
    if (!kunde) return
    api(`/api/kunden/${kunde}/baum`).then(b => { setSeiten(b.seiten); if (kunde !== seite.kundeId) setParent('') })
  }, [kunde, seite.kundeId])

  function tiefe(s: Knoten): number { let t = 0, p = seiten.find(x => x.id === s.parentId); while (p) { t++; const pp = p.parentId; p = seiten.find(x => x.id === pp) } return t }
  const sortiert: Knoten[] = []
  const add = (p: string | null) => seiten.filter(s => s.parentId === p).sort((a, b) => a.position - b.position).forEach(s => { sortiert.push(s); add(s.id) })
  add(null)

  async function kopieren(e: FormEvent) {
    e.preventDefault()
    try {
      const r = await api(`/api/seiten/${seite.id}/kopieren`, { method: 'POST', body: { zielKundeId: kunde, zielParentId: parent || null, unterseiten, aufgabenZuruecksetzen: reset, internWeglassen: internWeg, titel } })
      onKopiert(kunde, r.id)
    } catch (err: any) { setFehler(err.message) }
  }

  if (!ziele.length) return null
  return (
    <div className="schleier" onClick={e => { if (e.target === e.currentTarget) onClose() }}>
      <form className="dialog" role="dialog" aria-modal="true" aria-labelledby="kp-t" onSubmit={kopieren}>
        <h2 id="kp-t">Seite kopieren</h2>
        {fehler && <div className="fehler">{fehler}</div>}
        <div className="feld"><label htmlFor="kp-titel">Titel der Kopie</label><input id="kp-titel" required value={titel} onChange={e => setTitel(e.target.value)} /></div>
        {ziele.length > 1 && <div className="feld"><label htmlFor="kp-k">Projekt</label>
          <select id="kp-k" value={kunde} onChange={e => setKunde(e.target.value)}>{ziele.map(k => <option key={k.id} value={k.id}>{k.name}</option>)}</select></div>}
        <div className="feld"><label htmlFor="kp-p">Ablegen unter</label>
          <select id="kp-p" value={parent} onChange={e => setParent(e.target.value)}>
            <option value="">Oberste Ebene</option>
            {sortiert.map(s => <option key={s.id} value={s.id}>{'\u00a0\u00a0'.repeat(tiefe(s)) + s.titel}</option>)}
          </select></div>
        <label className="check"><input type="checkbox" checked={unterseiten} onChange={e => setUnterseiten(e.target.checked)} /><span>Unterseiten mitkopieren</span></label>
        <label className="check"><input type="checkbox" checked={reset} onChange={e => setReset(e.target.checked)} /><span>Aufgaben als offen übernehmen</span></label>
        {ich.typ === 'AYANTA' && <label className="check"><input type="checkbox" checked={internWeg} onChange={e => setInternWeg(e.target.checked)} /><span>Interne Unterseiten weglassen</span></label>}
        {fremd && <div className="callout info"><span className="symbol">i</span><div>In ein anderes Projekt kopiert: Erwähnungen werden zu «[Person]» und Daten zu «[Datum]», damit keine Personen oder Termine mitwandern.</div></div>}
        <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end' }}>
          <button type="button" className="btn" onClick={onClose}>Abbrechen</button>
          <button className="btn primaer">Kopieren</button>
        </div>
      </form>
    </div>
  )
}
