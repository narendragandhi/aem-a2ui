import { LitElement, css, html, nothing, type TemplateResult } from 'lit';
import { customElement, property } from 'lit/decorators.js';

const fields = ['title', 'subtitle', 'description', 'price', 'ctaText'] as const;
type Field = (typeof fields)[number];
type NodeProperties = {
  children?: { explicitList?: unknown[] };
  text?: { literalString?: string };
  label?: { literalString?: string };
  value?: { path?: string };
  url?: { path?: string };
  altText?: { literalString?: string };
  action?: { name?: string };
  usageHint?: string;
  lines?: number;
};

interface Message {
  beginRendering?: { surfaceId: string; root: string };
  surfaceUpdate?: { surfaceId: string; components: { id: string; component: Record<string, NodeProperties> }[] };
  dataModelUpdate?: { surfaceId: string; path: string; contents: { key: string; valueString: string }[] };
}

// /tasks sends a single complete form for the first artifact.
export function suggestionSurface(messages: unknown[]) {
  if (!Array.isArray(messages)) return;
  const batch = messages as Message[];
  const start = batch.find((m) => m?.beginRendering)?.beginRendering;
  if (!start?.surfaceId || !start.root) return;
  const nodes = new Map<string, Record<string, NodeProperties>>();
  const values = new Map<string, string>();
  for (const message of batch) {
    const tree = message?.surfaceUpdate;
    const model = message?.dataModelUpdate;
    if (tree?.surfaceId === start.surfaceId && Array.isArray(tree.components)) {
      for (const node of tree.components) {
        if (node?.id && node.component) nodes.set(node.id, node.component);
      }
    }
    if (model?.surfaceId === start.surfaceId && model.path === 'suggestion' && Array.isArray(model.contents)) {
      for (const item of model.contents) {
        if (typeof item?.valueString === 'string') values.set(item.key, item.valueString);
      }
    }
  }
  if (nodes.has(start.root) && values.has('title')) return { root: start.root, nodes, values };
}

@customElement('suggestion-surface')
export class SuggestionSurface extends LitElement {
  @property({ attribute: false }) surface?: ReturnType<typeof suggestionSurface>;
  @property() imageUrl = '';

  @property({ type: Boolean }) inline = false;

  static styles = css`
    :host([inline]) form { border: 0; padding: 0; }
    :host([inline]) div { gap: 16px; }
    :host([inline]) label { font-weight: 600; font-size: 13px; }
    :host([inline]) input, :host([inline]) textarea {
      font-weight: 400; font-size: 15px; line-height: 1.4;
      border-color: #b9c3bf; padding: 10px; resize: vertical;
    }
    form {
      padding: 16px;
      border: 1px solid #9996;
      border-radius: 10px;
    }
    div,
    label {
      display: grid;
      gap: 8px;
      min-width: 0;
    }
    .row {
      display: flex;
      flex-wrap: wrap;
    }
    h2 {
      margin: 0;
      font-size: 16px;
    }
    img {
      width: 100%;
      max-height: 150px;
      object-fit: cover;
    }
    input,
    textarea,
    button {
      font: inherit;
      color: inherit;
      background: transparent;
      border: 1px solid #888;
      border-radius: 5px;
      padding: 8px;
      min-width: 0;
    }
    button {
      cursor: pointer;
    }
    button[type='submit'] {
      background: #1267c4;
      color: white;
      border-color: transparent;
    }
  `;

  private apply(event: SubmitEvent) {
    event.preventDefault();
    if (this.inline) return;
    const form = new FormData(event.currentTarget as HTMLFormElement);
    const edits: Partial<Record<Field, string>> = {};
    for (const key of fields) {
      const value = form.get(key);
      if (typeof value === 'string' && value !== this.surface?.values.get(key)) edits[key] = value;
    }
    this.dispatchEvent(new CustomEvent('apply-edits', { detail: edits }));
  }

  private edit(event: Event) {
    const target = event.target;
    if (!this.inline || !(target instanceof HTMLInputElement || target instanceof HTMLTextAreaElement)) return;
    if (!fields.some(field => field === target.name)) return;
    this.dispatchEvent(new CustomEvent('field-change', {detail: {key: target.name, value: target.value}}));
  }

  render() {
    const surface = this.surface;
    if (!surface) return nothing;
    const seen = new Set<string>();
    const draw = (id: unknown): TemplateResult | typeof nothing => {
      if (typeof id !== 'string' || seen.has(id) || seen.size >= 100) return nothing;
      seen.add(id);
      const node = surface.nodes.get(id);
      if (!node) return nothing;
      const children = (node.Column ?? node.Row)?.children?.explicitList;
      if (Array.isArray(children)) return html`<div class=${node.Row ? 'row' : ''}>${children.map(draw)}</div>`;
      if (node.Text) {
        const text = node.Text.text?.literalString;
        return node.Text.usageHint === 'h2' ? html`<h2>${text}</h2>` : html`<span>${text}</span>`;
      }
      if (node.Image?.url?.path === '/suggestion/imageUrl') {
        const url = this.imageUrl || surface.values.get('imageUrl');
        if (url && /^(https?:\/\/|\/(?!\/))/.test(url))
          return html`<img src=${url} alt=${node.Image.altText?.literalString ?? ''} />`;
      }
      if (node.TextField) {
        const field = node.TextField;
        const key = fields.find((name) => field.value?.path === '/suggestion/' + name);
        if (!key) return nothing;
        const value = surface.values.get(key) ?? '';
        return html`<label
          >${field.label?.literalString}${
            field.lines && field.lines > 1
              ? html`<textarea name=${key} rows=${field.lines} .value=${value}></textarea>`
              : html`<input name=${key} ?required=${key === 'title'} .value=${value} />`
          }</label
        >`;
      }
      const action = node.Button?.action?.name;
      const label = node.Button?.label?.literalString;
      if (action === 'apply_suggestion') return html`<button type="submit">${label}</button>`;
      if (action === 'regenerate')
        return html`<button type="button" @click=${() => this.dispatchEvent(new Event('regenerate'))}>
          ${label}
        </button>`;
      return nothing;
    };
    return html`<form @input=${this.edit} @submit=${this.apply}>${draw(surface.root)}</form>`;
  }
}
