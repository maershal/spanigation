import type {CSSProperties, ReactNode} from 'react';
import {interpolate, useCurrentFrame} from 'remotion';
import {APP, C, TEXT} from '../theme';

/** Screens are laid out in dp, as in the app. */
export const SCREEN = {width: 344, height: 690};
export const PHONE_SCALE = 2;
const BEZEL = 20;

export const Phone = ({children}: {children: ReactNode}) => (
  <div style={{width: SCREEN.width * PHONE_SCALE + BEZEL * 2, height: SCREEN.height * PHONE_SCALE + BEZEL * 2, padding: BEZEL, borderRadius: 84, background: C.ink, boxShadow: `0 0 0 6px ${C.paper}`}}>
    <div style={{position: 'relative', width: '100%', height: '100%', borderRadius: 64, overflow: 'hidden', background: APP.background}}>
      <div style={{position: 'absolute', ...SCREEN, transform: `scale(${PHONE_SCALE})`, transformOrigin: '0 0', fontFamily: TEXT, fontWeight: 500, color: APP.text, fontSize: 16, lineHeight: 1.4}}>
        <div style={{display: 'flex', justifyContent: 'space-between', padding: '9px 24px 0', fontSize: 13, fontWeight: 600}}>
          <span>10:00</span>
          <span style={{width: 24, height: 12, borderRadius: 4, background: APP.text, marginTop: 3}} />
        </div>
        {children}
      </div>
    </div>
  </div>
);

const ICONS = {
  back: 'M19,12H5M12,5l-7,7l7,7',
  right: 'M9,6l6,6l-6,6',
  check: 'M5,13l4,4L19,7',
  repeat: 'M4,12a8,8 0,1 0,2.6 -5.9M4,4.5v4.2h4.2',
  star: 'M12,3.5l2.6,5.4l5.9,0.8l-4.3,4.1l1.1,5.9l-5.3,-2.9l-5.3,2.9l1.1,-5.9l-4.3,-4.1l5.9,-0.8z',
  mic: 'M12,3a3,3 0,0 1,3 3v5a3,3 0,0 1,-6 0V6a3,3 0,0 1,3 -3zM6,11a6,6 0,0 0,12 0M12,17v4M9,21h6',
  clock: 'M12,4a8,8 0,1 0,0.01 0M12,8v4l3,2',
  irregular: 'M12,4L3,20H21ZM12,10v4M12,16.9v0.2',
};

/** The icons of the app, from res/drawable. */
export const Icon = ({name, size = 24, color = 'currentColor', style}: {
  name: keyof typeof ICONS; size?: number; color?: string; style?: CSSProperties;
}) => (
  <svg viewBox="0 0 24 24" width={size} height={size} style={{flex: 'none', ...style}}>
    <path d={ICONS[name]} fill="none" stroke={color} strokeWidth={2} strokeLinecap="round" strokeLinejoin="round" />
  </svg>
);

const star = (x: number, y: number, far: number) => {
  const near = far * 0.27;
  return `M${x},${y - far}Q${x + near},${y - near} ${x + far},${y}Q${x + near},${y + near} ${x},${y + far}Q${x - near},${y + near} ${x - far},${y}Q${x - near},${y - near} ${x},${y - far}Z`;
};

/** The sign of a tense, as in ui/TenseSigns.kt. */
export const TenseTile = ({tense, size = 36, background = APP.heroDeep}: {tense: 'preterite' | 'imperfect'; size?: number; background?: string}) => (
  <svg viewBox="0 0 32 32" width={size} height={size} style={{borderRadius: size / 4, background, flex: 'none'}}>
    {tense === 'preterite'
      ? <circle cx={7.5} cy={16} r={4.5} fill="#fff" />
      : <path d="M-5,16q2.5,-8 5,0t5,0t5,0t5,0" fill="none" stroke="#fff" strokeWidth={2.4} strokeLinecap="round" />}
    <path d={star(24.3, 16, 6.5)} fill={APP.accent} />
  </svg>
);

/** A finger tap at frame [at]. */
export const Tap = ({at, x, y, color = APP.accent}: {at: number; x: number; y: number; color?: string}) => {
  const t = useCurrentFrame() - at;
  if (t < -6 || t > 9) return null;
  const size = interpolate(t, [-6, 0, 9], [30, 44, 96]);
  return (
    <div style={{position: 'absolute', left: x - size / 2, top: y - size / 2, width: size, height: size, borderRadius: '50%', border: `${interpolate(t, [-6, 0, 9], [15, 22, 3])}px solid ${color}`}} />
  );
};
