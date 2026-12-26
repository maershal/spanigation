// Compares the numbers, forms and rule shown in the video with the app's own content.
import {readdirSync, readFileSync} from 'node:fs';
import {build} from 'esbuild';

const repo = new URL('../../', import.meta.url);
const read = (path) => readFileSync(new URL(path, repo), 'utf8');
const {outputFiles} = await build({entryPoints: [new URL('../src/content.ts', import.meta.url).pathname], format: 'esm', write: false});
const video = await import('data:text/javascript;base64,' + Buffer.from(outputFiles[0].contents).toString('base64'));

const packs = readdirSync(new URL('content/', repo))
  .filter((name) => name.endsWith('.json') && !name.startsWith('walencja'))
  .map((name) => JSON.parse(read(`content/${name}`)));
const forms = packs.flatMap((pack) => pack.forms ?? []);
const known = new Set(forms.flatMap((form) => form.answers));
const tener = new Set(forms.filter((form) => form.verbId === 'tener').flatMap((form) => form.answers));
const problems = [];

for (const form of video.IRREGULAR) if (!known.has(form)) problems.push(`Unknown form: ${form}`);
for (const form of video.TENER_CHAOS) if (!tener.has(form)) problems.push(`Not a form of tener: ${form}`);
['1sg', '2sg', '3sg', '1pl', '2pl', '3pl'].forEach((person, i) => {
  const answers = forms.find((form) => form.id === `tener.pret.${person}`).answers;
  if (!answers.includes(video.TENER_PRETERITE[i][1])) problems.push(`tener.pret.${person} is ${answers}`);
});
const rule = packs.flatMap((pack) => pack.builds ?? []).find((build) => build.formId === 'tener.pret.1sg').rulePl;
if (!packs.some((pack) => pack.builds?.some((b) => b.formId === 'tener.pret.1sg' && b.rulePl === video.RULE))) problems.push(`Rule is: ${rule}`);

const answers = new Map(forms.map((form) => [form.id, form.answers]));
for (const {form, formId} of [video.SNIPER, video.SPOKEN]) if (!answers.get(formId)?.includes(form)) problems.push(`${formId} is not ${form}`);
video.SUDOKU.rows.forEach(({id, forms: row}) => row.forEach((form, i) => {
  const [verb, , tense] = video.SUDOKU.columns[i];
  if (!answers.get(`${verb}.${tense}.${id}`)?.includes(form)) problems.push(`${verb}.${tense}.${id} is not ${form}`);
}));
const traitor = JSON.parse(read('content/exercises/ally-or-traitor.json')).cards.find((card) => card.id === 'desde-01');
if (traitor.answerEs !== video.TRAITOR.before + video.TRAITOR.form + video.TRAITOR.after) problems.push(`Card: ${traitor.answerEs}`);
if (!answers.get('despedirse.pres.2pl').includes(`os ${video.DOMINO[1][1]}`) || !answers.get('volver.pres.2pl').includes(video.DOMINO[6][1])) problems.push('Domino has other forms');

const test = read('android/app/src/test/java/io/github/maershal/spanigation/library/BundledLibraryTest.kt');
const [verbs, formCount, , , sentences] = test.match(/listOf\((\d+(?:, \d+){6})\)/)[1].split(', ').map(Number);
const tenses = new Set(packs.filter((pack) => pack.packId.startsWith('czasowniki-')).flatMap((pack) => pack.forms).map((form) => form.category)).size;
const expected = {verbs, forms: formCount, sentences, price: 0, tenses};
for (const key in expected) if (expected[key] !== video.NUMBERS[key]) problems.push(`${key}: ${video.NUMBERS[key]}, the app has ${expected[key]}`);

if (problems.length) {
  console.error(problems.join('\n'));
  process.exit(1);
}
console.log('Numbers, forms and the rule match the app.', expected);
