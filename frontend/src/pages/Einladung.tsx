import { FormEvent, useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import Marke from '../components/Marke'
import TotpEinrichten from '../components/TotpEinrichten'

export default function Einladung() {
  const { token } = useParams()
  const nav = useNavigate()
  const [info, setInfo] = useState<{ email: string; name: string; kunde: string } | null>(null)
  const [fehler, setFehler] = useState('')
  const [pw, setPw] = useState('')
  const [pw2, setPw2] = useState('')
  const [totp, setTotp] = useState<{ uri: string; geheimnis: string } | null>(null)
  const [code, setCode] = useState('')

  useEffect(() => { api(`/api/auth/einladung/${token}`).then(setInfo).catch(e => setFehler(e.message)) }, [token])

  async function passwort(e: FormEvent) {
    e.preventDefault(); setFehler('')
    if (pw !== pw2) { setFehler('Die Passwörter stimmen nicht überein.'); return }
    try { setTotp(await api(`/api/auth/einladung/${token}`, { method: 'POST', body: { passwort: pw } })) } catch (err: any) { setFehler(err.message) }
  }
  async function bestaetigen(e: FormEvent) {
    e.preventDefault(); setFehler('')
    try { await api('/api/auth/code', { method: 'POST', body: { code } }); nav('/', { replace: true }) } catch (err: any) { setFehler(err.message) }
  }

  return (
    <div className="login">
      <div className="login-links"><Marke /><h1>Willkommen im TERESA-Extranet.</h1><p>Richten Sie Ihr Konto in zwei Schritten ein: Passwort und Authenticator-App.</p></div>
      <div className="login-rechts">
        <div className="karte">
          {fehler && <div className="fehler" role="alert">{fehler}</div>}
          {info && !totp && (
            <form onSubmit={passwort} style={{ display: 'contents' }}>
              <h2>Konto einrichten</h2>
              <p className="hinweis" style={{ margin: 0 }}>{info.name} · {info.email}<br />Bereich: {info.kunde}</p>
              <input type="email" autoComplete="username" value={info.email} readOnly hidden />
              <div className="feld"><label htmlFor="p1">Neues Passwort (mindestens 12 Zeichen)</label><input id="p1" type="password" autoComplete="new-password" minLength={12} required value={pw} onChange={e => setPw(e.target.value)} /></div>
              <div className="feld"><label htmlFor="p2">Passwort wiederholen</label><input id="p2" type="password" autoComplete="new-password" minLength={12} required value={pw2} onChange={e => setPw2(e.target.value)} /></div>
              <button className="btn primaer">Weiter</button>
            </form>
          )}
          {totp && (
            <form onSubmit={bestaetigen} style={{ display: 'contents' }}>
              <h2>Authenticator-App einrichten</h2>
              <TotpEinrichten {...totp} />
              <div className="feld"><label htmlFor="code">Code</label><input id="code" className="code-eingabe" inputMode="numeric" autoComplete="one-time-code" required value={code} onChange={e => setCode(e.target.value)} /></div>
              <button className="btn primaer">Konto aktivieren</button>
            </form>
          )}
        </div>
      </div>
    </div>
  )
}
