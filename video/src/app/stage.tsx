import type {ReactNode} from 'react';
import {mix, Slab, useSpring, Word} from '../motion';
import {Phone, PHONE_SCALE} from './Phone';

const HEADING = 400;

/** Covers the top, so the phone can grow behind it. */
export const Heading = ({color, ink, words}: {color: string; ink: string; words: [string, string]}) => (
  <Slab at={0} color={color} style={{left: 0, right: 0, top: 0, height: HEADING}}>
    <div style={{position: 'absolute', left: 70, top: 92}}>
      <Word at={3} size={138} color={ink}>{words[0]}</Word>
      <Word at={15} size={138} color={ink}>{words[1]}</Word>
    </div>
  </Slab>
);

export const Backdrop = ({color, shape}: {color: string; shape: 'circle' | 'band'}) => {
  const s = useSpring(0, true);
  return shape === 'circle'
    ? <div style={{position: 'absolute', left: 540 - 620, top: 1180 - 620, width: 1240, height: 1240, borderRadius: '50%', background: color, transform: `scale(${s})`}} />
    : <div style={{position: 'absolute', left: -200, right: -200, top: 900, height: 560, background: color, transform: `rotate(-14deg) scaleX(${s})`}} />;
};

/** Holds the phone and moves in on [focus], a height on the screen in dp, from frame [at] to [back]. */
export const Camera = ({children, zoom = 1, at = 0, back, focus = 370}: {
  children: ReactNode; zoom?: number; at?: number; back?: number; focus?: number;
}) => {
  const enter = useSpring(0);
  const move = useSpring(at, true) - useSpring(back ?? 9999, true);
  const scale = mix(move, 1, zoom) * mix(enter, 0.93, 1);
  const lift = move * (370 - focus) * PHONE_SCALE * zoom;
  return (
    <div style={{position: 'absolute', left: 0, right: 0, top: HEADING, bottom: 0, display: 'flex', alignItems: 'center', justifyContent: 'center'}}>
      <div style={{transform: `translateY(${lift}px) scale(${scale})`}}><Phone>{children}</Phone></div>
    </div>
  );
};
