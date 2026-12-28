import { useCallback, useEffect, useState } from 'react'
import { Navigate, Route, Routes, useNavigate, useParams } from 'react-router-dom'
import { api, Knoten } from '../api'
import { Kopfleiste, useIch } from './AppRahmen'
import Baum from '../components/Baum'
import NeueSeite from '../components/NeueSeite'
import SeitePage from './SeitePage'
import Pendenzen from './Pendenzen'

export type BaumDaten = { rolle: string; seiten: Knoten[] }

export default function Projekt() {
  const { kundeId } = useParams()
  const ich = useIch()
  const nav = useNavigate()
  const [baum, setBaum] = useState<BaumDaten | null>(null)
  const [neu, setNeu] = useState<{ parentId: string | null } | null>(null)
  const [treffer, setTreffer] = useState<any[] | null>(null)

  const laden = useCallback(() => { api<BaumDaten>(`/api/kunden/${kundeId}/baum`).then(setBaum) }, [kundeId])
  useEffect(() => { setBaum(null); setTreffer(null); laden() }, [laden])

  const kunde = ich.kunden.find(k => k.id === kundeId)
  if (!kunde) return <Navigate to="/" />
  const schreiben = baum?.rolle !== 'LESER'
  const start = baum?.seiten.find(s => !s.parentId)

  async function suche(q: string) {
    if (!q.trim()) { setTreffer(null); return }
    setTreffer(await api(`/api/kunden/${kundeId}/suche?q=${encodeURIComponent(q)}`))
  }

  return (
    <>
      <Kopfleiste suche={suche} />
      <div className="rumpf">
        <aside className="seitenleiste" aria-label="Seitenbaum">
          <div className="kopf"><span>{kunde.name}</span>
            {schreiben && <button className="btn klein" onClick={() => setNeu({ parentId: null })}>+ Seite</button>}
          </div>
          {baum && <Baum kundeId={kundeId!} seiten={baum.seiten} schreiben={schreiben} onNeu={p => setNeu({ parentId: p })} onGeaendert={laden} />}
          <p className="hinweis" style={{ padding: '12px 8px' }}>{schreiben ? 'Seiten per Ziehen verschieben. «+» legt eine Unterseite an.' : 'Sie haben Lesezugriff.'}</p>
        </aside>
        <main className="haupt">
          {treffer ? (
            <div className="inhalt">
              <h1>Suchergebnisse</h1>
              {treffer.length === 0 && <p>Keine Seiten gefunden.</p>}
              {treffer.map(t => <p key={t.id}><a href="#" onClick={e => { e.preventDefault(); setTreffer(null); nav(`/k/${kundeId}/s/${t.id}`) }}>{t.titel}</a></p>)}
              <button className="btn" onClick={() => setTreffer(null)}>Schliessen</button>
            </div>
          ) : (
            <Routes>
              <Route index element={start ? <Navigate to={`s/${start.id}`} replace /> : baum ? <div className="inhalt"><h1>Noch keine Seiten</h1>{schreiben && <button className="btn primaer" onClick={() => setNeu({ parentId: null })}>Erste Seite anlegen</button>}</div> : null} />
              <Route path="s/:seiteId" element={<SeitePage baum={baum} onBaumGeaendert={laden} onNeu={p => setNeu({ parentId: p })} />} />
              <Route path="pendenzen" element={<Pendenzen />} />
            </Routes>
          )}
        </main>
      </div>
      {neu && baum && <NeueSeite kundeId={kundeId!} parentId={neu.parentId} seiten={baum.seiten} onClose={() => setNeu(null)}
        onAngelegt={id => { setNeu(null); laden(); nav(`/k/${kundeId}/s/${id}`) }} />}
    </>
  )
}
