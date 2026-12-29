import { useEffect, useRef, useState } from 'react'
import { EditorContent, useEditor, Editor as TEditor } from '@tiptap/react'
import StarterKit from '@tiptap/starter-kit'
import { TableKit } from '@tiptap/extension-table'
import { TaskItem, TaskList } from '@tiptap/extension-list'
import { Placeholder } from '@tiptap/extensions'
import Image from '@tiptap/extension-image'
import { Callout, Datum, Erwaehnung, Status } from './knoten'

type Eintrag = { titel: string; info: string; tun: (e: TEditor) => void }

const heute = () => new Date().toISOString().slice(0, 10)

export const BLOECKE: Eintrag[] = [
  { titel: 'Überschrift', info: 'Grosse Abschnittsüberschrift', tun: e => e.chain().focus().setHeading({ level: 2 }).run() },
  { titel: 'Unterüberschrift', info: 'Kleinere Überschrift', tun: e => e.chain().focus().setHeading({ level: 3 }).run() },
  { titel: 'Aufgabenliste', info: 'Checkbox mit @Person und Datum', tun: e => e.chain().focus().toggleTaskList().run() },
  { titel: 'Tabelle', info: '3 × 3 mit Kopfzeile', tun: e => e.chain().focus().insertTable({ rows: 3, cols: 3, withHeaderRow: true }).run() },
  { titel: 'Datum', info: 'Datum als Chip', tun: e => e.chain().focus().insertContent([{ type: 'datum', attrs: { datum: heute() } }, { type: 'text', text: ' ' }]).run() },
  { titel: 'Status', info: 'Offen, In Arbeit, Erledigt, Blockiert', tun: e => e.chain().focus().insertContent([{ type: 'status', attrs: { wert: 'OFFEN' } }, { type: 'text', text: ' ' }]).run() },
  { titel: 'Erwähnung', info: '@Person', tun: e => e.chain().focus().insertContent('@').run() },
  { titel: 'Info-Kasten', info: 'Hinweis hervorheben', tun: e => e.chain().focus().wrapIn('callout', { art: 'info' }).run() },
  { titel: 'Warnung', info: 'Achtung hervorheben', tun: e => e.chain().focus().wrapIn('callout', { art: 'warnung' }).run() },
  { titel: 'Entscheid', info: 'Festgehaltener Entscheid', tun: e => e.chain().focus().wrapIn('callout', { art: 'entscheid' }).run() },
  { titel: 'Aufzählung', info: 'Liste mit Punkten', tun: e => e.chain().focus().toggleBulletList().run() },
  { titel: 'Nummerierte Liste', info: '1., 2., 3.', tun: e => e.chain().focus().toggleOrderedList().run() },
  { titel: 'Zitat', info: 'Zitat oder Auszug', tun: e => e.chain().focus().toggleBlockquote().run() },
  { titel: 'Trennlinie', info: 'Horizontale Linie', tun: e => e.chain().focus().setHorizontalRule().run() },
  { titel: 'Datei oder Bild', info: 'Hochladen als Anhang', tun: () => document.getElementById('anhang-waehlen')?.click() },
]

type Menue = { art: '/' | '@'; abfrage: string; von: number; bis: number; x: number; y: number }

export default function Editor({ inhalt, bearbeitbar, personen, onAenderung, onDateien, editorRef }: {
  inhalt: any; bearbeitbar: boolean; personen: { id: string; name: string }[]; onAenderung: (json: any) => void
  onDateien?: (dateien: File[]) => void; editorRef?: { current: TEditor | null }
}) {
  const [menue, setMenue] = useState<Menue | null>(null)
  const [wahl, setWahl] = useState(0)
  const basis = useRef('')
  const start = useRef(Date.now())
  const zustand = useRef({ menue: null as Menue | null, wahl: 0, eintraege: [] as Eintrag[] })

  const editor = useEditor({
    editable: bearbeitbar,
    extensions: [
      StarterKit.configure({ heading: { levels: [1, 2, 3] }, link: { openOnClick: false, autolink: true } }),
      TableKit.configure({ table: { resizable: true } }),
      TaskList, TaskItem.configure({ nested: true }),
      Placeholder.configure({ placeholder: 'Schreiben Sie los oder tippen Sie «/» für Tabellen, Aufgaben, Datum und mehr.' }),
      Datum, Status, Erwaehnung, Callout,
      Image.configure({ inline: false, allowBase64: false }),
    ],
    content: inhalt,
    onCreate: ({ editor }) => { basis.current = JSON.stringify(editor.getJSON()) },
    onUpdate: ({ editor }) => {
      // Normalisierungen beim Laden (z.B. Tabellen) sind keine Aenderung der Person
      const j = editor.getJSON(), s = JSON.stringify(j)
      if (s !== basis.current) { basis.current = s; if (Date.now() - start.current > 400) onAenderung(j) }
      pruefeMenue(editor)
    },
    onSelectionUpdate: ({ editor }) => pruefeMenue(editor),
    editorProps: {
      // Dateien in den Text ziehen oder einfuegen: als Anhang hochladen (Bilder erscheinen im Text)
      handleDrop: (_v, ev) => {
        const f = Array.from((ev as DragEvent).dataTransfer?.files ?? [])
        if (!f.length || !onDateien) return false
        ev.preventDefault(); onDateien(f); return true
      },
      handlePaste: (_v, ev) => {
        const f = Array.from(ev.clipboardData?.files ?? [])
        if (!f.length || !onDateien) return false
        ev.preventDefault(); onDateien(f); return true
      },
      handleKeyDown: (_view, ev) => {
        const z = zustand.current
        if (!z.menue || z.eintraege.length === 0) return false
        if (ev.key === 'ArrowDown') { setWahl(w => (w + 1) % z.eintraege.length); return true }
        if (ev.key === 'ArrowUp') { setWahl(w => (w - 1 + z.eintraege.length) % z.eintraege.length); return true }
        if (ev.key === 'Enter' || ev.key === 'Tab') { ausfuehren(z.eintraege[z.wahl]); return true }
        if (ev.key === 'Escape') { setMenue(null); return true }
        return false
      },
    },
  })

  useEffect(() => { editor?.setEditable(bearbeitbar) }, [editor, bearbeitbar])
  useEffect(() => { if (editorRef) editorRef.current = editor }, [editor, editorRef])

  function pruefeMenue(e: TEditor) {
    const { from, empty } = e.state.selection
    if (!empty) { setMenue(null); return }
    const $p = e.state.selection.$from
    const davor = $p.parent.textBetween(Math.max(0, $p.parentOffset - 30), $p.parentOffset, undefined, '\ufffc')
    const m = /(?:^|\s)([/@])([\p{L}\d-]*(?: [\p{L}\d-]*)?)$/u.exec(davor)
    if (!m || (m[1] === '/' && m[2].includes(' '))) { setMenue(null); return }
    const start = from - m[2].length - 1
    const c = e.view.coordsAtPos(from)
    setMenue({ art: m[1] as '/' | '@', abfrage: m[2].toLowerCase(), von: start, bis: from, x: c.left, y: c.bottom + 6 })
    setWahl(0)
  }

  const eintraege: Eintrag[] = !menue || !editor ? [] : menue.art === '/'
    ? BLOECKE.filter(b => b.titel.toLowerCase().includes(menue.abfrage))
    : personen.filter(p => p.name.toLowerCase().includes(menue.abfrage)).slice(0, 8).map(p => ({
        titel: p.name, info: '',
        tun: (e: TEditor) => e.chain().focus().insertContent([{ type: 'mention', attrs: { id: p.id, label: p.name } }, { type: 'text', text: ' ' }]).run(),
      }))
  zustand.current = { menue, wahl, eintraege }

  function ausfuehren(x: Eintrag | undefined) {
    if (!editor || !menue || !x) return
    editor.chain().focus().deleteRange({ from: menue.von, to: menue.bis }).run()
    setMenue(null)
    x.tun(editor)
  }

  if (!editor) return null
  const an = (n: string, a?: any) => editor.isActive(n, a) ? 'an' : ''
  return (
    <>
      {bearbeitbar && (
        <div className="leiste" role="toolbar" aria-label="Formatierung">
          <button className={an('bold')} aria-label="Fett" onClick={() => editor.chain().focus().toggleBold().run()}><b>B</b></button>
          <button className={an('italic')} aria-label="Kursiv" onClick={() => editor.chain().focus().toggleItalic().run()}><i>I</i></button>
          <button className={an('heading', { level: 2 })} onClick={() => editor.chain().focus().toggleHeading({ level: 2 }).run()}>H2</button>
          <button className={an('bulletList')} onClick={() => editor.chain().focus().toggleBulletList().run()}>• Liste</button>
          <button className={an('taskList')} onClick={() => editor.chain().focus().toggleTaskList().run()}>☐ Aufgaben</button>
          <span className="trenner" />
          <button onClick={() => editor.chain().focus().insertTable({ rows: 3, cols: 3, withHeaderRow: true }).run()}>Tabelle</button>
          <button onClick={() => BLOECKE[4].tun(editor)}>Datum</button>
          <button onClick={() => BLOECKE[5].tun(editor)}>Status</button>
          <button aria-label="Erwähnung" onClick={() => editor.chain().focus().insertContent(' @').run()}>@</button>
          <button onClick={() => editor.chain().focus().wrapIn('callout', { art: 'info' }).run()}>Info</button>
          <button onClick={() => editor.chain().focus().wrapIn('callout', { art: 'entscheid' }).run()}>Entscheid</button>
          {onDateien && <button aria-label="Datei oder Bild anhängen" onClick={() => document.getElementById('anhang-waehlen')?.click()}>Datei</button>}
          {editor.isActive('table') && <>
            <span className="trenner" />
            <button onClick={() => editor.chain().focus().addRowAfter().run()}>+ Zeile</button>
            <button onClick={() => editor.chain().focus().addColumnAfter().run()}>+ Spalte</button>
            <button onClick={() => editor.chain().focus().deleteRow().run()}>− Zeile</button>
            <button onClick={() => editor.chain().focus().deleteColumn().run()}>− Spalte</button>
            <button onClick={() => editor.chain().focus().deleteTable().run()}>Tabelle löschen</button>
          </>}
          {editor.isActive('callout') && <button onClick={() => editor.chain().focus().lift('callout').run()}>Kasten entfernen</button>}
          <span className="trenner" />
          <button aria-label="Rückgängig" onClick={() => editor.chain().focus().undo().run()}>↶</button>
          <button aria-label="Wiederholen" onClick={() => editor.chain().focus().redo().run()}>↷</button>
        </div>
      )}
      <EditorContent editor={editor} />
      {menue && eintraege.length > 0 && (
        <div className="popup" role="listbox" style={{ left: Math.min(menue.x, window.innerWidth - 316), ...(menue.y > window.innerHeight - 370 ? { bottom: window.innerHeight - menue.y + 32 } : { top: menue.y }) }}>
          <div className="titel">{menue.art === '/' ? 'Block einfügen' : 'Person erwähnen'}</div>
          {eintraege.map((x, i) => (
            <button key={x.titel} role="option" aria-selected={i === wahl} className={i === wahl ? 'an' : ''}
              onMouseDown={ev => { ev.preventDefault(); ausfuehren(x) }}>
              <span>{x.titel}</span>{x.info && <small>{x.info}</small>}
            </button>
          ))}
        </div>
      )}
    </>
  )
}
