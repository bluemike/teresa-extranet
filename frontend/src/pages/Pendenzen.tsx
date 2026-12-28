import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, datumCH } from '../api'

type Aufgabe = { text: string; person: string; faellig: string; erledigt: boolean; seiteId: string; seite: string }

export default function Pendenzen() {
  const { kundeId } = useParams()
  const [liste, setListe] = useState<Aufgabe[] | null>(null)
  const [filter, setFilter] = useState<'OFFEN' | 'ALLE'>('OFFEN')
  const [person, setPerson] = useState('')
  useEffect(() => { document.title = 'Pendenzen · TERESA Extranet'; api(`/api/kunden/${kundeId}/aufgaben`).then(setListe) }, [kundeId])
  if (!liste) return <div className="inhalt">Laden …</div>
  const heute = new Date().toISOString().slice(0, 10)
  const personen = [...new Set(liste.map(a => a.person).filter(Boolean))].sort()
  const sicht = liste.filter(a => (filter === 'ALLE' || !a.erledigt) && (!person || a.person === person))
  return (
    <div className="inhalt" style={{ maxWidth: 1100 }}>
      <h1 style={{ marginTop: 0 }}>Pendenzen</h1>
      <p className="hinweis">Alle Aufgaben aus den Seiten dieses Projekts. Abhaken geschieht direkt auf der Seite.</p>
      <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', margin: '12px 0' }}>
        <div className="reiter" style={{ border: 0 }}>
          <button className={filter === 'OFFEN' ? 'an' : ''} onClick={() => setFilter('OFFEN')}>Offen ({liste.filter(a => !a.erledigt).length})</button>
          <button className={filter === 'ALLE' ? 'an' : ''} onClick={() => setFilter('ALLE')}>Alle ({liste.length})</button>
        </div>
        <select aria-label="Person" value={person} onChange={e => setPerson(e.target.value)} style={{ height: 40, borderRadius: 8, border: '1px solid #C9D1BE', padding: '0 10px', marginLeft: 'auto' }}>
          <option value="">Alle Personen</option>{personen.map(p => <option key={p}>{p}</option>)}
        </select>
      </div>
      <div className="tabelle-box">
        <table className="tabelle">
          <thead><tr><th style={{ width: 40 }}></th><th>Aufgabe</th><th>Wer</th><th>Fällig</th><th>Seite</th></tr></thead>
          <tbody>
            {sicht.map((a, i) => (
              <tr key={i} style={{ color: a.erledigt ? '#7C8571' : undefined }}>
                <td>{a.erledigt ? '☑' : '☐'}</td>
                <td style={{ textDecoration: a.erledigt ? 'line-through' : undefined }}>{a.person ? a.text.replace('@' + a.person, '').replace(/\s+/g, ' ').trim() : a.text}</td>
                <td>{a.person && <span className="erwaehnung">@{a.person}</span>}</td>
                <td>{a.faellig && <span className="chip" style={!a.erledigt && a.faellig < heute ? { background: 'var(--rot-bg)', color: 'var(--rot)' } : { background: 'var(--blau-bg)', color: 'var(--blau)' }}>{datumCH(a.faellig)}</span>}</td>
                <td><Link to={`/k/${kundeId}/s/${a.seiteId}`}>{a.seite}</Link></td>
              </tr>
            ))}
            {sicht.length === 0 && <tr><td colSpan={5} className="hinweis">Keine Aufgaben.</td></tr>}
          </tbody>
        </table>
      </div>
    </div>
  )
}
