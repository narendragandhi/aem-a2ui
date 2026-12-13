import { expect, fixture, html, oneEvent } from '@open-wc/testing';
import { suggestionSurface, SuggestionSurface } from './suggestion-surface.js';

const surfaceId = 'suggestion_1';
const messages = [
  { beginRendering: { surfaceId, root: 'root' } },
  {
    surfaceUpdate: {
      surfaceId,
      components: [
        { id: 'root', component: { Column: { children: { explicitList: ['root', 'field', 'review', 'actions'] } } } },
        {
          id: 'field',
          component: { TextField: { label: { literalString: 'Title' }, value: { path: '/suggestion/title' } } },
        },
        { id: 'review', component: { Text: { text: { literalString: 'Needs review' } } } },
        { id: 'actions', component: { Row: { children: { explicitList: ['save', 'retry', 'unknown'] } } } },
        ...['apply_suggestion', 'regenerate', 'publish'].map((name, i) => ({
          id: ['save', 'retry', 'unknown'][i],
          component: { Button: { label: { literalString: name }, action: { name } } },
        })),
      ],
    },
  },
  ...[surfaceId, 'other'].map((id) => ({
    dataModelUpdate: { surfaceId: id, path: 'suggestion', contents: [{ key: 'title', valueString: id }] },
  })),
];

describe('Suggestion surface', () => {
  it('ignores incomplete surfaces and artifact-only responses', () => {
    expect(suggestionSurface([])).to.equal(undefined);
    expect(suggestionSurface(messages.slice(0, 2))).to.equal(undefined);
  });

  it('binds one surface, tolerates cycles and dispatches only supported actions', async () => {
    const el = await fixture<SuggestionSurface>(
      html`<suggestion-surface .surface=${suggestionSurface(messages)}></suggestion-surface>`,
    );
    const root = el.shadowRoot!;
    expect(root.textContent).to.contain('Needs review');
    const field = root.querySelector('input')!;
    expect(field.value).to.equal(surfaceId);
    field.value = 'Changed';
    const buttons = root.querySelectorAll('button');
    expect(buttons.length).to.equal(2);
    const applied = oneEvent(el, 'apply-edits');
    buttons[0].click();
    expect((await applied).detail).to.deep.equal({ title: 'Changed' });
    const retry = oneEvent(el, 'regenerate');
    buttons[1].click();
    await retry;
  });
});
