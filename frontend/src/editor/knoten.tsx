import { Node, mergeAttributes } from '@tiptap/core'
import { NodeViewContent, NodeViewProps, NodeViewWrapper, ReactNodeViewRenderer } from '@tiptap/react'
import { datumCH } from '../api'

// Datum: Inline-Chip, im Bearbeitungsmodus mit Datumsauswahl
function DatumAnsicht({ node, updateAttributes, editor }: NodeViewProps) {
  const d: string = node.attrs.datum ?? ''
  return (
    <NodeViewWrapper as="span" className="datum-chip" contentEditable={false}>
      <svg width="12" height="12" viewBox="0 0 16 16" aria-hidden="true"><path d="M3 4h10v9H3z M3 7h10 M6 2v3 M10 2v3" fill="none" stroke="currentColor" strokeWidth="1.6" /></svg>
      {editor.isEditable
        ? <input type="date" aria-label="Datum" value={d} onChange={e => updateAttributes({ datum: e.target.value })} />
        : <span>{datumCH(d)}</span>}
    </NodeViewWrapper>
  )
}

export const Datum = Node.create({
  name: 'datum', group: 'inline', inline: true, atom: true, selectable: true,
  addAttributes() { return { datum: { default: new Date().toISOString().slice(0, 10) } } },
  parseHTML() { return [{ tag: 'span[data-datum]', getAttrs: el => ({ datum: (el as HTMLElement).dataset.datum }) }] },
  renderHTML({ node }) { return ['span', { 'data-datum': node.attrs.datum, class: 'datum-chip' }, datumCH(node.attrs.datum)] },
  renderText({ node }) { return datumCH(node.attrs.datum) },
  addNodeView() { return ReactNodeViewRenderer(DatumAnsicht) },
})

export const STATUS: Record<string, string> = { OFFEN: 'OFFEN', IN_ARBEIT: 'IN ARBEIT', ERLEDIGT: 'ERLEDIGT', BLOCKIERT: 'BLOCKIERT' }

function StatusAnsicht({ node, updateAttributes, editor }: NodeViewProps) {
  const w: string = node.attrs.wert ?? 'OFFEN'
  return (
    <NodeViewWrapper as="span" contentEditable={false}>
      {editor.isEditable
        ? <select aria-label="Status" className={`status-chip status-${w}`} value={w} onChange={e => updateAttributes({ wert: e.target.value })}>
            {Object.entries(STATUS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        : <span className={`status-chip status-${w}`}>{STATUS[w] ?? w}</span>}
    </NodeViewWrapper>
  )
}

export const Status = Node.create({
  name: 'status', group: 'inline', inline: true, atom: true, selectable: true,
  addAttributes() { return { wert: { default: 'OFFEN' } } },
  parseHTML() { return [{ tag: 'span[data-status]', getAttrs: el => ({ wert: (el as HTMLElement).dataset.status }) }] },
  renderHTML({ node }) { return ['span', { 'data-status': node.attrs.wert, class: `status-chip status-${node.attrs.wert}` }, STATUS[node.attrs.wert] ?? node.attrs.wert] },
  renderText({ node }) { return STATUS[node.attrs.wert] ?? node.attrs.wert },
  addNodeView() { return ReactNodeViewRenderer(StatusAnsicht) },
})

// Erwaehnung: @Person als Chip (Auswahl ueber das @-Menue)
export const Erwaehnung = Node.create({
  name: 'mention', group: 'inline', inline: true, atom: true, selectable: true,
  addAttributes() { return { id: { default: '' }, label: { default: '' } } },
  parseHTML() { return [{ tag: 'span[data-mention]', getAttrs: el => ({ id: (el as HTMLElement).dataset.id, label: (el as HTMLElement).dataset.label }) }] },
  renderHTML({ node, HTMLAttributes }) {
    return ['span', mergeAttributes(HTMLAttributes, { 'data-mention': '', 'data-id': node.attrs.id, 'data-label': node.attrs.label, class: 'erwaehnung' }), '@' + node.attrs.label]
  },
  renderText({ node }) { return '@' + node.attrs.label },
})

const SYMBOL: Record<string, string> = { info: 'i', warnung: '!', entscheid: '✓' }
const NAME: Record<string, string> = { info: 'Info', warnung: 'Warnung', entscheid: 'Entscheid' }

function CalloutAnsicht({ node }: NodeViewProps) {
  const art: string = node.attrs.art
  return (
    <NodeViewWrapper className={`callout ${art}`} data-callout={art}>
      <span className="symbol" contentEditable={false} aria-label={NAME[art]}>{SYMBOL[art] ?? 'i'}</span>
      <NodeViewContent />
    </NodeViewWrapper>
  )
}

export const Callout = Node.create({
  name: 'callout', group: 'block', content: 'block+', defining: true,
  addAttributes() { return { art: { default: 'info' } } },
  parseHTML() { return [{ tag: 'div[data-callout]', getAttrs: el => ({ art: (el as HTMLElement).dataset.callout }) }] },
  renderHTML({ node, HTMLAttributes }) { return ['div', mergeAttributes(HTMLAttributes, { 'data-callout': node.attrs.art, class: `callout ${node.attrs.art}` }), 0] },
  addNodeView() { return ReactNodeViewRenderer(CalloutAnsicht) },
})
