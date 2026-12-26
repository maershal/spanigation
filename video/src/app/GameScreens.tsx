import type {ReactNode} from 'react';
import {useCurrentFrame} from 'remotion';
import {DOMINO, SNIPER, SUDOKU, TRAITOR} from '../content';
import {mix, useSpring} from '../motion';
import {APP, DISPLAY} from '../theme';
import {Icon} from './Phone';
import {Badge, PersonDots, PracticeCard, RoundBar} from './PracticeScreen';

const bold = {fontFamily: DISPLAY, fontWeight: 800} as const;

export const Title = ({children}: {children: ReactNode}) => (
  <div style={{...bold, display: 'flex', alignItems: 'center', gap: 10, padding: '10px 14px 4px', fontSize: 24, whiteSpace: 'nowrap'}}>
    <Icon name="back" />{children}
  </div>
);

export const Action = ({children, top}: {children: ReactNode; top?: number}) => (
  <div style={{...bold, fontWeight: 700, background: APP.accent, borderRadius: 18, textAlign: 'center', fontSize: 18, padding: '12px 0', margin: '10px 14px 0', ...(top === undefined ? {} : {position: 'absolute', left: 2, right: 2, top})}}>
    {children}
  </div>
);

export const Good = ({at}: {at: number}) => {
  const s = useSpring(at);
  return <div style={{...bold, background: APP.card, color: APP.success, borderRadius: 18, fontSize: 22, padding: '8px 0', transform: `scale(${s})`}}>Dobrze!</div>;
};

/** „Runda snajperska”: a typed round of forms that get mixed up. */
export const SniperScreen = ({shot}: {shot: number}) => {
  const frame = useCurrentFrame();
  const typed = SNIPER.form.slice(0, Math.max(0, Math.floor((frame - 14) / 5)));
  const done = frame >= shot;
  const land = useSpring(shot);
  return (
    <>
      <PracticeCard mode="Wpisuję" card={4} rated={done} pl={SNIPER.pl} verb={SNIPER.verb} person="yo" place={0}>
        {done ? (
          <>
            <div style={{...bold, fontSize: 54, lineHeight: 1.1, color: APP.accent, marginTop: 12, transform: `scale(${mix(land, 0.6, 1)})`}}>
              <span style={{borderBottom: `3px solid ${APP.accent}`}}>{SNIPER.form}</span>
            </div>
            <div style={{position: 'absolute', left: 14, right: 14, bottom: 96}}><Good at={shot} /></div>
          </>
        ) : (
          <div style={{background: APP.card, borderRadius: 24, margin: '14px 14px 0', padding: 14, textAlign: 'left', color: APP.primary, fontSize: 14}}>
            Wpisz formę
            <div style={{...bold, height: 56, border: `2.5px solid ${APP.primary}`, borderRadius: 18, marginTop: 6, padding: '0 14px', color: APP.text, fontSize: 32, lineHeight: '54px'}}>
              {typed}<span style={{borderLeft: `2.5px solid ${APP.primary}`, marginLeft: 2}} />
            </div>
          </div>
        )}
      </PracticeCard>
      <Action top={582}>{done ? 'Dalej' : 'Sprawdź'}</Action>
      <div style={{position: 'absolute', left: 0, right: 0, top: 654, textAlign: 'center', color: APP.secondary, fontSize: 14}}>Runda snajperska</div>
    </>
  );
};

/** The cells given at the start; the rest fills up on eighth notes. */
const CLUES = new Set(['0-0', '0-1', '1-1', '1-2', '2-0', '3-2', '4-0', '5-1', '5-2']);

export const SudokuScreen = () => {
  const frame = useCurrentFrame();
  const open = SUDOKU.rows.flatMap((_, r) => [0, 1, 2].map((c) => `${r}-${c}`)).filter((cell) => !CLUES.has(cell));
  const label = (shown: boolean, text: ReactNode, key: string | number) => (
    <span key={key} style={{border: shown ? 0 : `1.5px dashed ${APP.secondary}`, borderRadius: 12, display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', color: shown ? APP.text : APP.secondary, fontWeight: 700, fontSize: 13, lineHeight: 1.15}}>
      {shown ? text : '?'}
    </span>
  );
  return (
    <>
      <Title>Sudoku czasowników</Title>
      <div style={{display: 'flex', gap: 8, margin: '6px 14px 8px', textAlign: 'center', fontWeight: 600}}>
        <span style={{flex: 1, border: `1.5px solid ${APP.secondary}`, borderRadius: 18, padding: '9px 0', background: APP.selection}}>✓ Dzienne</span>
        <span style={{flex: 1, border: `1.5px solid ${APP.secondary}`, borderRadius: 18, padding: '9px 0'}}>Dowolne</span>
      </div>
      <div style={{display: 'flex', justifyContent: 'space-between', margin: '0 16px 8px', color: APP.secondary, fontSize: 14}}>
        Średni · Mieszany<span style={{display: 'flex', alignItems: 'center', gap: 5, color: APP.text, fontWeight: 700}}><Icon name="clock" size={17} color={APP.secondary} />01:{String(33 + Math.floor(frame / 30)).padStart(2, '0')}</span>
      </div>
      <div style={{background: APP.card, borderRadius: 24, margin: '0 14px', padding: 12}}>
        <div style={{display: 'grid', gridTemplateColumns: '66px 1fr 1fr 1fr', gridAutoRows: 48, gap: 6}}>
          <span />
          {SUDOKU.columns.map(([verb, tense], c) => label(frame > 8 + c * 8, <>{verb}<small style={{fontWeight: 500, color: APP.secondary, fontSize: 11.5}}>{tense}</small></>, verb))}
          {SUDOKU.rows.flatMap(({person, forms}, r) => [
            label(frame > 4 + r * 5, person, person),
            ...forms.map((form, c) => {
              const clue = CLUES.has(`${r}-${c}`);
              return <Cell key={person + c} form={form} at={clue ? undefined : 7 + open.indexOf(`${r}-${c}`) * 4} />;
            }),
          ])}
        </div>
      </div>
      <Action>Sprawdź planszę</Action>
    </>
  );
};

const Cell = ({form, at}: {form: string; at?: number}) => {
  const s = useSpring(at ?? 0);
  const shown = at === undefined || s > 0;
  return (
    <span style={{borderRadius: 12, border: at === undefined || shown ? 0 : `1.5px solid ${APP.secondary}`, background: at === undefined ? APP.selection : shown ? '#DDF0E8' : APP.card, color: at === undefined ? APP.text : APP.success, display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 2, fontWeight: 700, fontSize: 14.5, transform: at === undefined || !shown ? undefined : `scale(${mix(s, 0.4, 1)})`}}>
      {shown && at !== undefined && <Icon name="check" size={14} />}{shown && form}
    </span>
  );
};

export const DominoScreen = () => {
  const frame = useCurrentFrame();
  const changing = DOMINO.filter(([, after]) => after);
  const done = frame >= 38;
  return (
    <>
      <Title>Domino</Title>
      <RoundBar label="Zdanie 2 z 5" score={`Poprawione: ${done ? 5 : 0}`} total={5} current={2} done={done} />
      <div style={{background: APP.card, borderRadius: 24, margin: '12px 14px', padding: '14px 14px', display: 'flex', alignItems: 'center', gap: 9}}>
        <Persons place={0} /><Icon name="right" size={16} /><Persons place={3} />
        <span style={{fontSize: 13.5, lineHeight: 1.3, color: APP.secondary}}>
          <b style={{...bold, color: APP.text, fontSize: 16.5, whiteSpace: 'nowrap'}}>Zmień yo na vosotros</b><br />Stuknij każdy kafelek, który też musi się zmienić.
        </span>
      </div>
      <div style={{display: 'flex', flexWrap: 'wrap', gap: 7, margin: '0 14px'}}>
        {DOMINO.map(([before, after], i) => <Tile key={i} before={before} after={after} at={after ? 8 + changing.findIndex((tile) => tile[0] === before) * 6 : undefined} />)}
      </div>
      <div style={{color: APP.secondary, fontSize: 15, margin: '12px 16px'}}>Żegnam się ze swoimi znajomymi i wracam do swojego hotelu.</div>
      {done ? <DominoResult /> : <Action>Sprawdź</Action>}
    </>
  );
};

const DominoResult = () => {
  const s = useSpring(38);
  return (
    <div style={{background: APP.card, borderRadius: 24, margin: '0 14px', padding: '12px 16px', fontSize: 15, transform: `scale(${mix(s, 0.7, 1)})`}}>
      <div style={{...bold, display: 'flex', gap: 6, alignItems: 'center', color: APP.success, fontSize: 21}}><Icon name="check" />Dobrze!</div>
      Po polsku „się” i „swój” pasują do każdej osoby. Po hiszpańsku zmieniają się razem z nią.
    </div>
  );
};

const Persons = ({place}: {place: number}) => (
  <span style={{background: APP.primary, borderRadius: 10, padding: 6, flex: 'none'}}><PersonDots place={place} /></span>
);

const Tile = ({before, after, at}: {before: string; after?: string; at?: number}) => {
  const s = useSpring(at ?? 9999);
  const changed = s > 0;
  return (
    <span style={{...bold, fontWeight: 700, fontSize: 20, lineHeight: 1.1, height: 54, boxSizing: 'border-box', padding: '0 12px', borderRadius: 14, background: changed ? APP.primary : APP.card, color: changed ? '#fff' : APP.text, display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', transform: changed ? `rotateX(${mix(s, 180, 0)}deg) scale(${mix(s, 0.8, 1)})` : undefined}}>
      {changed ? <><s style={{fontSize: 13, fontWeight: 700}}>{before}</s>{after}</> : before}
    </span>
  );
};

export const AllyScreen = () => {
  const frame = useCurrentFrame();
  const chosen = useSpring(16);
  const reveal = useSpring(30);
  const verdict = useSpring(37);
  return (
    <>
      <Title>Sojusznik czy zdrajca?</Title>
      <RoundBar label="Karta 6 z 10" score="Oceniono: 5" total={10} current={6} done={false} />
      <div style={{position: 'relative', background: APP.primary, color: '#fff', borderRadius: 32, margin: '26px 14px 12px', padding: '26px 14px 14px', textAlign: 'center'}}>
        <Badge>Polski podpowiada</Badge>
        <div style={{...bold, fontSize: 21}}>„od”, więc samo {TRAITOR.cue}</div>
        <div style={{fontSize: 17, marginTop: 8}}>Mieszkam tu <b>od</b> pięciu lat.</div>
        {frame >= 30 && (
          <>
            <div style={{...bold, fontSize: 27, lineHeight: 1.15, margin: '14px 0', transform: `scale(${mix(reveal, 0.6, 1)})`}}>
              {TRAITOR.before}<span style={{color: APP.accent, borderBottom: `2px solid ${APP.accent}`}}>{TRAITOR.form}</span>{TRAITOR.after}
            </div>
            <div style={{background: APP.card, color: APP.text, borderRadius: 24, padding: 14, textAlign: 'left', fontSize: 15}}>
              <div style={{display: 'flex', justifyContent: 'space-between', alignItems: 'center'}}>
                <span style={{color: APP.secondary}}>Twój wybór: Nie ufam<br /><b style={{color: APP.success}}>Trafny wybór</b></span>
                <span style={{...bold, color: APP.error, border: `2.5px solid ${APP.error}`, borderRadius: 16, padding: '4px 12px', fontSize: 22, transform: `scale(${mix(verdict, 2.2, 1)}) rotate(${mix(verdict, -20, -5)}deg)`, visibility: verdict > 0 ? 'visible' : 'hidden'}}>Zdrajca</span>
              </div>
              <div style={{marginTop: 10}}>Przy długości czasu potrzebne jest <b>desde hace</b>.</div>
            </div>
          </>
        )}
      </div>
      {frame < 30 && (
        <div style={{display: 'flex', gap: 8, margin: '0 14px', textAlign: 'center', fontWeight: 700, fontSize: 18}}>
          <span style={{flex: 1, border: `2px solid ${APP.primary}`, borderRadius: 18, padding: '14px 0', background: APP.card}}>Ufam</span>
          <span style={{flex: 1, border: `2px solid ${APP.primary}`, borderRadius: 18, padding: '14px 0', background: chosen > 0 ? APP.primary : APP.card, color: chosen > 0 ? '#fff' : APP.text, transform: `scale(${1 + Math.sin(Math.min(1, chosen) * Math.PI) * 0.12})`}}>Nie ufam</span>
        </div>
      )}
    </>
  );
};
