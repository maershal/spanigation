import {AbsoluteFill, Sequence, useCurrentFrame} from 'remotion';
import {AllyScreen, DominoScreen, SniperScreen, SudokuScreen} from '../app/GameScreens';
import {Backdrop, Camera, Heading} from '../app/stage';
import {mix, Slab, useSpring, Word} from '../motion';
import {C} from '../theme';

/** The frame of the shot in „Runda snajperska”. */
const SHOT = 60;

export const Games = () => (
  <AbsoluteFill style={{background: C.ink, overflow: 'hidden'}}>
    <Sequence name="Tytuł" durationInFrames={45}><Title /></Sequence>
    <Sequence name="Runda snajperska" from={45} durationInFrames={75}>
      <Backdrop color={C.red} shape="circle" />
      <Camera zoom={1.18} at={30} focus={390}><SniperScreen shot={SHOT} /></Camera>
      <Sight />
      <Heading color={C.yellow} ink={C.ink} words={['Runda', 'snajperska.']} />
    </Sequence>
    <Sequence name="Sudoku" from={120} durationInFrames={60}>
      <Backdrop color={C.yellow} shape="band" />
      <Camera zoom={1.1} at={0} focus={350}><SudokuScreen /></Camera>
      <Heading color={C.red} ink={C.paper} words={['Sudoku', 'czasowników.']} />
    </Sequence>
    <Sequence name="Domino" from={180} durationInFrames={60}>
      <Backdrop color={C.red} shape="circle" />
      <Camera zoom={1.1} at={0} focus={350}><DominoScreen /></Camera>
      <Heading color={C.yellow} ink={C.ink} words={['Domino', 'ze słów.']} />
    </Sequence>
    <Sequence name="Sojusznik czy zdrajca" from={240} durationInFrames={60}>
      <Backdrop color={C.yellow} shape="circle" />
      <Camera zoom={1.28} at={0} focus={275}><AllyScreen /></Camera>
      <Heading color={C.red} ink={C.paper} words={['Sojusznik', 'czy zdrajca?']} />
    </Sequence>
  </AbsoluteFill>
);

const Title = () => (
  <>
    <Slab at={0} color={C.yellow} style={{left: 0, right: 0, top: 480, height: 440}}>
      <Word at={1} size={300} color={C.ink} style={{position: 'absolute', left: 70, top: 40}}>A do</Word>
    </Slab>
    <Slab at={12} from={1} color={C.red} style={{left: 0, right: 0, top: 920, height: 480}}>
      <Word at={8} size={130} style={{position: 'absolute', left: 74, top: 40}}>tego</Word>
      <Word at={15} size={246} style={{position: 'absolute', left: 66, top: 180}}>minigry.</Word>
    </Slab>
    <Pieces />
  </>
);

/** Flat signs of the four games: a sight, a board, a domino and two faces of a coin. */
const Pieces = () => {
  const s = [useSpring(4), useSpring(12), useSpring(20), useSpring(28)];
  return (
    <svg viewBox="0 0 1080 1920" style={{position: 'absolute', inset: 0}}>
      <g transform={`translate(170 270) scale(${s[0]})`} fill="none" stroke={C.red} strokeWidth={24}>
        <circle r={80} /><path d="M0,-125V-40M0,40V125M-125,0H-40M40,0H125" />
      </g>
      <g transform={`translate(900 270) scale(${s[1]})`}>
        {Array.from({length: 9}, (_, i) => <rect key={i} x={(i % 3) * 78 - 114} y={Math.floor(i / 3) * 78 - 114} width={70} height={70} fill={[C.yellow, C.red, C.paper, C.paper, C.yellow, C.red, C.red, C.paper, C.yellow][i]} />)}
      </g>
      <g transform={`translate(230 1610) rotate(-16) scale(${s[2]})`}>
        <rect x={-160} y={-82} width={320} height={164} fill={C.paper} /><rect x={-5} y={-62} width={10} height={124} fill={C.ink} />
        {[[-120, -42], [-40, 42], [-80, 0], [50, -42], [110, 42]].map(([x, y]) => <circle key={x} cx={x} cy={y} r={17} fill={C.red} />)}
      </g>
      <g transform={`translate(850 1610) scale(${s[3]})`}>
        <path d="M0,-125A125,125 0 0 0 0,125Z" fill={C.yellow} /><path d="M0,-125A125,125 0 0 1 0,125Z" fill={C.red} />
        <circle cx={-48} cy={-25} r={17} fill={C.ink} /><path d="M30,-45l40,40m0,-40l-40,40" stroke={C.ink} strokeWidth={15} />
        <path d="M-65,45Q-30,80 0,55T65,65" fill="none" stroke={C.ink} strokeWidth={15} />
      </g>
    </svg>
  );
};

/** The sight searches over the card, locks on the form and recoils at the shot. */
const Sight = () => {
  const frame = useCurrentFrame();
  const lock = useSpring(36, true);
  const kick = Math.sin(Math.min(1, useSpring(SHOT)) * Math.PI);
  const leave = useSpring(SHOT + 9, true);
  const x = mix(lock, 540 + Math.sin(frame / 7) * 330, 540);
  const y = mix(lock, 1150 + Math.cos(frame / 5) * 260, 1122);
  return (
    <svg viewBox="-300 -300 600 600" style={{position: 'absolute', left: x - 300, top: y - 300, width: 600, transform: `scale(${(mix(lock, 1.2, 0.86) + kick * 0.35) * Math.max(0, 1 - leave)})`}}>
      <g fill="none" stroke={C.red} strokeWidth={22}>
        <circle r={210} /><path d="M0,-285V-150M0,150V285M-285,0H-150M150,0H285" />
      </g>
    </svg>
  );
};
