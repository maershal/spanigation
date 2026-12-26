import {AbsoluteFill, Sequence} from 'remotion';
import {PathScreen, ProgressScreen, VoiceScreen} from '../app/MoreScreens';
import {Backdrop, Camera, Heading} from '../app/stage';
import {C} from '../theme';

export const More = () => (
  <AbsoluteFill style={{background: C.ink, overflow: 'hidden'}}>
    <Sequence name="Ścieżka nauki" durationInFrames={45}>
      <Backdrop color={C.red} shape="band" />
      <Camera zoom={1.08}><PathScreen /></Camera>
      <Heading color={C.yellow} ink={C.ink} words={['Ścieżka:', '46 poziomów.']} />
    </Sequence>
    <Sequence name="Mówię" from={45} durationInFrames={45}>
      <Backdrop color={C.yellow} shape="circle" />
      <Camera zoom={1.08} focus={400}><VoiceScreen /></Camera>
      <Heading color={C.red} ink={C.paper} words={['Odpowiadaj', 'głosem.']} />
    </Sequence>
    <Sequence name="Postępy" from={90}>
      <Backdrop color={C.red} shape="circle" />
      <Camera zoom={1.08}><ProgressScreen /></Camera>
      <Heading color={C.yellow} ink={C.ink} words={['Mądre', 'powtórki.']} />
    </Sequence>
  </AbsoluteFill>
);
