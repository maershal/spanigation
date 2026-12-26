import {Player, type PlayerRef} from '@remotion/player';
import {useEffect, useRef, useState, type MouseEvent} from 'react';
import {createRoot} from 'react-dom/client';
import {Demo} from '../src/Demo';
import {DURATION, FPS, HEIGHT, WIDTH} from '../src/timeline';
import {fontsReady} from '../src/theme';
import board from './board.json';

const seconds = (frame: number) => (frame / FPS).toLocaleString('pl-PL', {minimumFractionDigits: 1, maximumFractionDigits: 1});

const App = () => {
  const player = useRef<PlayerRef>(null);
  const [frame, setFrame] = useState(0);
  useEffect(() => {
    const current = player.current!;
    const update = () => setFrame(current.getCurrentFrame());
    current.addEventListener('frameupdate', update);
    return () => current.removeEventListener('frameupdate', update);
  }, []);
  const open = (from: number, event: MouseEvent) => {
    player.current!.seekTo(from);
    player.current!.play(event);
  };
  const active = board.findLastIndex((shot) => frame >= shot.from);
  return (
    <>
      <section className="stage">
        <Player
          ref={player} component={Demo} durationInFrames={DURATION} fps={FPS} compositionWidth={WIDTH} compositionHeight={HEIGHT}
          controls loop initialFrame={50} style={{width: '100%'}} acknowledgeRemotionLicense
        />
        <p className="now">{seconds(frame)} s · {board[active].title}</p>
      </section>
      <section className="board">
        <h2>Storyboard</h2>
        <p>Stuknij ujęcie, żeby odtworzyć podgląd od tego miejsca.</p>
        <ol>
          {board.map((shot, i) => (
            <li key={shot.from}>
              <button onClick={(event) => open(shot.from, event)} aria-current={i === active}>
                <img src={`stills/${shot.frame}.jpg`} alt="" loading="lazy" />
                <span className="time">{seconds(shot.from)}–{seconds(shot.to)} s</span>
                <strong>{shot.title}</strong>
                <span className="copy">{shot.text}</span>
                <span className="motion">{shot.motion}</span>
              </button>
            </li>
          ))}
        </ol>
      </section>
    </>
  );
};

fontsReady.then(() => createRoot(document.getElementById('app')!).render(<App />));
