import {useCurrentFrame} from 'remotion';
import {SPOKEN} from '../content';
import {mix, useSpring} from '../motion';
import {APP, DISPLAY} from '../theme';
import {Good, Title} from './GameScreens';
import {Icon} from './Phone';
import {PracticeCard} from './PracticeScreen';

const bold = {fontFamily: DISPLAY, fontWeight: 800} as const;

/** The first levels of „Ścieżka nauki”, as in the app. */
const LEVELS = [
  ['regularne -ar', 'hablo, trabajas'], ['regularne -er', 'comes, bebemos'], ['regularne -ir', 'vivís, abro'],
  ['czasowniki zwrotne (-se)', 'me llamo, te duchas'], ['najważniejsze nieregularne', 'soy, voy, estoy'],
  ['zmiana w „yo” (-go, -zco, -igo)', 'tengo, conozco, oigo'], ['oboczność e → ie', 'pienso, quiero, empiezo'],
];

export const PathScreen = () => {
  const frame = useCurrentFrame();
  const passed = Math.max(0, Math.min(6, Math.floor((frame - 2) / 5)));
  const bar = useSpring(2, true);
  return (
    <>
      <Title>Ścieżka nauki</Title>
      <div style={{padding: '4px 16px 12px', fontWeight: 600}}>
        Ukończone: {passed} z 46 poziomów
        <div style={{height: 8, borderRadius: 4, background: APP.selection, marginTop: 6}}><div style={{height: 8, borderRadius: 4, background: APP.primary, width: `${bar * (6 / 46) * 100}%`}} /></div>
      </div>
      <div style={{position: 'relative', padding: '0 14px'}}>
        <i style={{position: 'absolute', left: 28, top: 20, bottom: 30, width: 2, background: APP.heroLine}} />
        {LEVELS.map(([title, forms], i) => <Level key={title} title={title} forms={forms} number={i + 1} state={i < passed ? 'passed' : i === passed ? 'now' : 'open'} />)}
      </div>
    </>
  );
};

const Level = ({title, forms, number, state}: {title: string; forms: string; number: number; state: 'passed' | 'now' | 'open'}) => (
  <div style={{position: 'relative', display: 'flex', alignItems: 'center', gap: 10, marginBottom: 8}}>
    <span style={{width: 30, height: 30, boxSizing: 'border-box', borderRadius: '50%', flex: 'none', display: 'flex', alignItems: 'center', justifyContent: 'center', background: state === 'passed' ? APP.success : APP.background, border: state === 'passed' ? 0 : `${state === 'now' ? 4 : 2}px solid ${state === 'now' ? APP.primary : APP.secondary}`}}>
      {state === 'passed' && <Icon name="check" size={20} color="#fff" />}
    </span>
    <span style={{flex: 1, background: APP.card, borderRadius: 20, padding: '9px 14px', fontSize: 14, lineHeight: 1.3, boxShadow: state === 'now' ? `inset 0 0 0 2.5px ${APP.primary}` : undefined}}>
      <b>Poziom {number} · Presente: {title}</b>
      <span style={{display: 'flex', alignItems: 'center', gap: 8, color: APP.secondary}}>
        {state === 'now' && <b style={{background: APP.accent, color: APP.text, borderRadius: 9, padding: '0 9px', fontSize: 13}}>Teraz</b>}{forms}
      </span>
    </span>
  </div>
);

const HEARD = 28;

export const VoiceScreen = () => {
  const frame = useCurrentFrame();
  const heard = frame >= HEARD;
  const land = useSpring(HEARD);
  return (
    <>
      <PracticeCard mode="Mówię" card={7} rated={heard} pl={SPOKEN.pl} verb={SPOKEN.verb} person="nosotros" place={1}>
        {heard ? (
          <>
            <div style={{...bold, fontSize: 54, lineHeight: 1.1, color: APP.accent, marginTop: 14, transform: `scale(${mix(land, 0.5, 1)})`}}>
              <span style={{borderBottom: `3px solid ${APP.accent}`}}>{SPOKEN.form}</span>
            </div>
            <div style={{position: 'absolute', left: 14, right: 14, bottom: 80}}><Good at={HEARD} /></div>
          </>
        ) : (
          <>
            <div style={{width: 150, borderBottom: '2.5px solid #fff', margin: '66px auto 0'}} />
            <div style={{marginTop: 70, fontWeight: 600}}>Stuknij, aby pokazać odpowiedź</div>
          </>
        )}
      </PracticeCard>
      <div style={{position: 'absolute', left: 16, right: 16, top: 594, height: 62, borderRadius: 20, background: heard ? APP.accent : APP.primary, color: heard ? APP.text : '#fff', display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 12, fontWeight: 700, fontSize: 19}}>
        {heard ? 'Dalej' : (
          <>
            <Icon name="mic" size={28} />Słucham…
            <span style={{display: 'flex', alignItems: 'center', gap: 4}}>
              {[0, 1, 2, 3, 4, 5].map((i) => <i key={i} style={{width: 5, borderRadius: 3, background: APP.accent, height: 10 + Math.abs(Math.sin(frame / 2.6 + i * 1.3)) * 30}} />)}
            </span>
          </>
        )}
      </div>
    </>
  );
};

export const ProgressScreen = () => {
  const s = useSpring(6, true);
  const count = Math.min(1, s);
  return (
    <>
      <div style={{...bold, fontSize: 30, padding: '8px 16px'}}>Postępy</div>
      <div style={{display: 'flex', gap: 8, margin: '0 14px 10px'}}>
        {[['Seria dni', Math.round(12 * count), 'najlepsza: 18'], ['Skuteczność', `${Math.round(80 * count)}%`, '30 dni'], ['Rundy', Math.round(24 * count), '240 odp.']].map(([label, value, note]) => (
          <span key={label} style={{flex: 1, background: APP.card, borderRadius: 20, padding: '10px 12px', fontSize: 13, lineHeight: 1.3}}>
            <b style={{...bold, fontSize: 28, lineHeight: 1.1, display: 'block'}}>{value}</b><b>{label}</b><br /><span style={{color: APP.secondary}}>{note}</span>
          </span>
        ))}
      </div>
      <div style={{background: APP.card, borderRadius: 24, margin: '0 14px 10px', padding: '14px 16px', fontSize: 14}}>
        <div style={{...bold, fontSize: 21}}>Mądre powtórki</div>
        <div style={{color: APP.secondary}}>Błędy do poprawy: 5 · wygasające czasy: 2</div>
        <div style={{display: 'flex', gap: 3, margin: '8px 0', width: `${count * 100}%`}}>
          {[[5, APP.error], [3, APP.help], [4, APP.success]].map(([part, color]) => <i key={color} style={{flex: part, height: 12, borderRadius: 5, background: color as string}} />)}
        </div>
        <div style={{display: 'flex', flexWrap: 'wrap', gap: '2px 14px', color: APP.secondary}}>
          {[['Do poprawy: 5', APP.error], ['Świeżo poprawione: 3', APP.help], ['Utrwalone: 4', APP.success]].map(([text, color]) => (
            <span key={text} style={{display: 'flex', alignItems: 'center', gap: 6}}><i style={{width: 13, height: 13, borderRadius: 4, background: color}} />{text}</span>
          ))}
        </div>
      </div>
      <div style={{background: APP.card, borderRadius: 24, margin: '0 14px', padding: '14px 16px', fontSize: 14}}>
        <div style={{...bold, fontSize: 21}}>Aktywność</div>
        <Activity />
      </div>
    </>
  );
};

const SHADES = [APP.selection, '#A9B9FA', '#7D96F0', '#4A6BE8', APP.primary];

/** Twelve weeks of made-up practice, filling up day by day. */
const Activity = () => {
  const frame = useCurrentFrame();
  return (
    <div style={{display: 'grid', gridTemplateRows: 'repeat(7, 20px)', gridAutoFlow: 'column', gridAutoColumns: '1fr', gap: 4, marginTop: 8}}>
      {Array.from({length: 84}, (_, i) => {
        const shade = frame > 4 + i / 3 ? Math.min(4, ((i * 7) % 5) * (i > 14 ? 1 : 0) + (i > 50 ? 1 : 0)) : 0;
        return <i key={i} style={{borderRadius: 5, background: SHADES[shade]}} />;
      })}
    </div>
  );
};
