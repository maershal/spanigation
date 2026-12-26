import {AbsoluteFill, Sequence, useCurrentFrame} from 'remotion';
import {GuideScreen} from '../app/GuideScreen';
import {PracticeScreen} from '../app/PracticeScreen';
import {Backdrop, Camera, Heading} from '../app/stage';
import {VerbScreen} from '../app/VerbScreen';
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
