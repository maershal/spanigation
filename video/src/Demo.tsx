import {Audio, Series} from 'remotion';
import music from './assets/music.mp3';
import {SCENES} from './timeline';

export const Demo = () => (
  <>
    <Audio src={music} />
    <Series>
      {SCENES.map(({id, component: Scene, duration}) => (
        <Series.Sequence key={id} name={id} durationInFrames={duration}>
          <Scene />
        </Series.Sequence>
      ))}
    </Series>
  </>
);
