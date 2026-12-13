# Web presentation

The slides of `../presentation/javacrypt.tex` as a web page for talks in the browser. It is a small Reveal.js application and does not depend on the Hugo site. The Beamer PDF stays the second, independent form of the same talk. The two are written separately, a change in one is not copied to the other by a tool.

On the project page it is published at `/presentation/`, the PDF at `/pdf/javacrypt.pdf`.

## Run it

You need Node.js 22 or newer.

```bash
cd presentation-web
npm ci
npm start      # builds dist/ and serves http://127.0.0.1:8080/presentation/
```

`npm run build` only builds `dist/`. The folder is plain static files and also opens from the file system (`dist/index.html`). If `../presentation/javacrypt.pdf` exists (see `../presentation/README.md`), `npm start` serves it at `/pdf/javacrypt.pdf` for the download link.

## Test it

```bash
npx playwright install chromium   # once
npm test
```

The tests (Playwright, `tests/`) open every slide in seven window sizes (16:9 from 800 to 3840 pixels wide, a 4:3 projector, a phone) and check that nothing is cut off or runs into the footer. They also check the keys, the buttons, full screen, that nothing moves, that no request leaves the own host, that formulas and chemistry formulas render, and that `dist/` contains no file that is not used. They also compare the slides with `../presentation/javacrypt.pdf`: the same number of slides, the same title and subtitle on every slide. Without the PDF these two checks are skipped on your machine (in the workflow a missing PDF fails them). They run in the workflow `site.yml`, and a failure fails the workflow.

`npm run screenshots` writes a picture of every slide to `screenshots/` (16:9 and 4:3) for a look by eye. Do that after every change of a slide, the tests do not see what looks wrong.

## Layout

```
src/index.html      all slides, one <section> per slide
src/theme.css       the Beamer design (TU Ilmenau colours) on a 1280 x 720 px slide
src/init.js         Reveal settings, footer, buttons
src/figures/*.svg   figures, made from TikZ (see below), committed
figures-src/        the TikZ sources and make.sh
scripts/build.mjs   copies src/ and the used files of the dependencies to dist/
scripts/serve.mjs   a tiny local server for npm start and the tests
tests/              Playwright tests
```

## Write a slide

A slide is a `<section data-section="Name of the section">` in `src/index.html`. The footer and the number come from the script.

```html
<section data-section="Math basics">
  <h2>Title</h2>
  <p class="subtitle">Subtitle</p>
  <div class="content">
    <ul><li>An item with $a^2 + b^2 = c^2$</li></ul>
  </div>
</section>
```

- Formulas use KaTeX: `$...$` inline, `$$...$$` as a block. Chemistry with mhchem: `$\ce{2H2 + O2 -> 2H2O}$`.
- Building blocks in `theme.css`: `.columns` with `.wide` and `.narrow`, `.block` and `.block.alert` (title and body), `table.steps`, `pre.code`, `.small` and `.foot` for smaller text, `.centered`.
- There are no fragments, animations or transitions, on purpose. `theme.css` switches them off for the whole page.
- Syntax highlighting is not included (the plugin of Reveal.js is 900 KB with every language). Code is plain `<pre class="code">`.

## Figures from TikZ

`figures-src/name.tex` is a standalone TikZ file (the colours and styles are in `figure-styles.tex`), `figures-src/make.sh` turns every one of them into `src/figures/name.svg` (needs `latex` and `dvisvgm`). The size of an SVG is the size on the slide, a figure that was scaled in Beamer gets its width in the `style` attribute of the `<img>`. The text of the figure becomes paths, so write an `alt` text where it is used. The SVG is committed, the build needs no LaTeX.

## Dependencies

Reveal.js, KaTeX (with mhchem) and the font Arimo come from npm (`package.json`, `package-lock.json`) and are installed with `npm ci`. Dependabot proposes updates. `scripts/build.mjs` copies only the files the page uses into `dist/`, with their licences. KaTeX loads from `vendor/katex` (`katex.local` in `src/init.js`), the default of the Reveal.js math plugin would load it from a CDN. The fonts of KaTeX are woff2 only.

| Package | Licence |
|---|---|
| reveal.js | MIT |
| katex | MIT |
| @fontsource/arimo (Arimo) | SIL Open Font License 1.1 |
