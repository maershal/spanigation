import {AbsoluteFill, Sequence, useCurrentFrame} from 'remotion';
import type {ReactNode} from 'react';
import {GuideScreen} from '../app/GuideScreen';
import {Phone, PHONE_SCALE} from '../app/Phone';
import {PracticeScreen} from '../app/PracticeScreen';
import {VerbScreen} from '../app/VerbScreen';
import {mix, Slab, useSpring, Word} from '../motion';
import {C} from '../theme';

/** Cuts in frames from the start of the scene. */
const CUT = {answer: 75, why: 135, table: 240, guide: 345, end: 450};
const REVEAL = CUT.answer;
const KNOW = 225;

export const AppDemo = () => {
  const frame = useCurrentFrame();
  return (
    <AbsoluteFill style={{background: C.ink, overflow: 'hidden'}}>
      <Sequence name="Pytanie" durationInFrames={CUT.answer}>
        <Backdrop color={C.red} shape="circle" />
        <Camera><PracticeScreen frame={frame} reveal={REVEAL} know={KNOW} /></Camera>
        <Heading color={C.yellow} ink={C.ink} words={['Runda:', '10 kart.']} />
      </Sequence>
      <Sequence name="Odpowiedź" from={CUT.answer} durationInFrames={CUT.why - CUT.answer}>
        <Backdrop color={C.yellow} shape="band" />
        <Camera><PracticeScreen frame={frame} reveal={REVEAL} know={KNOW} /></Camera>
        <Heading color={C.red} ink={C.paper} words={['Stuknij.', 'Sprawdź.']} />
      </Sequence>
      <Sequence name="Dlaczego ta forma" from={CUT.why} durationInFrames={CUT.table - CUT.why}>
        <Backdrop color={C.red} shape="band" />
        <Camera zoom={1.5} at={0} back={75} focus={522}><PracticeScreen frame={frame} reveal={REVEAL} know={KNOW} explain={CUT.why + 15} /></Camera>
        <Heading color={C.yellow} ink={C.ink} words={['Dlaczego', 'ta forma?']} />
      </Sequence>
      <Sequence name="Tabela odmiany" from={CUT.table} durationInFrames={CUT.guide - CUT.table}>
        <Backdrop color={C.yellow} shape="circle" />
        <Camera zoom={1.22} at={50} focus={440}><VerbScreen /></Camera>
        <Heading color={C.red} ink={C.paper} words={['Cała', 'odmiana.']} />
      </Sequence>
      <Sequence name="Przewodnik" from={CUT.guide} durationInFrames={CUT.end - CUT.guide}>
        <Backdrop color={C.red} shape="circle" />
        <Camera zoom={1.22} at={48} focus={500}><GuideScreen /></Camera>
        <Heading color={C.yellow} ink={C.ink} words={['Gramatyka', 'po polsku.']} />
      </Sequence>
    </AbsoluteFill>
  );
};

const HEADING = 400;

/** Covers the top, so the phone can grow behind it. */
const Heading = ({color, ink, words}: {color: string; ink: string; words: [string, string]}) => (
  <Slab at={0} color={color} style={{left: 0, right: 0, top: 0, height: HEADING}}>
    <div style={{position: 'absolute', left: 70, top: 92}}>
      <Word at={3} size={138} color={ink}>{words[0]}</Word>
      <Word at={15} size={138} color={ink}>{words[1]}</Word>
    </div>
  </Slab>
);

const Backdrop = ({color, shape}: {color: string; shape: 'circle' | 'band'}) => {
  const s = useSpring(0, true);
  return shape === 'circle'
    ? <div style={{position: 'absolute', left: 540 - 620, top: 1180 - 620, width: 1240, height: 1240, borderRadius: '50%', background: color, transform: `scale(${s})`}} />
    : <div style={{position: 'absolute', left: -200, right: -200, top: 900, height: 560, background: color, transform: `rotate(-14deg) scaleX(${s})`}} />;
};

/** Holds the phone and moves in on [focus], a height on the screen in dp, from frame [at] to [back]. */
const Camera = ({children, zoom = 1, at = 0, back, focus = 370}: {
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
