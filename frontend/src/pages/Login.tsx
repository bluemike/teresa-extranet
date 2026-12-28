import { FormEvent, useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api'
import Marke from '../components/Marke'
import TotpEinrichten from '../components/TotpEinrichten'

type Schritt = 'EMAIL' | 'ENTRA' | 'PASSWORT' | 'CODE' | 'CODE_EINRICHTEN'

export default function Login() {
  const [params] = useSearchParams()
  const nav = useNavigate()
  const [schritt, setSchritt] = useState<Schritt>('EMAIL')
  const [email, setEmail] = useState('')
  const [passwort, setPasswort] = useState('')
  const [code, setCode] = useState('')
  const [fehler, setFehler] = useState(params.get('fehler') ?? '')
  const [entra, setEntra] = useState<{ url: string; organisation: string } | null>(null)
  const [totp, setTotp] = useState<{ uri: string; geheimnis: string } | null>(null)
  const [laedt, setLaedt] = useState(false)

  useEffect(() => { document.title = 'Anmelden · TERESA Extranet' }, [])

  async function schritt1(e: FormEvent) {
    e.preventDefault(); setFehler(''); setLaedt(true)
    try {
      const r = await api('/api/auth/start', { method: 'POST', body: { email } })
      if (r.weg === 'ENTRA') { setEntra(r); setSchritt('ENTRA') } else setSchritt('PASSWORT')
    } catch (err: any) { setFehler(err.message) } finally { setLaedt(false) }
  }

  async function schritt2(e: FormEvent) {
    e.preventDefault(); setFehler(''); setLaedt(true)
    try {
      const r = await api('/api/auth/passwort', { method: 'POST', body: { email, passwort } })
      if (r.weiter === 'CODE_EINRICHTEN') { setTotp(r); setSchritt('CODE_EINRICHTEN') } else setSchritt('CODE')
    } catch (err: any) { setFehler(err.message) } finally { setLaedt(false) }
  }

  async function schritt3(e: FormEvent) {
    e.preventDefault(); setFehler(''); setLaedt(true)
    try {
      await api('/api/auth/code', { method: 'POST', body: { code } })
      nav('/', { replace: true })
    } catch (err: any) { setFehler(err.message) } finally { setLaedt(false) }
  }

  return (
    <div className="login">
      <div className="login-links">
        <Marke />
        <h1>Gemeinsam an Ihrem TERESA-Projekt arbeiten.</h1>
        <p>Sitzungen, Pendenzen, Entscheide und Dokumentation für Kunden und Ayanta an einem Ort. Daten in der Schweiz.</p>
      </div>
      <div className="login-rechts">
        <div className="karte">
          {fehler && <div className="fehler" role="alert">{fehler}</div>}
          {schritt === 'EMAIL' && (
            <form onSubmit={schritt1} style={{ display: 'contents' }}>
              <div><h2>Anmelden</h2><p className="hinweis" style={{ margin: '6px 0 0' }}>Geben Sie Ihre geschäftliche E-Mail-Adresse ein.</p></div>
              <div className="feld"><label htmlFor="email">E-Mail</label>
                <input id="email" type="email" autoComplete="username" required autoFocus value={email} onChange={e => setEmail(e.target.value)} placeholder="name@organisation.ch" /></div>
              <button className="btn primaer" disabled={laedt}>Weiter</button>
            </form>
          )}
          {schritt === 'ENTRA' && entra && (
            <>
              <h2>Weiter zu Ihrer Organisation</h2>
              <p className="hinweis" style={{ margin: 0 }}>{email} gehört zu <b>{entra.organisation}</b>. Sie melden sich mit Ihrem gewohnten Microsoft-Konto an.</p>
              <a className="btn primaer" href={entra.url} style={{ justifyContent: 'center' }}>Mit Microsoft anmelden</a>
              <button className="btn" onClick={() => setSchritt('EMAIL')}>Andere E-Mail-Adresse</button>
            </>
          )}
          {schritt === 'PASSWORT' && (
            <form onSubmit={schritt2} style={{ display: 'contents' }}>
              <h2>Passwort</h2>
              <p className="hinweis" style={{ margin: 0 }}>{email}</p>
              <input type="email" autoComplete="username" value={email} readOnly hidden />
              <div className="feld"><label htmlFor="pw">Passwort</label>
                <input id="pw" type="password" autoComplete="current-password" required autoFocus value={passwort} onChange={e => setPasswort(e.target.value)} /></div>
              <button className="btn primaer" disabled={laedt}>Weiter</button>
              <button type="button" className="btn" onClick={() => setSchritt('EMAIL')}>Zurück</button>
            </form>
          )}
          {(schritt === 'CODE' || schritt === 'CODE_EINRICHTEN') && (
            <form onSubmit={schritt3} style={{ display: 'contents' }}>
              <h2>{schritt === 'CODE' ? 'Bestätigungscode' : 'Authenticator-App einrichten'}</h2>
              {schritt === 'CODE_EINRICHTEN' && totp ? <TotpEinrichten {...totp} />
                : <p className="hinweis" style={{ margin: 0 }}>Geben Sie den 6-stelligen Code aus Ihrer Authenticator-App ein.</p>}
              <div className="feld"><label htmlFor="code">Code</label>
                <input id="code" className="code-eingabe" inputMode="numeric" autoComplete="one-time-code" pattern="[0-9 ]{6,7}" required autoFocus value={code} onChange={e => setCode(e.target.value)} /></div>
              <button className="btn primaer" disabled={laedt}>Anmelden</button>
            </form>
          )}
        </div>
      </div>
    </div>
  )
}
