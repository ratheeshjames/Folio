# Folio Offline Assets Guide

Folio operates **100% offline** with zero `INTERNET` permission, zero remote font downloads, and zero CDN requests.
Place optional static font binaries and local math renderer files at the exact paths below.

---

## 1. Bundled Local Fonts (`app/src/main/res/font/`)

`Type.kt` automatically detects and loads these `.ttf` binaries at runtime via `rememberBundledReaderTypefaces()`, falling back cleanly to platform sans/serif/monospace families if absent:

### Noto Sans (Reading Canvas Default & UI Chrome)
- `app/src/main/res/font/noto_sans_regular.ttf` (weight 400)
- `app/src/main/res/font/noto_sans_medium.ttf` (weight 500)
- `app/src/main/res/font/noto_sans_semibold.ttf` (weight 600)
- `app/src/main/res/font/noto_sans_bold.ttf` (weight 700)

### Noto Serif (Academic Long-Form Reading)
- `app/src/main/res/font/noto_serif_regular.ttf` (weight 400)
- `app/src/main/res/font/noto_serif_semibold.ttf` (weight 600)
- `app/src/main/res/font/noto_serif_bold.ttf` (weight 700)

### JetBrains Mono (LaTeX Source Editor & Code Blocks)
- `app/src/main/res/font/jetbrains_mono_regular.ttf` (weight 400)
- `app/src/main/res/font/jetbrains_mono_medium.ttf` (weight 500)
- `app/src/main/res/font/jetbrains_mono_bold.ttf` (weight 700)

All resource filenames must be lowercase ASCII with underscores and no hyphens.

---

## 2. Offline Math Renderer Assets (`app/src/main/assets/katex/`)

To enable full local KaTeX typesetting inside the hardened offline WebView (`LocalLatexWebView`), copy the self-contained distribution files into:

- `app/src/main/assets/katex/katex.min.js`
- `app/src/main/assets/katex/katex.min.css`
- `app/src/main/assets/katex/contrib/auto-render.min.js`
- `app/src/main/assets/katex/fonts/*.woff2` (KaTeX math font glyphs)

All WebView requests to external schemes (`http://`, `https://`, `ws://`, `wss://`) are strictly blocked via `shouldInterceptRequest` and Content Security Policy (`default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src file: data:; font-src data: file:;`).

Never reference remote CDN URLs anywhere in HTML templates, stylesheets, or font declarations.
