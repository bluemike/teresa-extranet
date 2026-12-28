import { useEffect, useState } from 'react'
import QRCode from 'qrcode'

export default function TotpEinrichten({ uri, geheimnis }: { uri: string; geheimnis: string }) {
  const [bild, setBild] = useState('')
  useEffect(() => { QRCode.toDataURL(uri, { width: 200, margin: 1 }).then(setBild) }, [uri])
  return (
    <>
      <p className="hinweis" style={{ margin: 0 }}>Scannen Sie den QR-Code mit einer Authenticator-App (z.B. Microsoft Authenticator) und geben Sie danach den 6-stelligen Code ein.</p>
      {bild && <img className="qr" src={bild} width={200} height={200} alt="QR-Code für die Authenticator-App" />}
      <details className="hinweis"><summary>Code nicht scanbar?</summary>Schlüssel manuell eingeben: <code style={{ wordBreak: 'break-all' }}>{geheimnis}</code></details>
    </>
  )
}
