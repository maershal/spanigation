import {Series} from 'remotion';
import {SCENES} from './timeline';

export const Demo = () => (
  <Series>
    {SCENES.map(({id, component: Scene, duration}) => (
      <Series.Sequence key={id} name={id} durationInFrames={duration}>
        <Scene />
      </Series.Sequence>
    ))}
  </Series>
);
