# Presentation

Slides that show how JavaCrypt works, written in LaTeX (Beamer) in English. They are also shown on the project page, as a web presentation (`../presentation-web`) and as a PDF download.

Build the PDF with a TeX Live installation that has Beamer and TikZ:

```bash
cd presentation
pdflatex javacrypt.tex
pdflatex javacrypt.tex   # twice, for the footer and the sections
```

The PDF is not kept in the repository. The workflow `presentation.yml` builds it on every change and offers it as a download, and the project page builds it too.

## Design

The slides use the Beamer design of the TU Ilmenau (`beamer*themeTUIl.sty`): the colours, the fonts and the layout. The logos and the photos of the template are not part of this project. The logo is removed from the footer in `beamerouterthemeTUIl.sty`, and the title page of `javacrypt.tex` has its own decoration instead of a photo.
