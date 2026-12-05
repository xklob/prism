import { test } from 'node:test';
import assert from 'node:assert/strict';
import { startController } from '../src/server.ts';

test('the dashboard loads its design files from the controller and from nowhere else', async t => {
  const server = await startController({ udpPort: 0, httpPort: 0, host: '127.0.0.1' });
  t.after(() => server.close());
  const page = await fetch(new URL('/', server.dashboardUrl));
  assert.equal(page.status, 200);
  const html = await page.text();
  assert.doesNotMatch(html, /https?:\/\//);
  const links = [...html.matchAll(/(?:src|href)="\.\/([^"]+)"/g)].map(match => match[1]!);
  for (const expected of ['assets/standard.css', 'assets/controls.css', 'assets/theme-init.js', 'assets/theme.js', 'assets/konami.js', 'app.js']) {
    assert.ok(links.includes(expected), expected);
  }
  for (const link of links) {
    const response = await fetch(new URL('/' + link, server.dashboardUrl));
    assert.equal(response.status, 200, link);
    assert.ok((await response.arrayBuffer()).byteLength > 0, link);
  }
  // standard.css names the font relative to itself.
  const font = await fetch(new URL('/assets/fonts/space-grotesk-latin.woff2', server.dashboardUrl));
  assert.equal(font.status, 200);
  assert.equal(font.headers.get('content-type'), 'font/woff2');
  // Only the listed files are served. Everything else still needs the launch token.
  assert.equal((await fetch(new URL('/assets/missing.css', server.dashboardUrl))).status, 403);
  assert.equal((await fetch(new URL('/assets/fonts/', server.dashboardUrl))).status, 403);
  assert.equal((await fetch(new URL('/assets/index.html', server.dashboardUrl))).status, 403);
  assert.equal((await fetch(new URL('/assets/standard.css', server.dashboardUrl), { method: 'POST' })).status, 403);
});
