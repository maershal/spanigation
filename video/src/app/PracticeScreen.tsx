import type {CSSProperties, ReactNode} from 'react';
import {spring, useVideoConfig} from 'remotion';
import {RULE} from '../content';
import {mix} from '../motion';
import {APP, DISPLAY} from '../theme';
import {Icon, Tap, TenseTile} from './Phone';

const bold = {fontFamily: DISPLAY, fontWeight: 800} as const;

/**
 * „Ćwicz” in the mode „W myślach”. [frame] counts from the start of the demo, so the card goes on over the cuts.
 * [reveal] and [know] are the taps on the card and on „Umiem”; the parts of the form jump out from [explain].
 */
export const PracticeScreen = ({frame, reveal, know, explain}: {frame: number; reveal: number; know: number; explain?: number}) => {
  const {fps} = useVideoConfig();
  const at = (start: number) => spring({frame: frame - start, fps, config: {damping: 13, stiffness: 230, mass: 0.6}});
  const shown = frame >= reveal;
  const answer = at(reveal), panel = at(reveal + 14), known = at(know);
  const part = (i: number) => {
    if (explain === undefined) return {display: 'inline-block'};
    const hit = Math.sin(Math.min(1, at(explain + i * 15)) * Math.PI);
    return {display: 'inline-block', transform: `scale(${1 + hit * 0.5})`};
  };
  return (
    <>
      <PracticeCard mode="W myślach" card={1} rated={frame >= know} pl="mieć" verb="tener" person="yo" place={0}>
        {shown ? (
          <>
            <div style={{...bold, fontSize: 54, lineHeight: 1.1, color: APP.accent, marginTop: 6, transform: `scale(${mix(answer, 0.4, 1)})`}}>
              <span style={{borderBottom: `3px solid ${APP.accent}`}}>tuve</span>
            </div>
            <div style={{position: 'absolute', left: 14, right: 14, bottom: 16, background: APP.card, color: APP.text, borderRadius: 24, padding: 10, transform: `translateY(${mix(panel, 60, 0)}px) scale(${panel})`}}>
              <div style={{background: APP.background, borderRadius: 14, padding: '7px 0', fontFamily: DISPLAY, fontWeight: 700, fontSize: 23, display: 'flex', justifyContent: 'center', gap: 12}}>
                <span style={{...part(0), color: APP.help}}>ten → tuv</span>
                <span style={{...part(1), color: APP.error}}>− <s>er</s></span>
                <span style={{...part(2), color: APP.success}}>+ e</span>
              </div>
              <div style={{fontSize: 15.5, lineHeight: 1.35, marginTop: 8}}>{RULE}</div>
            </div>
          </>
        ) : (
          <div style={{position: 'absolute', left: 0, right: 0, bottom: 40}}>
            <div style={{fontWeight: 700, fontSize: 17}}>Stuknij, aby pokazać odpowiedź</div>
            <div style={{fontSize: 13.5, marginTop: 6, whiteSpace: 'nowrap'}}>Najpierw odpowiedz w myślach lub na głos.</div>
          </div>
        )}
      </PracticeCard>
      {shown && (
        <div style={{position: 'absolute', left: 16, right: 16, top: 588, textAlign: 'center', fontSize: 15}}>
          Czy Twoja odpowiedź była poprawna?
          <div style={{display: 'flex', gap: 8, marginTop: 7, fontWeight: 700, fontSize: 16}}>
            <Grade color={APP.error} icon="repeat" text="Powtórz" />
            <Grade color={APP.success} icon="check" text="Umiem" filled={frame >= know} scale={1 + Math.sin(Math.min(1, known) * Math.PI) * 0.12} />
          </div>
        </div>
      )}
      <Tap at={reveal} x={172} y={400} />
    </>
  );
};

/** The frame of every practice card: the round, the verb and the blue card with the person. */
export const PracticeCard = ({mode, card, rated, pl, verb, person, place, children}: {
  mode: string; card: number; rated: boolean; pl: string; verb: string; person: string; place: number; children: ReactNode;
}) => (
  <>
    <div style={{display: 'flex', alignItems: 'center', gap: 12, padding: '10px 16px 0'}}>
      <Icon name="back" />
      <span style={{...bold, fontSize: 25}}>Ćwicz</span>
      <span style={{marginLeft: 'auto', background: APP.card, borderRadius: 16, padding: '8px 14px', color: APP.secondary, fontWeight: 600, fontSize: 14}}>{mode}</span>
    </div>
    <RoundBar label={`Karta ${card} z 10`} score={`Oceniono: ${rated ? card : card - 1}`} total={10} current={card} done={rated} />
    <div style={{textAlign: 'center', marginTop: 10, color: APP.secondary}}>{pl}</div>
    <div style={{...bold, textAlign: 'center', fontSize: 44, lineHeight: 1.05}}>{verb}</div>
    <div style={{position: 'absolute', left: 16, right: 16, top: 226, height: 354, borderRadius: 32, background: APP.primary, color: '#fff', textAlign: 'center'}}>
      <Badge>Indicativo · Pretérito indefinido</Badge>
      <span style={{position: 'absolute', left: 14, top: 22}}><TenseTile tense="preterite" /></span>
      <PersonDots place={place} style={{position: 'absolute', right: 16, top: 22}} />
      <div style={{...bold, fontSize: 34, marginTop: 34}}>{person}</div>
      {children}
    </div>
  </>
);

export const RoundBar = ({label, score, total, current, done}: {label: string; score: string; total: number; current: number; done: boolean}) => (
  <>
    <div style={{display: 'flex', justifyContent: 'space-between', padding: '8px 16px 4px', fontSize: 14}}>
      <span>{label}</span><span style={{color: APP.secondary}}>{score}</span>
    </div>
    <div style={{display: 'flex', gap: 4, padding: '0 16px'}}>
      {Array.from({length: total}, (_, i) => {
        const full = i < current - 1 || (i === current - 1 && done);
        const open = i === current - 1 && !done;
        return <span key={i} style={{flex: 1, height: 8, borderRadius: 4, boxSizing: 'border-box', background: full ? APP.primary : open ? APP.card : APP.idle, border: open ? `2px solid ${APP.primary}` : 0}} />;
      })}
    </div>
  </>
);

export const Badge = ({children}: {children: ReactNode}) => (
  <span style={{position: 'absolute', left: '50%', top: -15, transform: 'translateX(-50%)', background: APP.card, color: APP.primary, border: `2px solid ${APP.primary}`, borderRadius: 16, padding: '2px 13px', fontSize: 14, fontWeight: 600, whiteSpace: 'nowrap'}}>
    {children}
  </span>
);

/** The place of the person among the six: singular on the left, plural on the right. */
export const PersonDots = ({place, style}: {place: number; style?: CSSProperties}) => (
  <span style={{display: 'grid', gridTemplateColumns: '10px 10px', gap: 3, ...style}}>
    {Array.from({length: 6}, (_, i) => <i key={i} style={{height: 10, borderRadius: 3, background: i === place ? APP.accent : '#6F82F2'}} />)}
  </span>
);

const Grade = ({color, icon, text, filled = false, scale = 1}: {color: string; icon: 'repeat' | 'check'; text: string; filled?: boolean; scale?: number}) => (
  <span style={{flex: 1, height: 50, boxSizing: 'border-box', border: `2px solid ${color}`, borderRadius: 18, background: filled ? color : APP.card, color: filled ? '#fff' : color, display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 8, transform: `scale(${scale})`}}>
    <Icon name={icon} size={20} />{text}
  </span>
);
