# Demo wideo

Pionowy film o aplikacji: 1080 × 1920, 45 s, 30 kl./s, zrobiony w [Remotion](https://www.remotion.dev). Nie jest częścią aplikacji na Androida.

```
npm install
npm run studio     # podgląd w Remotion Studio
npm run check      # porównuje liczby i formy z content/ i testem biblioteki
npm run preview    # storyboard z odtwarzaczem w dist/
npm run render     # MP4 w out/, dopiero po zgodzie właściciela
```

Liczby i hiszpańskie formy są w [src/content.ts](src/content.ts), długości scen w [src/timeline.ts](src/timeline.ts). Po zmianie treści aplikacji uruchom `npm run check`.
