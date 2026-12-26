import {AbsoluteFill, random, Sequence, useCurrentFrame} from 'remotion';
import {IRREGULAR, NUMBERS, TENER_CHAOS} from '../content';
import {mix, Slab, useSpring, Word} from '../motion';
import {C, DISPLAY, TEXT} from '../theme';

export const Problem = () => (
  <AbsoluteFill style={{background: C.ink, overflow: 'hidden'}}>
    <Sequence name="tener / tuve / tenía" durationInFrames={60}><ThreeForms /></Sequence>
    <Sequence name="16 czasów" from={60} durationInFrames={75}><Chaos /></Sequence>
    <Sequence name="Setki form" from={135}><Hundreds /></Sequence>
  </AbsoluteFill>
);

const STRIPES = [
  {form: 'tener', pl: 'mieć', at: 0, bg: C.red, ink: C.paper},
  {form: 'tuve', pl: 'miałem', at: 15, bg: C.yellow, ink: C.ink},
  {form: 'tenía', pl: 'też miałem', at: 30, bg: C.red, ink: C.paper},
];

const ThreeForms = () => (
  <>
    {STRIPES.map(({form, pl, at, bg, ink}, i) => (
      <Slab key={form} at={at} from={i % 2 ? 1 : -1} color={bg} style={{left: 0, right: 0, top: i * 640, height: 640}}>
        <div style={{position: 'absolute', left: 70, top: 130}}>
          <Word at={at + 2} size={330} color={ink}>{form}</Word>
          <Word at={at + 7} size={84} color={ink} style={{fontFamily: TEXT, fontWeight: 700, marginTop: 22}}>{pl}</Word>
        </div>
      </Slab>
    ))}
  </>
);

const Chaos = () => {
  const block = useSpring(15);
  return (
    <>
      {TENER_CHAOS.map((form, i) => <Falling key={form} form={form} index={i} />)}
      <AbsoluteFill style={{alignItems: 'center', justifyContent: 'center'}}>
        <div style={{background: C.yellow, padding: '50px 60px 66px', transform: `scale(${block}) rotate(${mix(block, 14, -4)}deg)`}}>
          <Word at={16} size={440} color={C.ink}>{NUMBERS.tenses}</Word>
          <Word at={23} size={196} color={C.ink}>czasów</Word>
          <Word at={30} size={118} color={C.ink}>i konstrukcji.</Word>
        </div>
      </AbsoluteFill>
    </>
  );
};

const Falling = ({form, index}: {form: string; index: number}) => {
  const s = useSpring(index);
  const frame = useCurrentFrame();
  const turn = (random(form) - 0.5) * 50;
  const x = 30 + (index % 3) * 330 + random(form + 'x') * 60;
  const y = 40 + Math.floor(index / 3) * 310 + random(form + 'y') * 90;
  const drift = Math.sin(frame / 7 + index) * 8;
  return (
    <div
      style={{
        position: 'absolute', left: x, top: y, fontFamily: DISPLAY, fontWeight: 800, letterSpacing: '-0.02em',
        fontSize: 92 + random(form + 's') * 50, color: [C.paper, C.yellow, C.paper, C.red][index % 4], whiteSpace: 'nowrap',
        transform: `translateY(${mix(s, -1500, drift)}px) rotate(${mix(s, turn * 4, turn)}deg)`,
      }}
    >
      {form}
    </div>
  );
};

const ROWS = 12;

const Hundreds = () => {
  const frame = useCurrentFrame();
  const push = useSpring(0, true);
  return (
    <>
      {Array.from({length: ROWS}, (_, row) => (
        <div
          key={row}
          style={{
            position: 'absolute', top: row * 162 - 6, left: 0, display: 'flex', gap: 44, fontFamily: DISPLAY, fontWeight: 800,
            fontSize: 128, color: row % 2 ? '#5A2A20' : '#4A3A1C', whiteSpace: 'nowrap',
            transform: `translateX(${(row % 2 ? -900 : 0) + (row % 2 ? 1 : -1) * (push * 260 + frame * 5)}px)`,
          }}
        >
          {IRREGULAR.map((_, i) => <span key={i}>{IRREGULAR[(i + row * 7) % IRREGULAR.length]}</span>)}
        </div>
      ))}
      <Slab at={0} color={C.red} style={{left: 0, top: 480, width: 1000, height: 330}}>
        <Word at={2} size={310} style={{position: 'absolute', left: 70, top: -10}}>Setki</Word>
      </Slab>
      <Slab at={13} from={1} color={C.yellow} style={{left: 0, width: 1080, top: 810, height: 230}}>
        <Word at={15} size={128} color={C.ink} style={{position: 'absolute', left: 70, top: 44}}>nieregularnych</Word>
      </Slab>
      <Slab at={28} color={C.red} style={{left: 0, top: 1040, width: 1000, height: 330}}>
        <Word at={30} size={310} style={{position: 'absolute', left: 70, top: -30}}>form.</Word>
      </Slab>
    </>
  );
};
