// Builds dist/: the storyboard with a live player. It renders single frames only, never the video.
import {cpSync, mkdirSync, readFileSync, rmSync} from 'node:fs';
import {build} from 'esbuild';
import {bundle} from '@remotion/bundler';
import {openBrowser, renderStill, selectComposition} from '@remotion/renderer';

const root = new URL('..', import.meta.url).pathname;
const board = JSON.parse(readFileSync(`${root}preview/board.json`));
rmSync(`${root}dist`, {recursive: true, force: true});
mkdirSync(`${root}dist/stills`, {recursive: true});
cpSync(`${root}preview/index.html`, `${root}dist/index.html`);

await build({
  entryPoints: [`${root}preview/app.tsx`], outfile: `${root}dist/app.js`, bundle: true, minify: true, jsx: 'automatic',
  loader: {'.ttf': 'dataurl', '.png': 'dataurl', '.mp3': 'dataurl'}, define: {'process.env.NODE_ENV': '"production"'}, logLevel: 'warning',
});

const browser = await openBrowser('chrome', {browserExecutable: process.env.CHROME_PATH ?? null});
const options = {serveUrl: await bundle({entryPoint: `${root}src/index.ts`}), puppeteerInstance: browser, logLevel: 'error'};
const composition = await selectComposition({...options, id: 'SpanigationDemo'});
const queue = [...board];
await Promise.all([1, 2, 3].map(async () => {
  for (let shot; (shot = queue.shift());) {
    await renderStill({
      ...options, composition, frame: shot.frame, scale: 0.4, imageFormat: 'jpeg', jpegQuality: 85,
      output: `${root}dist/stills/${shot.frame}.jpg`,
    });
  }
}));
await browser.close({silent: true});
console.log('dist/ is ready');
process.exit(0);
