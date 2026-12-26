import {AbsoluteFill, Img, useCurrentFrame} from 'remotion';
import icon from '../assets/icon.png';
import {mix, Slab, useSpring, Word} from '../motion';
import {C} from '../theme';

const PROMISES = [
  {text: 'Offline.', at: 133, bg: C.red, ink: C.paper, width: 740},
  {text: 'Po polsku.', at: 148, bg: C.yellow, ink: C.ink, width: 860},
  {text: 'Bez konta.', at: 163, bg: C.red, ink: C.paper, width: 980},
];

export const Finale = () => {
  const frame = useCurrentFrame();
  const drop = useSpring(6);
  const dock = useSpring(42, true);
  const beat = useSpring(240);
  return (
    <AbsoluteFill style={{background: C.ink, overflow: 'hidden'}}>
      {frame < 60 && (
        <div style={{transform: `translateY(${mix(dock, 0, -1900)}px)`}}>
          <Slab at={0} color={C.red} style={{left: 0, right: 0, top: 0, height: 480}} />
          <Slab at={3} from={1} color={C.yellow} style={{left: 0, right: 0, top: 480, height: 960}} />
          <Slab at={6} color={C.red} style={{left: 0, right: 0, top: 1440, height: 480}} />
        </div>
      )}
      {[C.red, C.yellow, C.red].map((color, i) => (
        <Slab key={i} at={58 + i * 3} from={1} color={color} style={{left: 520, right: 0, top: 150 + [0, 100, 300][i], height: [100, 200, 100][i]}} />
      ))}
      <Img
        src={icon}
        style={{
          position: 'absolute', left: 70, top: 150, width: 400, transformOrigin: '0 0',
          transform: `translate(${mix(dock, 70, 0)}px, ${mix(dock, 410, 0) + mix(drop, -1500, 0)}px) scale(${mix(dock, 2, 1)})`,
        }}
      />
      <Word at={60} size={156} color={C.yellow} style={{position: 'absolute', left: 66, top: 600}}>Spanigation.</Word>
      <div style={{position: 'absolute', left: 70, top: 800}}>
        <Word at={75} size={124}>Hiszpański,</Word>
        <div style={{display: 'flex', gap: 30, marginTop: 8}}>
          <Word at={90} size={124}>który</Word>
          <Word at={98} size={124}>wreszcie</Word>
        </div>
        <div style={{display: 'flex', gap: 30, marginTop: 8}}>
          <Word at={105} size={124}>ma</Word>
          <Word at={113} size={124}>sens.</Word>
        </div>
      </div>
      {PROMISES.map(({text, at, bg, ink, width}, i) => (
        <Slab key={text} at={at} from={-1} color={bg} style={{left: 0, top: 1250 + i * 176, height: 176, width: width + (beat > 0 ? Math.sin(Math.min(1, beat) * Math.PI) * 50 : 0)}}>
          <Word at={at + 2} size={128} color={ink} style={{position: 'absolute', left: 70, top: 14}}>{text}</Word>
        </Slab>
      ))}
    </AbsoluteFill>
  );
};
