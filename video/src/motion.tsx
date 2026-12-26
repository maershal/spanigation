import type {CSSProperties, ReactNode} from 'react';
import {spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {C, DISPLAY} from './theme';

const HIT = {damping: 13, stiffness: 240, mass: 0.6};
const SOFT = {damping: 18, stiffness: 150, mass: 0.8};

/** A spring from 0 to 1 that starts at frame [at]. */
export const useSpring = (at = 0, soft = false) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  return spring({frame: frame - at, fps, config: soft ? SOFT : HIT});
};

export const mix = (t: number, from: number, to: number) => from + (to - from) * t;

/** A word that lands on the beat [at]. Its place is kept free before that. */
export const Word = ({at, size, color = C.paper, children, style}: {
  at: number; size: number; color?: string; children: ReactNode; style?: CSSProperties;
}) => {
  const frame = useCurrentFrame();
  const s = useSpring(at);
  return (
    <div
      style={{
        fontFamily: DISPLAY, fontWeight: 800, fontSize: size, lineHeight: 1, color, whiteSpace: 'nowrap',
        letterSpacing: '-0.02em', visibility: frame < at ? 'hidden' : 'visible', transformOrigin: '0 60%',
        transform: `scale(${mix(s, 1.45, 1)}) rotate(${mix(s, -5, 0)}deg)`, ...style,
      }}
    >
      {children}
    </div>
  );
};

/** A flat block of colour that slides in from the side, with the text inside. */
export const Slab = ({at, from = -1, color, children, style}: {
  at: number; from?: number; color: string; children?: ReactNode; style?: CSSProperties;
}) => {
  const s = useSpring(at, true);
  return (
    <div style={{position: 'absolute', background: color, transform: `translateX(${mix(s, from * 1200, 0)}px)`, ...style}}>
      {children}
    </div>
  );
};
