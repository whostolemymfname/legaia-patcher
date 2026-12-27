# Mistfall artwork brief

## Current artwork

The supplied WebP files are bundled at their original sizes. The artwork fits each screen through CSS. No external files or network access are needed at runtime.

| File | Source pixels | Placement |
| --- | --- | --- |
| [Orb](art/orb.webp) | 1024 × 1024 | Composed behind the gold lettering for the opening and Play |
| [Wordmark](art/wordmark.webp) | 2048 × 512 | Transparent gold lettering, also used in the patch editor header |
| [Gimard](art/gimard.webp) | 384 × 384 | AI-assisted illustration based on the supplied battle screenshots. Used in the preview and when a matching model pose is unavailable. |
| [Battle](art/battle.webp) | 1344 × 756 | Behind Play and the automatic battle dashboard |
| [Genesis Tree](art/genesis.webp) | 1065 × 928 | Field and Party first background, dimmed behind Arts |
| [Panoramic cover](art/banner.webp) | 2048 × 422 | Patch editor |
| [Android icon](android/res/drawable-nodpi/mistfall_play.webp) | 1024 × 1024 | Adaptive Android foreground with the supplied gold [lettering](android/res/drawable-nodpi/mistfall_wordmark.webp) layered over the globe |

The [lake](landscape.js) is still used for the offline Party view before a card or sample is opened. The opening plays once when the app loads, can be skipped and respects the browser’s reduced motion setting. All artwork lives outside the game display.

Alpha 12 uses the new transparent [Vahn](art/vahn.webp) and [Gala](art/gala.webp) portraits at 512 × 512, [Noa](art/noa.webp) at 1024 × 1024 and the updated Genesis Tree. Each hero has separate CSS framing for [Party](dashboard.css) and the circular [Arts](style.css) icons. The offline bundle holds each WebP once. No file access or network requests are needed to display the art.

The companion title uses the existing transparent [globe](art/orb.webp) in a 28 px slot beside Mistfall. The other sparkle icons keep their original meaning.

## UI symbols

[icons.js](icons.js) contains 36 original vector designs on a 24-unit grid. The faceted versions are for dark backgrounds. The outlines use currentColor and work on light buttons or as inactive stars. Run `node export-icons.cjs /path/to/output` to export both sets as individual SVGs. Rebuild the internal UI with `python3 build.py` after changing artwork.

## Recommended future art sizes

All sizes are **width × height in pixels**. Larger source art can keep its original resolution if the proportions and safe areas work.

| Asset | Size | Composition |
| --- | --- | --- |
| Main header | **2280 × 470** | A wide scene for the patch editor. Extend the scenery all the way to the edges. |
| Android launcher icon | **1024 × 1024** | Use one bold, recognizable mark with room around it. Center the mark in the middle 600 px diameter. Supply the mark and full-bleed background separately plus a flat preview. |
| Party portraits | **512 × 512 each** | Three transparent head-and-shoulders portraits, one file per hero. Match the eye line, head size and lighting. Keep faces clear at 48 px. |
| Mistfall wordmark | **SVG** or **1600 × 400** | Transparent. Keep separate from the scenery. Include a version readable against dark blue. |
| Top screen background | **1920 × 1080** | Landscape art for Play. Keep it separate from gameplay. |
| Lower screen background | **1240 × 1080** | Use low contrast beneath the party cards, controls and meters. |
| Small interface icons | **SVG** or **128 × 128 each** | Optional. Simple silhouettes with consistent stroke weight, readable at 24 px. |

## Header crop

- Put the main landmark near **(1450, 235)**. Keep the most important detail inside **x = 1250–1670** and **y = 160–310**. The shorter editor header crops the top and bottom.
- Keep the left third dark and quiet for the title. The right edge can sit behind the clock and gold count.
- Check a full-size preview and a short center crop. Keep titles, buttons, stat bars and character names out of the background. Mistfall draws them at runtime.

## Files to hand over

Use **sRGB** and export PNG or lossless WebP. Preserve alpha for portraits and marks. Include the layered originals if available, especially for the landscape, lettering and icon. An extra-large working file is fine if the exports keep these proportions.

Rebuild the Android package after changing artwork.
