/**
 * Every number and Spanish form in the video. All of it comes from the app;
 * `npm run check` compares this file with ../content and with BundledLibraryTest.
 */
export const NUMBERS = {verbs: 550, forms: 44725, sentences: 370, price: 0, tenses: 16};

export const TENER_PRETERITE: [person: string, form: string][] = [
  ['yo', 'tuve'],
  ['tú', 'tuviste'],
  ['él / ella / usted', 'tuvo'],
  ['nosotros/as', 'tuvimos'],
  ['vosotros/as', 'tuvisteis'],
  ['ellos / ellas / ustedes', 'tuvieron'],
];

export const TENER_CHAOS = [
  'tengo', 'tuviste', 'tenía', 'tendré', 'tuvo', 'tienes', 'tuvieron', 'tendría', 'tenéis',
  'tenga', 'tuvimos', 'tiene', 'tuviera', 'tendrán', 'teníamos', 'tuve', 'tengas', 'tuvisteis',
];

export const IRREGULAR = [
  'fui', 'hizo', 'pude', 'dije', 'supe', 'vengo', 'quiso', 'doy', 'oigo', 'anduve', 'traje', 'soy',
  'hago', 'salgo', 'siento', 'vino', 'fueron', 'dijeron', 'haré', 'podré', 'diré', 'sé', 'voy', 'eres',
  'puedo', 'quiero', 'duermo', 'pidió', 'durmió', 'vio', 'dio', 'estuve', 'traigo', 'conozco', 'era', 'iba',
];

export const RULE = 'W tym czasie tener przyjmuje nieregularny temat tuv-. Odrzuć -er, do tuv- dodaj -e.';

/** A board of Sudoku: persons in rows, a verb in one tense in each column. */
export const SUDOKU = {
  columns: [['tener', 'Presente', 'pres'], ['ser', 'Imperfecto', 'impf'], ['ir', 'Futuro', 'fut']],
  rows: [
    {person: 'tú', id: '2sg', forms: ['tienes', 'eras', 'irás']},
    {person: 'ellos', id: '3pl', forms: ['tienen', 'eran', 'irán']},
    {person: 'yo', id: '1sg', forms: ['tengo', 'era', 'iré']},
    {person: 'vosotros', id: '2pl', forms: ['tenéis', 'erais', 'iréis']},
    {person: 'él', id: '3sg', forms: ['tiene', 'era', 'irá']},
    {person: 'nosotros', id: '1pl', forms: ['tenemos', 'éramos', 'iremos']},
  ],
};

/** From content/exercises/domino.json, despedirse-amigos: yo to vosotros. */
export const DOMINO: [before: string, after?: string][] = [
  ['Me', 'Os'], ['despido', 'despedís'], ['de'], ['mis', 'vuestros'], ['amigos'], ['y'], ['vuelvo', 'volvéis'], ['a'], ['mi', 'vuestro'], ['hotel.'],
];

/** From content/exercises/ally-or-traitor.json, desde-01. */
export const TRAITOR = {cue: 'desde', before: 'Vivo aquí ', form: 'desde hace', after: ' cinco años.'};

export const SNIPER = {verb: 'hacer', pl: 'robić', form: 'hice', formId: 'hacer.pret.1sg'};
export const SPOKEN = {verb: 'ir', pl: 'iść, jechać', form: 'fuimos', formId: 'ir.pret.1pl'};
