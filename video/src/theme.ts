import {continueRender, delayRender} from 'remotion';
import extraBold from './assets/bricolage_extra_bold.ttf';
import bold from './assets/bricolage_bold.ttf';
import medium from './assets/figtree_medium.ttf';
import semiBold from './assets/figtree_semi_bold.ttf';
import textBold from './assets/figtree_bold.ttf';

/** The poster around the phone: the two colours of the app icon on a dark ground. */
export const C = {ink: '#17110F', red: '#CD090B', yellow: '#FFBE0B', paper: '#FFF4DC'};

/** LightPalette of the app (ui/theme/Palette.kt). */
export const APP = {
  background: '#EEF1FB', card: '#FFFFFF', text: '#10163A', secondary: '#4A5380', primary: '#2340D9',
  selection: '#DDE3FF', heroDeep: '#1B2FA8', heroLine: '#9AA8FF', accent: '#FFC53D', success: '#00694A',
  error: '#A8371F', help: '#7D4A00', idle: '#BCC3DE',
};

export const DISPLAY = 'Bricolage';
export const TEXT = 'Figtree';

const FONTS: [string, string, string][] = [
  [DISPLAY, extraBold, '800'],
  [DISPLAY, bold, '700'],
  [TEXT, medium, '500'],
  [TEXT, semiBold, '600'],
  [TEXT, textBold, '700'],
];

const waiting = delayRender('Loading fonts');
export const fontsReady = Promise.all(
  FONTS.map(async ([family, url, weight]) => {
    const face = new FontFace(family, `url(${url})`, {weight});
    document.fonts.add(await face.load());
  }),
);
fontsReady.then(() => continueRender(waiting));
