import { createServer } from 'node:http';
import { expect, test } from '@playwright/test';

test('WKND brief to verified Author page and app approval', async ({ page, request }) => {
  test.skip(process.env.A2UI_TEST_DRAFT !== '1', 'Requires local Author draft testing');
  const author = 'http://localhost:4502';
  expect((await (await request.get('http://localhost:10003/aem/health')).json()).authorUrl).toBe(author);
  const headers = {
    Authorization: 'Basic ' + Buffer.from(process.env.AEM_TEST_AUTH || 'admin:admin').toString('base64'),
  };
  await page.route('**/*', (route) =>
    ['localhost', '127.0.0.1'].includes(new URL(route.request().url()).hostname) ? route.continue() : route.abort(),
  );
  const panel = createServer((_, res) => {
    res.setHeader('Content-Type', 'text/html');
    res.end('<iframe width="1350" height="940" src="http://localhost:5173/?campaign=1"></iframe>');
  });
  await new Promise<void>((resolve, reject) => panel.once('error', reject).listen(9080, 'localhost', resolve));
  try {
    await page.goto('http://localhost:9080/panel', { waitUntil: 'domcontentloaded' });
  } finally {
    panel.close();
  }
  const app = page.frameLocator('iframe');
  const tiles = app.locator('.tile');
  await tiles.nth(2).click();
  await expect
    .poll(() => app.locator('.hero img').evaluate((img: HTMLImageElement) => img.naturalWidth))
    .toBeGreaterThan(0);
  if (process.env.A2UI_SCREENSHOT) await page.screenshot({ path: '/tmp/wknd.png' });
  await app.getByText('Generate campaign').click();
  const title = app.locator('input[name=title]');
  await expect(title).toBeVisible({ timeout: 90000 });
  const context = (path: string) =>
    page.evaluate(
      (path) =>
        document
          .querySelector('iframe')!
          .contentWindow!.postMessage({ type: 'ue-event', data: { path } }, 'http://localhost:5173'),
      path,
    );
  await context('/content/other/en');
  await expect(app.getByText('Use editor page')).toHaveCount(0);
  await context('/content/wknd/us/en/adventures/jcr:content/root');
  await app.getByText('Use editor page').click();
  await expect(app.getByLabel('Parent page')).toHaveValue('/content/wknd/us/en/adventures');
  await app.getByLabel('Parent page').fill('/content/wknd/us/en');
  await title.fill('Guaranteed hiking');
  await app.getByText('Check brand').click();
  await expect(app.locator('.checks')).toContainText('Edits needed');
  await expect(app.getByText('Create draft')).toHaveCount(0);
  const name = 'A2UI campaign ' + Date.now();
  await title.fill(name);
  await expect(app.locator('article h1')).toHaveText(name);
  await app.locator('.tabs button').nth(1).click();
  await tiles.nth(2).click();
  await app.getByText('Check brand').click();
  const response = page.waitForResponse(
    (r) => r.url().endsWith('/campaigns/submit') && r.request().method() === 'POST',
  );
  await app.getByText('Create draft').click();
  const result = await response;
  const data = await result.json();
  expect(data.path, JSON.stringify(data)).toMatch(/^\/content\/wknd\/us\/en\/a2ui-[a-f0-9-]+$/);
  const url = author + data.path;
  expect((await (await request.get(url + '/jcr:content.json', { headers, timeout: 45000 })).json())['jcr:title']).toBe(name);
  try {
    expect(data.review.status).toBe('PENDING_REVIEW');
    const sections = result.request().postDataJSON().sections;
    const html = await (await request.get(url + '.html?wcmmode=disabled', { headers, timeout: 45000 })).text();
    const rendered = await page.evaluate(
      (html) =>
        Array.from(new DOMParser().parseFromString(html, 'text/html').querySelectorAll('.cmp-teaser'), (el) => ({
          title: el.querySelector('.cmp-teaser__title')?.textContent?.trim(),
          image: !!el.querySelector('img'),
          link: el.querySelector('.cmp-teaser__action-link')?.getAttribute('href'),
        })),
      html,
    );
    expect(rendered).toEqual(sections.map((s: any) => ({ title: s.title, image: true, link: s.ctaUrl })));
    for (const [i, s] of sections.entries()) {
      const node = url + '/jcr:content/root/container/teaser' + (i ? '_' + i : '') + '.json';
      expect((await (await request.get(node, { headers, timeout: 45000 })).json()).fileReference).toBe(s.imageUrl);
    }
    await app.locator('review-panel sp-button, review-panel button').filter({ hasText: 'Approve' }).first().click();
    await expect(app.locator('review-panel .status-approved')).toBeVisible();
  } finally {
    expect((await request.delete(url, { headers, timeout: 45000 })).ok()).toBeTruthy();
    expect((await request.get(url + '.json', { headers, timeout: 45000 })).status()).toBe(404);
  }
});
