# Mistfall Play artwork brief

Start with the header, launcher icon and three portraits. All sizes are **width × height in pixels**. The header matches the current app canvas. The other sizes are recommended art masters for integration.

| Asset | Size | Composition |
| --- | --- | --- |
| Main header | **2280 × 470** | One wide landscape used on the launcher and behind the live Party title. Extend the scenery all the way to the edges. |
| Android launcher icon | **1024 × 1024** | Use one bold, recognizable mark with room around it. Center the mark in the middle 600 px diameter. Supply the mark and full-bleed background separately plus a flat preview. |
| Party portraits | **512 × 512 each** | Three transparent head-and-shoulders portraits, one file per hero. Match the eye line, head size and lighting. Keep faces clear at 48 px. |
| Mistfall wordmark | **SVG** or **1600 × 400** | Transparent. Keep separate from the scenery. Include a version readable against dark blue. |
| Top screen background | **1920 × 1080** | Optional launcher or splash art. Keep it separate from gameplay. |
| Lower screen background | **1240 × 1080** | Optional. Use low contrast beneath the party cards, controls and meters. |
| Small interface icons | **SVG** or **128 × 128 each** | Optional. Simple silhouettes with consistent stroke weight, readable at 24 px. |

## Header crop

- Put the main landmark near **(1450, 235)**. Keep the most important detail inside **x = 1250–1670** and **y = 160–310**. The compact companion header crops the top and bottom.
- Keep the left third dark and quiet for the title. The right edge can sit behind the clock and gold count.
- Check a full-size preview and a short center crop. Keep titles, buttons, stat bars and character names out of the background. Mistfall draws them at runtime.

## Files to hand over

Use **sRGB** and export PNG or lossless WebP. Preserve alpha for portraits and marks. Include the layered originals if available, especially for the landscape, lettering and icon. An extra-large working file is fine if the exports keep these proportions.

The [current header](landscape.js) is drawn in code. The two full-screen backgrounds and portraits are proposed additions. This brief is for the designer. Dropping artwork beside the APK does not change the installed app.
