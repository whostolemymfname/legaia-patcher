# Mistfall Play artwork brief

## Art in alpha 3

The five supplied WebP files are used as delivered. [The 2048 × 422 cover](art/banner.webp) appears on Play and in the editor. The [lake](landscape.js) stays behind live and saved party information. The [1024 × 1024 logo](android/res/drawable-nodpi/mistfall_play.webp) is the Android launcher resource and the disc tile image.

The 1024 × 1024 transparent [Vahn](art/vahn.webp), [Noa](art/noa.webp) and [Gala](art/gala.webp) portraits use individual CSS positioning and a circular crop. The offline bundle holds each WebP once. No file access or network requests are needed to display the art.

## UI symbols

[icons.js](icons.js) contains 35 original vector designs on a 24-unit grid. The faceted versions are for dark backgrounds. The outlines use currentColor and work on light buttons or as inactive stars. Run `node export-icons.cjs /path/to/output` to export both sets as individual SVGs. Rebuild both offline editions with `python3 build.py` after changing artwork.

## Optional finishing touches

The cover, three portraits, launcher icon and UI icons are complete. The highest priority for additional art is a low-contrast companion background, followed by a transparent gold wordmark and a launch-only illustration. A separate 1024 × 1024 transparent green orb and leaves without lettering would also give the app a compact emblem for small spaces. Keep the backgrounds free of letters and buttons.

## Recommended future art sizes

All sizes are **width × height in pixels**. Larger source art can keep its original resolution if the proportions and safe areas work.

| Asset | Size | Composition |
| --- | --- | --- |
| Main header | **2280 × 470** | One wide scene for the launcher and editor. Extend the scenery all the way to the edges. |
| Android launcher icon | **1024 × 1024** | Use one bold, recognizable mark with room around it. Center the mark in the middle 600 px diameter. Supply the mark and full-bleed background separately plus a flat preview. |
| Party portraits | **512 × 512 each** | Three transparent head-and-shoulders portraits, one file per hero. Match the eye line, head size and lighting. Keep faces clear at 48 px. |
| Mistfall wordmark | **SVG** or **1600 × 400** | Transparent. Keep separate from the scenery. Include a version readable against dark blue. |
| Top screen background | **1920 × 1080** | Optional launcher or splash art. Keep it separate from gameplay. |
| Lower screen background | **1240 × 1080** | Optional. Use low contrast beneath the party cards, controls and meters. |
| Small interface icons | **SVG** or **128 × 128 each** | Optional. Simple silhouettes with consistent stroke weight, readable at 24 px. |

## Header crop

- Put the main landmark near **(1450, 235)**. Keep the most important detail inside **x = 1250–1670** and **y = 160–310**. The shorter editor header crops the top and bottom.
- Keep the left third dark and quiet for the title. The right edge can sit behind the clock and gold count.
- Check a full-size preview and a short center crop. Keep titles, buttons, stat bars and character names out of the background. Mistfall draws them at runtime.

## Files to hand over

Use **sRGB** and export PNG or lossless WebP. Preserve alpha for portraits and marks. Include the layered originals if available, especially for the landscape, lettering and icon. An extra-large working file is fine if the exports keep these proportions.

The two full-screen backgrounds and a separate wordmark are optional future additions. Asset changes require rebuilding the app.
