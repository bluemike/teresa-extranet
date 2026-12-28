import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api, Knoten } from '../api'

export default function Baum({ kundeId, seiten, schreiben, onNeu, onGeaendert }: {
  kundeId: string; seiten: Knoten[]; schreiben: boolean; onNeu: (parentId: string) => void; onGeaendert: () => void
}) {
  const { '*': rest } = useParams()
  const aktiv = /s\/([0-9a-f-]+)/.exec(rest ?? '')?.[1]
  const [zu, setZu] = useState<Set<string>>(new Set())
  const [ziehe, setZiehe] = useState<string | null>(null)
  const [ziel, setZiel] = useState<string | null>(null)

  const kinder = (p: string | null) => seiten.filter(s => s.parentId === p).sort((a, b) => a.position - b.position)

  async function ablegen(zielId: string | null) {
    const id = ziehe; setZiehe(null); setZiel(null)
    if (!id || id === zielId) return
    try { await api(`/api/seiten/${id}/position`, { method: 'PUT', body: { parentId: zielId, position: kinder(zielId).length } }); onGeaendert() }
    catch (e: any) { alert(e.message) }
  }

  function zweig(p: string | null, tiefe: number): React.ReactNode {
    return kinder(p).map(s => {
      const k = kinder(s.id)
      const offen = !zu.has(s.id)
      return (
        <div key={s.id} role="treeitem" aria-expanded={k.length ? offen : undefined}>
          <div className={`knoten ${s.id === aktiv ? 'aktiv' : ''} ${ziel === s.id ? 'ziel' : ''}`} style={{ paddingLeft: tiefe * 14 }}
            draggable={schreiben} onDragStart={e => { e.stopPropagation(); setZiehe(s.id); e.dataTransfer.effectAllowed = 'move' }}
            onDragOver={e => { if (ziehe && ziehe !== s.id) { e.preventDefault(); setZiel(s.id) } }}
            onDragLeave={() => setZiel(z => z === s.id ? null : z)}
            onDrop={e => { e.preventDefault(); ablegen(s.id) }}>
            {k.length
              ? <button className="auf" aria-label={offen ? 'Zuklappen' : 'Aufklappen'} onClick={() => setZu(z => { const n = new Set(z); offen ? n.add(s.id) : n.delete(s.id); return n })}>{offen ? '▾' : '▸'}</button>
              : <span style={{ width: 22, flex: 'none' }} />}
            <Link to={`/k/${kundeId}/s/${s.id}`}>{s.titel}</Link>
            {s.intern && <span className="chip" style={{ background: 'var(--orange-bg)', color: 'var(--orange)' }} title="Nur für Ayanta sichtbar">intern</span>}
            {s.vorlage && <span className="chip" style={{ background: 'var(--grau-bg)', color: 'var(--grau)' }}>Vorlage</span>}
            {schreiben && <button className="plus" aria-label={`Unterseite zu ${s.titel}`} onClick={() => onNeu(s.id)}>+</button>}
          </div>
          {offen && zweig(s.id, tiefe + 1)}
        </div>
      )
    })
  }

  return (
    <div role="tree" onDragOver={e => { if (ziehe) e.preventDefault() }} onDrop={e => { if (e.target === e.currentTarget) ablegen(null) }} style={{ paddingBottom: 24 }}>
      {zweig(null, 0)}
    </div>
  )
}
