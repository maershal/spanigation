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
