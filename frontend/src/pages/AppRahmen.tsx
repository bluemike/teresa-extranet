import { createContext, useContext, useEffect, useState } from 'react'
import { Link, Navigate, Route, Routes, useNavigate, useParams } from 'react-router-dom'
import { api, Ich } from '../api'
import Marke from '../components/Marke'
import Projekt from './Projekt'
import Verwaltung from './Verwaltung'
import Einstellungen from './Einstellungen'

export const IchKontext = createContext<Ich>(null as any)
export const useIch = () => useContext(IchKontext)

export default function AppRahmen() {
  const [ich, setIch] = useState<Ich | null>(null)
  useEffect(() => { api<Ich>('/api/ich').then(setIch).catch(() => { /* 401 leitet um */ }) }, [])
  if (!ich) return <p style={{ padding: 40 }}>Laden …</p>
  return (
    <IchKontext.Provider value={ich}>
      <Routes>
        <Route path="/" element={ich.kunden.length ? <Navigate to={`/k/${ich.kunden[0].id}`} replace /> : <KeinZugang />} />
        <Route path="/k/:kundeId/*" element={<Projekt />} />
 <Route path="/einstellungen" element={<Einstellungen />} />
        <Route path="/verwaltung" element={ich.admin ? <Verwaltung /> : <Navigate to="/" />} />
        <Route path="*" element={<Navigate to="/" />} />
      </Routes>
    </IchKontext.Provider>
  )
}

function KeinZugang() {
  const ich = useIch()
  if (ich.admin) return <><Kopfleiste /><div className="seite-breit"><h1>Noch kein Projekt</h1>
    <p>Legen Sie in der Verwaltung den ersten Kunden an. Danach erscheint sein Projekt hier, und Sie können Seiten anlegen.</p>
    <div><Link className="btn primaer" to="/verwaltung">Zur Verwaltung</Link></div></div></>
  return <><Kopfleiste /><div className="seite-breit"><h1>Noch kein Zugang</h1><p>Ihrem Konto ist noch kein Projekt zugeteilt. Bitte melden Sie sich bei Ihrer Ansprechperson bei Ayanta.</p></div></>
}

export function Kopfleiste({ suche }: { suche?: (q: string) => void }) {
  const ich = useIch()
  const { kundeId } = useParams()
  const nav = useNavigate()
  async function abmelden() { await api('/api/auth/abmelden', { method: 'POST' }); window.location.href = '/login' }
  return (
    <header className="oben">
      <Link to="/"><Marke /></Link>
      {ich.kunden.length > 1 && (
        <select aria-label="Projekt wählen" value={kundeId ?? ''} onChange={e => nav(`/k/${e.target.value}`)}>
          {!kundeId && <option value="">Projekt wählen</option>}
          {ich.kunden.map(k => <option key={k.id} value={k.id}>{k.name}</option>)}
        </select>
      )}
      {kundeId && <Link to={`/k/${kundeId}/pendenzen`} style={{ fontSize: 14 }}>Pendenzen</Link>}
      {suche && <input type="search" placeholder="Seiten durchsuchen" aria-label="Seiten durchsuchen" onKeyDown={e => { if (e.key === 'Enter') suche((e.target as HTMLInputElement).value) }} />}
      <div className="rechts">
        {ich.admin && <Link to="/verwaltung">Verwaltung</Link>}
        <Link to="/einstellungen" title="Benachrichtigungen und beobachtete Seiten">{ich.name}</Link>
        <button className="link" onClick={abmelden}>Abmelden</button>
      </div>
    </header>
  )
}
