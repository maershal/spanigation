import {AbsoluteFill, Series, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import type {ReactNode} from 'react';
import {NUMBERS} from '../content';
import {mix, Slab, useSpring, Word} from '../motion';
import {C, DISPLAY} from '../theme';

const BEAT = 75;

export const Numbers = () => (
  <Series>
    <Series.Sequence durationInFrames={BEAT} name="czasowniki">
      <Beat to={NUMBERS.verbs} size={500} color={C.yellow} label="czasowników" labelSize={136} slab={C.red} ink={C.paper}><Tiles /></Beat>
    </Series.Sequence>
    <Series.Sequence durationInFrames={BEAT} name="formy">
      <Beat to={NUMBERS.forms} size={290} color={C.paper} label="form" labelSize={260} slab={C.yellow} ink={C.ink}><Bars /></Beat>
    </Series.Sequence>
    <Series.Sequence durationInFrames={BEAT} name="zdania">
      <Beat to={NUMBERS.sentences} size={500} color={C.yellow} label="zdań z luką" labelSize={166} slab={C.red} ink={C.paper}><Gaps /></Beat>
    </Series.Sequence>
    <Series.Sequence durationInFrames={BEAT} name="cena">
      <Beat from={9} to={NUMBERS.price} suffix=" zł" size={500} color={C.paper} label="subskrypcji" labelSize={160} slab={C.yellow} ink={C.ink}><Coin /></Beat>
    </Series.Sequence>
  </Series>
);

const Beat = ({from = 0, to, suffix = '', size, color, label, labelSize, slab, ink, children}: {
  from?: number; to: number; suffix?: string; size: number; color: string;
  label: string; labelSize: number; slab: string; ink: string; children: ReactNode;
}) => {
  const {fps} = useVideoConfig();
  const count = spring({frame: useCurrentFrame(), fps, durationInFrames: 34, config: {damping: 200}});
  const land = useSpring(0);
  const value = Math.round(mix(count, from, to));
  const digits = String(value).replace(/\B(?=(\d{3})+$)/g, '\u00a0') + suffix;
  return (
    <AbsoluteFill style={{background: C.ink, overflow: 'hidden'}}>
      {children}
      <div
        style={{
          position: 'absolute', left: 60, top: 980 - size, fontFamily: DISPLAY, fontWeight: 800, fontSize: size, lineHeight: 1,
          color, whiteSpace: 'nowrap', letterSpacing: '-0.03em', transformOrigin: '0 100%', transform: `scale(${mix(land, 0.6, 1)})`,
        }}
      >
        {digits}
      </div>
      <Slab at={12} from={1} color={slab} style={{left: 0, right: 0, top: 1040, height: 320}}>
        <Word at={15} size={labelSize} color={ink} style={{position: 'absolute', left: 70, top: 148 - labelSize * 0.55}}>{label}</Word>
      </Slab>
    </AbsoluteFill>
  );
};

const Tiles = () => {
  const frame = useCurrentFrame();
  return (
    <svg viewBox="0 0 1080 1920" style={{position: 'absolute', inset: 0}}>
      {Array.from({length: 24}, (_, i) => {
        const x = (i % 8) * 135, y = 1500 + Math.floor(i / 8) * 135;
        const on = frame > 6 + i;
        return on && ((i + Math.floor(i / 8)) % 2
          ? <rect key={i} x={x} y={y} width={135} height={135} fill={C.red} />
          : <circle key={i} cx={x + 67} cy={y + 67} r={50} fill={C.yellow} />);
      })}
    </svg>
  );
};

const Bars = () => (
  <>
    {[0, 1, 2, 3, 4].map((i) => (
      <Slab key={i} at={4 + i * 3} from={i % 2 ? 1 : -1} color={i % 2 ? C.yellow : C.red}
        style={{left: i % 2 ? 'auto' : 0, right: i % 2 ? 0 : 'auto', width: 400 + i * 150, top: 1460 + i * 84, height: 56}} />
    ))}
  </>
);

/** A sentence as blocks, with one of them missing. */
const Gaps = () => {
  const fill = useSpring(30);
  return (
    <>
      {[[60, 210], [300, 130], [770, 250]].map(([left, width], i) => (
        <Slab key={left} at={6 + i * 4} color={C.paper} style={{left, width, top: 1530, height: 76}} />
      ))}
      <div style={{position: 'absolute', left: 460, top: 1530, width: 280, height: 76, borderBottom: `12px solid ${C.yellow}`}} />
      <div style={{position: 'absolute', left: 460, top: 1530, width: 280, height: 76, background: C.yellow, transform: `translateY(${mix(fill, -40, 0)}px) scale(${fill})`}} />
      <Slab at={18} color={C.paper} style={{left: 60, width: 430, top: 1650, height: 76}} />
    </>
  );
};

const Coin = () => {
  const s = useSpring(4);
  return (
    <svg viewBox="0 0 1080 1920" style={{position: 'absolute', inset: 0}}>
      <g transform={`translate(810 1620) scale(${s})`}>
        <circle r={210} fill={C.yellow} />
        <circle r={150} fill="none" stroke={C.ink} strokeWidth={22} />
        <rect x={-260} y={-24} width={520} height={48} fill={C.red} transform="rotate(-40)" />
      </g>
    </svg>
  );
};
