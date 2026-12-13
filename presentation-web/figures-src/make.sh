#!/bin/sh
# Turns the TikZ files of this folder into SVG files in ../src/figures.
# Needs latex and dvisvgm (TeX Live). The result is committed, the build does not need LaTeX.
# Text becomes paths (--no-fonts), so no font is needed in the browser. The size is
# scaled to the slide: 1 pt of the PDF slide (453.5 pt wide) is 2.8222 px of the 1280 px slide.
set -eu
cd "$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
for source in *.tex; do
  [ "$source" = figure-styles.tex ] && continue
  name=${source%.tex}
  latex -interaction=nonstopmode -halt-on-error -output-directory "$work" "$source" >/dev/null 2>&1
  dvisvgm --no-fonts --output="$work/$name.svg" "$work/$name.dvi" >/dev/null 2>&1
  perl -pe "s/(width|height)='([0-9.]+)pt'/\$1.'=\"'.sprintf('%.1f',\$2*2.8222).'\"'/ge" \
    "$work/$name.svg" >"../src/figures/$name.svg"
  echo "src/figures/$name.svg"
done
