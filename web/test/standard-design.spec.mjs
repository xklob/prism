import { expect, test } from '@playwright/test';

const sequence = [
  'ArrowUp',
  'ArrowUp',
  'ArrowDown',
  'ArrowDown',
  'ArrowLeft',
  'ArrowRight',
  'ArrowLeft',
  'ArrowRight',
  'b',
  'a',
];
async function enterCode(page) {
  for (const key of sequence) await page.keyboard.press(key);
}

async function tapSevenTimes(locator) {
  await locator.evaluate((el) => {
    for (let i = 0; i < 7; i++) {
      el.dispatchEvent(new PointerEvent('pointerup', { bubbles: true, isPrimary: true }));
    }
  });
}

test('the Standard Design rainbow works with touch, key sequence, reduced motion and Immerse', async ({
  page,
}) => {
  await page.goto('./');
  await page.getByRole('button', { name: 'Wormhole', exact: true }).waitFor();
  const settings = page.getByRole('button', { name: 'Settings', exact: true });
  const root = page.locator('html');
  const tapLabel = page.locator('[data-konami-taps]');
  await settings.click();
  await expect(page.locator('[data-konami-toggle]')).toHaveCount(0);
  await expect(page.getByRole('button', { name: /rainbow/i })).toHaveCount(0);
  await expect(page.locator('.brand .slash')).toHaveAttribute('aria-hidden', 'true');
  await expect(tapLabel).toBeVisible();
  await enterCode(page);
  await expect(root).toHaveClass(/psychedelic/);
  await page.getByRole('button', { name: 'Tune', exact: true }).click();
  await settings.click();
  await expect(root).toHaveClass(/psychedelic/);
  await enterCode(page);
  await expect(root).not.toHaveClass(/psychedelic/);
  await tapSevenTimes(tapLabel);
  await expect(root).toHaveClass(/psychedelic/);
  await page.emulateMedia({ reducedMotion: 'reduce' });
  expect(await page.locator('[data-konami-ink]').evaluate((el) => getComputedStyle(el).animationName)).toBe(
    'none'
  );
  expect(await page.locator('body').evaluate((el) => getComputedStyle(el, '::before').animationName)).toBe(
    'none'
  );
  await tapSevenTimes(tapLabel);
  await expect(root).not.toHaveClass(/psychedelic/);
  await page.locator('select').first().focus();
  await enterCode(page);
  await expect(root).not.toHaveClass(/psychedelic/);
  await tapSevenTimes(tapLabel);
  await expect(root).toHaveClass(/psychedelic/);
  await page.getByRole('button', { name: 'Immerse', exact: true }).click();
  expect(await page.locator('body').evaluate((el) => getComputedStyle(el, '::before').content)).toBe('none');
  await page.keyboard.press('Escape');
  await expect(root).not.toHaveClass(/psychedelic/);
});

test('display edits can be cancelled or applied and live tuning exposes units', async ({ page }) => {
  await page.goto('./');
  const settings = page.getByRole('button', { name: 'Settings', exact: true });
  await settings.click();
  const frameRate = page.getByLabel('Frame-rate target');
  await frameRate.selectOption('30');
  await page.getByRole('button', { name: 'Cancel', exact: true }).click();
  await expect(frameRate).toHaveValue('60');
  await frameRate.selectOption('30');
  await page.getByRole('button', { name: 'Apply', exact: true }).click();
  await page.reload();
  await settings.click();
  await expect(frameRate).toHaveValue('30');
  await page.getByRole('button', { name: 'Audio', exact: true }).click();
  const offset = page.getByRole('slider', { name: 'Sync offset' });
  await offset.focus();
  await page.keyboard.press('ArrowRight');
  await expect(offset).toHaveAttribute('aria-valuetext', '5 ms');
  await expect(page.locator('output[for="sl-syncOffsetMs"]')).toHaveText('5 ms');
});
