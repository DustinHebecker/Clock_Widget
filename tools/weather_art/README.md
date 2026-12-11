# Weather artwork

`art.js` describes the weather pictures as SVG (gradients, turbulence-displaced cloud edges, glows).
`render.js` rasterises them into the app:

```bash
node tools/weather_art/render.js app/src/main/res/drawable-nodpi /tmp/weather_gallery.png
```

* `wxw_<kind>.webp` – wide 3:2 scene (900 × 600) for the widget's main picture.
  The subject sits in the upper part; the widget lays the temperature over the lowest ~20 %.
* `wx_<kind>.webp` – square icon (192 × 192) for the forecast row and the detail screen.

Requirements: Playwright with Chromium, Python with Pillow (WebP). The script warns when a
picture touches the canvas border (would look cut off in the widget).
