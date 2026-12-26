import type {FC} from 'react';
import {Hook} from './scenes/Hook';
import {Problem} from './scenes/Problem';
import {AppDemo} from './scenes/AppDemo';
import {Games} from './scenes/Games';
import {More} from './scenes/More';
import {Numbers} from './scenes/Numbers';
import {Finale} from './scenes/Finale';

export const FPS = 30;
export const WIDTH = 1080;
export const HEIGHT = 1920;

/** Lengths in frames. The scenes follow each other without a gap. */
export const SCENES: {id: string; component: FC; duration: number}[] = [
  {id: 'Hook', component: Hook, duration: 90},
  {id: 'Problem', component: Problem, duration: 210},
  {id: 'AppDemo', component: AppDemo, duration: 450},
  {id: 'Games', component: Games, duration: 300},
  {id: 'More', component: More, duration: 150},
  {id: 'Numbers', component: Numbers, duration: 300},
  {id: 'Finale', component: Finale, duration: 300},
];

export const DURATION = SCENES.reduce((sum, scene) => sum + scene.duration, 0);
