import { LitElement, css, html, nothing } from 'lit';
import { customElement, property, state } from 'lit/decorators.js';
import { keyed } from 'lit/directives/keyed.js';
import { suggestionSurface } from './suggestion-surface.js';
import './review-panel.js';
import './review-comments.js';
import type { Review } from '../lib/types.js';

interface Asset {
  path: string;
  name: string;
  title: string;
}
interface Section {
  role: string;
  destination: string;
  surface: NonNullable<ReturnType<typeof suggestionSurface>>;
  asset: Asset;
}
interface Report {
  brand: string;
  passed: boolean;
  checks: Array<{ score: number; issues: Array<{ severity: string; message: string }> }>;
  editor?: string;
  preview?: string;
  path?: string;
  review?: Review;
  error?: string;
}

const brief =
  'Create a summer hiking campaign for WKND. Invite weekend hikers to explore trails, pack light and plan their next walk.';
const parent = '/content/wknd/us/en';
const editorOrigin =
  (import.meta as ImportMeta & { env?: Record<string, string> }).env?.VITE_UE_PANEL_ORIGIN || 'http://localhost:9080';
const destinations = [
  ['Adventures', parent + '/adventures.html'],
  ['Magazine', parent + '/magazine.html'],
  ['WKND home', parent + '.html'],
];

@customElement('campaign-studio')
export class CampaignStudio extends LitElement {
  @property() agent = 'http://localhost:10003';
  @state() private brief = brief;
  @state() private author = '';
  @state() private search = 'hiking';
  @state() private sections: Section[] = [];
  @state() private assets: Asset[] = [];
  @state() private index = 0;
  @state() private busy = '';
  @state() private error = '';
  @state() private report?: Report;
  @state() private comments?: Review;
  @state() private target = parent;
  @state() private context = '';
  @state() private seconds = 0;
  @state() private baseline = '';
  private started = 0;

  connectedCallback() {
    super.connectedCallback();
    window.addEventListener('message', this.handleContext);
    void this.loadAssets();
    void this.request('/aem/health')
      .then(({ authorUrl }) => {
        const url = new URL(authorUrl);
        if (['http:', 'https:'].includes(url.protocol)) this.author = url.origin;
      })
      .catch(() => {
        this.author = '';
      });
  }

  disconnectedCallback() {
    super.disconnectedCallback();
    window.removeEventListener('message', this.handleContext);
  }

  private handleContext = (event: MessageEvent) => {
    if (
      window.parent === window ||
      event.source !== window.parent ||
      event.origin !== editorOrigin ||
      event.data?.type !== 'ue-event' ||
      this.report?.path
    )
      return;
    const data = event.data.data;
    const path = data?.pagePath ?? data?.path ?? data?.resource;
    if (typeof path !== 'string') return;
    const page = path
      .replace(/^urn:aemconnection:/, '')
      .split('/jcr:content')[0]
      .replace(/\.html$/, '');
    if (/^\/content\/wknd\/[\w-]+(?:\/[\w-]+)+$/.test(page)) this.context = page;
  };

  private async request(path: string, body?: unknown) {
    const res = await fetch(
      this.agent + path,
      body
        ? {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(body),
          }
        : {},
    );
    const result = await res.json();
    if (!res.ok) {
      if (result.checks) this.report = result;
      throw new Error(result.error || 'Check the highlighted brand issues before submitting.');
    }
    return result;
  }

  private async run(label: string, action: () => Promise<void>) {
    if (this.busy) return;
    this.busy = label;
    this.error = '';
    try {
      await action();
    } catch (err) {
      this.error = err instanceof Error ? err.message : 'Could not reach the agent.';
    } finally {
      this.busy = '';
    }
  }

  private loadAssets() {
    return this.run('Searching WKND assets…', async () => {
      const term = this.search.trim().toLowerCase();
      const result = await this.request('/dam/search?type=image&q=' + encodeURIComponent(term));
      const assets: Asset[] = result.assets.filter((asset: Asset) =>
        /^\/content\/dam\/wknd(?:-shared)?\/(?:[\w-]+\/)*[\w.-]+\.(jpe?g|png|webp)$/i.test(asset.path),
      );
      if (!assets.length) throw new Error('No WKND images found. Try a different search or check Author.');
      this.assets = assets.sort((a, b) => Number(b.path.includes(term)) - Number(a.path.includes(term)));
    });
  }

  private image(asset: Asset, large = false) {
    return (
      this.agent +
      '/dam/proxy?path=' +
      encodeURIComponent(asset.path) +
      (large ? '&rendition=cq5dam.web.1280.1280.jpeg' : '')
    );
  }

  private generate() {
    this.started = performance.now();
    return this.run('Writing the campaign…', async () => {
      const { surfaces } = await this.request('/campaigns/generate', { prompt: this.brief.trim() });
      this.sections = surfaces.map((item: { role: string; destination: string; messages: unknown[] }, i: number) => {
        const surface = suggestionSurface(item.messages);
        if (!surface) throw new Error('Incomplete editing form. Generate a new campaign.');
        return { surface, role: item.role, destination: item.destination, asset: this.assets[i % this.assets.length] };
      });
      this.report = undefined;
      this.index = 0;
    });
  }

  private changeSection(change: Partial<Section>) {
    if (this.busy || this.report?.path) return;
    this.sections = this.sections.map((s, i) => (i === this.index ? { ...s, ...change } : s));
    this.report = undefined;
    this.error = '';
  }

  private edit(e: CustomEvent<{ key: string; value: string }>) {
    if (this.busy || this.report?.path) return;
    const surface = this.sections[this.index].surface;
    surface.values.set(e.detail.key, e.detail.value);
    this.changeSection({});
  }

  private check(submit = false) {
    if (submit && (!this.report?.passed || this.report.path)) return;
    return this.run(submit ? 'Verifying the page in Author…' : 'Checking copy and assets…', async () => {
      const sections = this.sections.map((s) => ({
        ...Object.fromEntries(s.surface.values),
        componentType: 'teaser',
        imageUrl: s.asset.path,
        ctaUrl: s.destination,
      }));
      this.report = await this.request('/campaigns/' + (submit ? 'submit' : 'check'), {
        sections,
        parent: this.target,
      });
      if (submit) this.seconds = Math.round((performance.now() - this.started) / 1000);
    });
  }

  private link(section?: Section) {
    const label = section?.surface.values.get('ctaText') ?? 'Explore adventures';
    const path = section?.destination ?? destinations[0][1];
    return this.author && destinations.some(([, url]) => url === path)
      ? html`<a target="_blank" rel="noopener" href=${this.author + path + '?wcmmode=disabled'}>${label} ↗</a>`
      : label;
  }

  private renderAssets() {
    return html`<label for="search">WKND assets</label>
      <form
        class="row"
        @submit=${(e: Event) => {
        e.preventDefault();
        void this.loadAssets();
      }}
      >
        <input
          id="search"
          type="search"
          .value=${this.search}
          @input=${(e: Event) => (this.search = (e.target as HTMLInputElement).value)}
        />
        <button class="outline">Search</button>
      </form>
      <div class="assets">
        ${this.assets.map(
        (asset, i) =>
          html` <button
            class="tile"
            type="button"
            title=${asset.path}
            aria-label=${asset.name}
            aria-pressed=${this.sections[this.index]?.asset.path === asset.path || (!this.sections.length && i === 0)}
            @click=${() => (this.sections.length ? this.changeSection({ asset }) : (this.assets = [asset, ...this.assets.filter((a) => a !== asset)]))}
          >
            <img src=${this.image(asset)} loading="lazy" alt=${asset.title} />
          </button>`,
      )}
      </div>
      <small>${this.sections[this.index]?.asset.name || this.assets[0]?.name}</small>`;
  }

  private renderEditor(section: Section) {
    return html`<div class="row">
        <h2>Edit section</h2>
        <button
          class="text"
          @click=${() => {
            if (confirm('Discard these sections and return to your brief?')) {
              this.sections = [];
              this.report = undefined;
              this.error = '';
            }
          }}
        >
          Change brief
        </button>
      </div>
      <div class="tabs">
        ${this.sections.map((s, i) => html`<button aria-pressed=${this.index === i} @click=${() => (this.index = i)}>${i + 1} · ${s.role}</button>`)}
      </div>
      ${keyed(section.surface, html`<suggestion-surface ?inert=${!!this.busy} inline .surface=${section.surface} @field-change=${this.edit}></suggestion-surface>`)}
      <label
        >Destination<select
          .value=${section.destination}
          @change=${(e: Event) => this.changeSection({ destination: (e.target as HTMLSelectElement).value })}
        >
          ${destinations.map(([title, url]) => html`<option value=${url} ?selected=${url === section.destination}>${title}</option>`)}
        </select></label
      >
      ${this.renderAssets()}
      <label
        >Parent page<input
          .value=${this.target}
          @input=${(e: Event) => {
      this.target = (e.target as HTMLInputElement).value;
      this.changeSection({});
    }}
      /></label>
      ${
      this.context && this.target !== this.context
        ? html`<button
            class="text"
            @click=${() => {
              this.target = this.context;
              this.changeSection({});
            }}
          >
            Use editor page · ${this.context}
          </button>`
        : nothing
    }
      ${
      this.report
        ? html`<section class="checks">
            <strong>${this.report.brand} · ${this.report.passed ? 'No blocking issues' : 'Edits needed'}</strong>
            ${this.report.checks.map(
        (check, i) =>
          html`<button class="text" @click=${() => (this.index = i)}>
              ${i + 1}. ${this.sections[i].role} · ${check.score}/100
            </button>
            ${check.issues.map((issue) => html`<small>${issue.severity} · ${issue.message}</small>`)}`,
      )}
          </section>`
        : nothing
    }
      ${
      this.report?.passed
        ? html`<small>Creates an unpublished WKND page and opens a review in this app.</small>
            <button class="primary" @click=${() => this.check(true)}>Create draft &amp; submit for review →</button>`
        : html`<button class="primary" @click=${() => this.check()}>Check brand &amp; assets →</button>`
    }`;
  }

  private renderReceipt(report: Report) {
    const review = report.review;
    const baseline = Number(this.baseline) * 60;
    return html`<h2>${review ? 'Submitted for review' : 'Draft saved'}</h2>
      <p>Unpublished · ${report.path}</p>
      <a class="primary" target="_blank" rel="noopener" href=${report.preview}>View rendered page ↗</a>
      <a target="_blank" rel="noopener" href=${report.editor}>Open in AEM Author ↗</a>
      ${
        review
          ? html`<div class="checks">
                <strong>${this.seconds}s from generation to review</strong>
                <label
                  >Manual time for this task (minutes)<input
                    min="0"
                    step="any"
                    type="number"
                    @input=${(e: Event) => (this.baseline = (e.target as HTMLInputElement).value)}
                /></label>
                ${baseline > 0 ? html`<small>This run was ${Math.abs(baseline - this.seconds).toFixed(0)}s ${baseline >= this.seconds ? 'faster' : 'slower'} than your entry.</small>` : nothing}
              </div>
              <review-panel
                .contentId=${review.contentId}
                .content=${review.content}
                @open-comments=${(e: CustomEvent) => (this.comments = e.detail.review)}
              ></review-panel>
              <review-comments
                .open=${!!this.comments}
                .review=${this.comments || null}
                @close=${() => (this.comments = undefined)}
              ></review-comments>`
          : nothing
      }
      <a href="?campaign=1">Start another campaign</a>`;
  }

  render() {
    const saved = this.report?.path;
    const section = this.sections[this.index];
    const hero = this.sections[0];
    const cover = hero?.asset || this.assets[0];
    return html`<header><b>WKND</b><strong>Campaign studio</strong><a href="./">All tools ↗</a></header>
      <main>
        <aside>
          <div class="step">${saved ? '03 / Review' : section ? '02 / Compose' : '01 / Brief'}</div>
          <fieldset ?disabled=${!!this.busy}>
            ${
            saved
              ? this.renderReceipt(this.report!)
              : section
                ? this.renderEditor(section)
                : html` <h2>Build a landing page</h2>
                    <label
                      >Campaign brief<textarea
                        rows="5"
                        .value=${this.brief}
                        @input=${(e: Event) => (this.brief = (e.target as HTMLTextAreaElement).value)}
                      ></textarea>
                    </label>
                    ${this.renderAssets()}
                    <button
                      class="primary"
                      ?disabled=${!this.assets.length || !this.brief.trim()}
                      @click=${this.generate}
                    >
                      Generate campaign →
                    </button>
                    <small>Choose a cover image. You can change each section before review.</small>`
          }
          </fieldset>
          <div role="status">${this.busy}</div>
          ${this.error ? html`<p role="alert">${this.error}</p>` : nothing}
        </aside>
        <article>
          <div class="row">
            <strong>${section ? 'Page preview' : 'Sample layout'}</strong
            ><small>${section ? this.sections.length + ' sections · WKND teasers' : 'Summer hiking'}</small>
          </div>
          <div class="paper">
            <div class="hero">
              ${cover ? html`<img src=${this.image(cover, true)} alt=${cover.title} />` : nothing}
              <div>
                <span>${hero?.surface.values.get('subtitle') ?? 'WKND Adventures'}</span>
                <h1>${hero?.surface.values.get('title') ?? 'A summer on foot'}</h1>
                <p>
                  ${hero?.surface.values.get('description') ?? 'Follow the trail past the last switchback and find a new view for the weekend.'}
                </p>
                <mark>${this.link(hero)}</mark>
              </div>
            </div>
            ${this.sections.slice(1).map(
            (s, i) =>
              html`<section class="story">
                <img src=${this.image(s.asset, true)} alt=${s.asset.title} />
                <div>
                  <span>0${i + 2} / ${s.role}</span>
                  <h2>${s.surface.values.get('title')}</h2>
                  <p>${s.surface.values.get('description')}</p>
                  <strong>${this.link(s)}</strong> ${
                saved
                  ? nothing
                  : html`<button
                      class="text"
                      @click=${() => {
                        this.index = i + 1;
                        this.shadowRoot?.querySelector('aside')?.scrollIntoView();
                      }}
                    >
                      Edit section
                    </button>`
              }
                </div>
              </section>`,
          )}
          </div>
        </article>
      </main>`;
  }

  static styles = css`
    :host {
      display: block;
      min-height: 100vh;
      background: #eef1ee;
      color: #192f28;
      font:
        15px/1.45 system-ui,
        sans-serif;
    }
    * {
      box-sizing: border-box;
    }
    header,
    main,
    .row,
    .tabs {
      display: flex;
      align-items: center;
      gap: 14px;
    }
    header {
      background: #142c24;
      color: white;
      padding: 16px 4vw;
    }
    header b {
      font: 900 28px Arial;
      letter-spacing: -2px;
      color: #ffdf58;
    }
    a {
      color: inherit;
    }
    header a {
      margin-left: auto;
      font-size: 13px;
    }
    main {
      align-items: start;
      max-width: 1540px;
      margin: auto;
      padding: 32px 4vw;
      gap: 32px;
    }
    aside,
    article {
      min-width: 0;
      overflow-wrap: anywhere;
    }
    aside {
      width: 370px;
      max-width: 100%;
      background: white;
      padding: 24px;
      border: 1px solid #dce2df;
      border-radius: 14px;
    }
    article {
      flex: 1;
    }
    .paper {
      background: white;
      border-radius: 12px;
      overflow: hidden;
      box-shadow: 0 8px 30px #152f2510;
      margin-top: 14px;
    }
    fieldset,
    .checks {
      display: grid;
      gap: 16px;
      border: none;
      margin: 0;
      min-width: 0;
      padding: 0;
    }
    .checks {
      background: #eff6ef;
      padding: 14px;
      gap: 8px;
    }
    h2 {
      font-size: 23px;
      letter-spacing: -0.7px;
      line-height: 1.15;
      margin: 0;
    }
    .row {
      justify-content: space-between;
      gap: 8px;
    }
    label {
      display: grid;
      gap: 6px;
      font-size: 13px;
      font-weight: 600;
    }
    input,
    select,
    textarea {
      min-width: 0;
      width: 100%;
      padding: 10px;
      background: white;
      color: inherit;
      border: 1px solid #b9c3bf;
      border-radius: 6px;
      font-family: inherit;
      font-size: 15px;
      font-weight: 400;
      line-height: 1.45;
    }
    textarea {
      resize: vertical;
    }
    button,
    .primary {
      background: #edf1ed;
      cursor: pointer;
      color: inherit;
      border: none;
      font: 600 13px system-ui;
      padding: 10px 12px;
      border-radius: 6px;
    }
    .primary {
      background: #174b38;
      color: white;
      font-size: 15px;
      text-align: center;
      text-decoration: none;
      padding: 14px;
    }
    form button {
      flex: none;
    }
    mark a {
      text-decoration: none;
    }
    button:hover,
    .primary:hover {
      filter: brightness(0.92);
    }
    button:disabled {
      opacity: 0.5;
      cursor: wait;
    }
    .text {
      background: none;
      text-decoration: underline;
      text-align: left;
      padding: 4px 0;
    }
    .tabs {
      gap: 5px;
      flex-wrap: wrap;
    }
    .tabs button {
      padding: 8px;
    }
    .tabs [aria-pressed='true'] {
      background: #174b38;
      color: white;
    }
    small {
      color: #52675d;
      font-size: 13px;
    }
    .step,
    span {
      text-transform: uppercase;
      font-size: 11px;
      letter-spacing: 1.6px;
      font-weight: 750;
    }
    .step {
      color: #387257;
      margin-bottom: 12px;
    }
    .assets {
      display: grid;
      grid-template-columns: repeat(4, minmax(0, 1fr));
      grid-auto-rows: 68px;
      gap: 8px;
      max-height: 153px;
      overflow: auto;
      padding: 4px;
    }
    .tile {
      padding: 0;
      width: 100%;
      height: 100%;
      overflow: hidden;
    }
    .tile[aria-pressed='true'] {
      outline: 3px solid #227550;
      outline-offset: 1px;
    }
    img {
      display: block;
      width: 100%;
      height: 100%;
      object-fit: cover;
    }
    .hero {
      min-height: 450px;
      position: relative;
      display: flex;
      align-items: end;
      background: #19362e;
      color: white;
    }
    .hero img {
      position: absolute;
      inset: 0;
    }
    .hero div {
      position: relative;
      padding: 110px 6% 7%;
      width: 100%;
      background: linear-gradient(transparent, #071512e8);
    }
    h1 {
      font: 500 clamp(44px, 5vw, 80px)/0.99 Georgia;
      letter-spacing: -2px;
      margin: 15px 0;
    }
    .hero p {
      max-width: 52ch;
      font-size: 17px;
    }
    mark {
      display: inline-block;
      background: #ffdf58;
      padding: 12px 18px;
      font-weight: bold;
      color: #17251c;
      margin-top: 8px;
    }
    .story {
      display: grid;
      grid-template-columns: 40% 1fr;
      padding: 5%;
      gap: 6%;
      align-items: center;
    }
    .story img {
      aspect-ratio: 1.45;
    }
    .story h2 {
      margin-top: 10px;
      font: 500 32px/1.08 Georgia;
    }
    .story button {
      display: block;
      margin-top: 12px;
    }
    [role='status']:not(:empty) {
      margin-top: 12px;
      font-weight: 600;
    }
    [role='alert'] {
      color: #a9271e;
    }
    @media (max-width: 850px) {
      main {
        flex-direction: column;
        padding: 15px;
        gap: 20px;
      }
      aside,
      article {
        width: 100%;
      }
      .story {
        display: block;
      }
      .story img {
        margin-bottom: 15px;
      }
      .hero {
        min-height: 340px;
      }
      header {
        gap: 10px;
      }
      header strong {
        font-size: 13px;
      }
      aside {
        padding: 16px;
      }
    }
  `;
}
