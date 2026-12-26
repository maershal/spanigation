import {Composition, Folder} from 'remotion';
import {Demo} from './Demo';
import {DURATION, FPS, HEIGHT, SCENES, WIDTH} from './timeline';

const size = {fps: FPS, width: WIDTH, height: HEIGHT};

export const Root = () => (
  <>
    <Composition id="SpanigationDemo" component={Demo} durationInFrames={DURATION} {...size} />
    <Folder name="Scenes">
      {SCENES.map(({id, component, duration}) => (
        <Composition key={id} id={id} component={component} durationInFrames={duration} {...size} />
      ))}
    </Folder>
  </>
);
