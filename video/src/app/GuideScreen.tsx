import {mix, useSpring} from '../motion';
import {APP, DISPLAY} from '../theme';
import {Icon, TenseTile} from './Phone';

type Cell = [label: string, before: string, form: string, after: string];

/** From content/grammar/indefinido-vs-imperfecto.json, the first section. */
const ROWS: [Cell, Cell][] = [
  [['Tło: ', '', 'Hacía', ' frío.'], ['Wydarzenie: ', '', 'Empezó', ' a nevar.']],
  [['Zwyczaj: ', '', 'Íbamos', ' a la playa cada verano.'], ['Jeden raz: ', 'En 2019 ', 'fuimos', ' a la playa.']],
  [['Wiek i godzina: ', '', 'Tenía', ' diez años.'], ['Zmiana: ', '', 'Cumplió', ' diez años.']],
];

export const GuideScreen = () => (
  <>
    <div style={{display: 'flex', alignItems: 'center', gap: 10, padding: '10px 14px 0', fontFamily: DISPLAY, fontWeight: 800, fontSize: 23, whiteSpace: 'nowrap'}}>
      <Icon name="back" />Indefinido vs imperfecto
    </div>
    <div style={{background: APP.card, borderRadius: 24, margin: '12px 14px', padding: '12px 18px', fontSize: 15, lineHeight: 1.4}}>
      Dwa czasy przeszłe: jeden opowiada, co się stało, drugi pokazuje, jak było.
      <div style={{color: APP.secondary, fontSize: 13.5, marginTop: 4}}>Poziom A2</div>
    </div>
    <div style={{background: APP.card, borderRadius: 24, margin: '0 14px', padding: '14px 16px'}}>
      <div style={{fontFamily: DISPLAY, fontWeight: 800, fontSize: 21}}>Wydarzenie albo tło</div>
      <div style={{fontSize: 15.5, lineHeight: 1.4, marginTop: 6}}>
        Wyobraź sobie film. <b>Imperfecto</b> to scenografia: pogoda, nastrój, zwyczaje, czynność w tle. <b>Indefinido</b> to akcja: coś się zaczęło, skończyło albo przerwało tło.
      </div>
      <div style={{display: 'grid', gridTemplateColumns: '1fr 1fr', columnGap: 14, marginTop: 12, fontSize: 15, lineHeight: 1.3}}>
        <Head tense="imperfect" name="Imperfecto:" about="jak było" />
        <Head tense="preterite" name="Indefinido:" about="co się stało" />
        {ROWS.map((row, i) => row.map((cell, j) => <Example key={cell[2]} cell={cell} at={12 + i * 10 + j * 5} />))}
      </div>
      <div style={{borderTop: `1px solid ${APP.idle}`, paddingTop: 10, fontSize: 15, lineHeight: 1.35}}>
        <b style={{color: APP.primary, background: APP.selection}}>Cenábamos</b> cuando llamó mi abuela.
        <div style={{color: APP.secondary}}>Jedliśmy/jadłyśmy kolację, kiedy zadzwoniła moja babcia.</div>
        Dlaczego? Kolacja trwała w tle, więc cenábamos. Telefon to wydarzenie, więc llamó.
      </div>
    </div>
  </>
);

const Head = ({tense, name, about}: {tense: 'preterite' | 'imperfect'; name: string; about: string}) => (
  <div style={{display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, paddingBottom: 9, lineHeight: 1.2}}>
    <TenseTile tense={tense} size={34} background={APP.primary} /><span>{name}<br />{about}</span>
  </div>
);

const Example = ({cell: [label, before, form, after], at}: {cell: Cell; at: number}) => {
  const s = useSpring(at);
  return (
    <div style={{borderTop: `1px solid ${APP.idle}`, padding: '9px 0', minHeight: 56, boxSizing: 'border-box'}}>
      <div style={{transform: `scale(${mix(s, 0.5, 1)})`, transformOrigin: '0 50%', visibility: s > 0 ? 'visible' : 'hidden'}}>
        {label}{before}<b style={{color: APP.primary}}>{form}</b>{after}
      </div>
    </div>
  );
};
