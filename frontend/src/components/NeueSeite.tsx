import { FormEvent, useState } from 'react'
import { api, Knoten } from '../api'
import { useIch } from '../pages/AppRahmen'

export default function NeueSeite({ kundeId, parentId, seiten, onClose, onAngelegt }: {
  kundeId: string; parentId: string | null; seiten: Knoten[]; onClose: () => void; onAngelegt: (id: string) => void
}) {
  const ich = useIch()
  const vorlagen = seiten.filter(s => s.vorlage)
  const [titel, setTitel] = useState('')
  const [vorlage, setVorlage] = useState<string | null>(null)
  const [intern, setIntern] = useState(false)
  const [fehler, setFehler] = useState('')
  const eltern = seiten.find(s => s.id === parentId)

  async function anlegen(e: FormEvent) {
    e.preventDefault()
    try {
      const r = await api(`/api/kunden/${kundeId}/seiten`, { method: 'POST', body: { parentId, titel, vorlageId: vorlage, intern } })
      onAngelegt(r.id)
    } catch (err: any) { setFehler(err.message) }
  }

  return (
    <div className="schleier" onClick={e => { if (e.target === e.currentTarget) onClose() }}>
      <form className="dialog" role="dialog" aria-modal="true" aria-labelledby="ns-titel" onSubmit={anlegen}>
        <h2 id="ns-titel">Neue Seite</h2>
        <p className="hinweis" style={{ margin: 0 }}>{eltern ? <>Unterseite von <b>{eltern.titel}</b></> : 'Auf oberster Ebene'}</p>
        {fehler && <div className="fehler">{fehler}</div>}
        <div className="feld"><label htmlFor="ns-t">Titel</label><input id="ns-t" autoFocus required value={titel} onChange={e => setTitel(e.target.value)} placeholder="z.B. Projektsitzung 12.01.2027" /></div>
        <div className="vorlagen" role="radiogroup" aria-label="Vorlage">
          <button type="button" role="radio" aria-checked={vorlage === null} className={vorlage === null ? 'an' : ''} onClick={() => setVorlage(null)}><b>Leere Seite</b><small>Ohne Vorlage beginnen</small></button>
          {vorlagen.map(v => (
            <button type="button" role="radio" aria-checked={vorlage === v.id} key={v.id} className={vorlage === v.id ? 'an' : ''} onClick={() => setVorlage(v.id)}><b>{v.titel}</b><small>Vorlage</small></button>
          ))}
        </div>
        {ich.typ === 'AYANTA' && <label className="check"><input type="checkbox" checked={intern} onChange={e => setIntern(e.target.checked)} /><span>Nur für Ayanta sichtbar (intern)</span></label>}
        <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end' }}>
          <button type="button" className="btn" onClick={onClose}>Abbrechen</button>
          <button className="btn primaer">Seite anlegen</button>
        </div>
      </form>
    </div>
  )
}
