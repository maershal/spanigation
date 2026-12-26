import {AbsoluteFill, Img, interpolate, useCurrentFrame} from 'remotion';
import icon from '../assets/icon.png';
import {mix, Slab, useSpring, Word} from '../motion';
import {C} from '../theme';

const ICON_AT = 56;

export const Hook = () => {
  const frame = useCurrentFrame();
  const enter = useSpring(ICON_AT);
  const dive = useSpring(78, true);
  const shake = frame > 34 && frame < ICON_AT ? Math.sin(frame * 2.4) * interpolate(frame, [34, ICON_AT], [16, 0]) : 0;
  return (
    <AbsoluteFill style={{background: C.ink, overflow: 'hidden'}}>
      <Slab at={30} from={1} color={C.red} style={{left: 0, right: 0, top: 1140, height: 360}} />
      <div style={{position: 'absolute', left: 70, top: 420}}>
        <Word at={-4} size={162}>Hiszpańskie</Word>
        <Word at={9} size={176} color={C.yellow} style={{marginTop: 24}}>czasowniki</Word>
        <Word at={18} size={330} style={{marginTop: 6}}>Cię</Word>
      </div>
      <Scribble at={22} />
      <Word at={32} size={194} style={{position: 'absolute', left: 70 + shake, top: 1218}}>wkurzają?</Word>
      {frame >= ICON_AT && (
        <AbsoluteFill style={{alignItems: 'center', justifyContent: 'center'}}>
          <Img
            src={icon}
            style={{width: 760, transform: `rotate(${mix(enter, -14, 0)}deg) scale(${mix(enter, 0.1, 1) + mix(dive, 0, 5)})`}}
          />
        </AbsoluteFill>
      )}
    </AbsoluteFill>
  );
};

/** The annoyed zigzag next to „Cię”. */
const Scribble = ({at}: {at: number}) => {
  const s = useSpring(at, true);
  return (
    <svg viewBox="0 0 400 260" style={{position: 'absolute', left: 620, top: 830, width: 400}}>
      <polyline
        points="10,200 70,50 120,210 185,30 230,220 300,40 330,190 390,70" fill="none" stroke={C.red} strokeWidth={30}
        strokeLinejoin="miter" pathLength={1} strokeDasharray={1} strokeDashoffset={1 - Math.min(1, s)}
        visibility={s > 0.01 ? 'visible' : 'hidden'}
      />
    </svg>
  );
};
