import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import { Kopfleiste, useIch } from './AppRahmen'

type Daten = { mailAus: boolean; beobachtungen: { id: string; kundeId: string; titel: string; mitUnterseiten: boolean }[] }

export default function Einstellungen() {
  const ich = useIch()
  const [d, setD] = useState<Daten | null>(null)
  useEffect(() => { document.title = 'Benachrichtigungen · TERESA Extranet'; api<Daten>('/api/ich/einstellungen').then(setD) }, [])
  const projekt = (id: string) => ich.kunden.find(k => k.id === id)?.name ?? ''
  async function mail(aus: boolean) { setD(await api('/api/ich/einstellungen', { method: 'PUT', body: { mailAus: aus } })) }
  async function weg(id: string) { await api(`/api/seiten/${id}/beobachten`, { method: 'DELETE' }); setD(await api('/api/ich/einstellungen')) }
  return (
    <>
      <Kopfleiste />
      <div className="seite-breit" style={{ maxWidth: 860 }}>
        <h1 style={{ margin: 0 }}>Benachrichtigungen</h1>
        <p className="hinweis" style={{ margin: 0 }}>{ich.name} · {ich.email}</p>
        {d && <>
          <div className="kachel">
            <label className="check"><input type="checkbox" checked={!d.mailAus} onChange={e => mail(!e.target.checked)} />
              <span><b>E-Mails erhalten</b><br /><span className="hinweis">Wenn beobachtete Seiten geändert werden oder Sie jemand mit @ erwähnt. Änderungen werden gebündelt, höchstens etwa eine Mail pro Viertelstunde.</span></span></label>
          </div>
          <div className="kachel">
            <h2 style={{ margin: 0, fontSize: 18 }}>Beobachtete Seiten</h2>
            {d.beobachtungen.length === 0 && <p className="hinweis" style={{ margin: 0 }}>Noch keine. Auf jeder Seite können Sie rechts «Beobachten» wählen. Eigene neue Seiten beobachten Sie automatisch.</p>}
            {d.beobachtungen.map(b => (
              <div key={b.id} className="anhang">
                <Link to={`/k/${b.kundeId}/s/${b.id}`}>{b.titel}</Link>
                <span className="hinweis">{projekt(b.kundeId)}{b.mitUnterseiten && ' · mit Unterseiten'}</span>
                <span className="aktionen"><button className="btn klein" onClick={() => weg(b.id)}>Nicht mehr beobachten</button></span>
              </div>
            ))}
          </div>
        </>}
      </div>
    </>
  )
}
