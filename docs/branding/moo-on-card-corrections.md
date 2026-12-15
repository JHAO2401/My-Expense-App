# Card reference corrections

The user's first small, flat wallet-cat reference is the visual direction. The larger glossy mascot was the wrong treatment.

- Wallet artwork uses a new nine-colour flat atlas and a smaller placement. Original launcher/splash artwork and navigation peeks remain.
- Card waves now close at the actual bottom edge, including the corresponding page-footer waves.
- One card-finish resolver supplies the surface, mascot variant, number ink, outline and amount highlight. Ocean, Sunset, Evergreen, Gold, Silver and Rose now have coordinated colours in the editor and the saved card.
- Historical default colour IDs still follow the app theme. Explicit Graphite uses a separate colour ID so choosing it works independently of legacy defaults.
- Personal and group editors share the same four-column design picker and outlined Gallery controls. Group budget fields, existing copy, permissions, media handling and the pinned Save group card action are retained.
- The saved default-card star is retained while draft checkbox edits wait for Save.

The later [alignment and contrast correction](moo-on-card-alignment-contrast.md) fixes theme-dependent mascot offsets, reserves a stable slot for the eye control, and audits text across the light/dark palettes.

## Asset

Built-in imagegen was used for the reference extraction and colour variants.
Saved asset: [moo_on_wallet_mascots_v2.png](../../app/src/main/res/drawable-nodpi/moo_on_wallet_mascots_v2.png).
Source image remains in the generated-images directory; [import helper](../../tools/branding/Import-WalletMascots.ps1) validates the square three-column atlas and preserves alpha without re-encoding.

Cells, left to right: cream, gold, rose; lavender, graphite/silver, ocean; evergreen, sunset, champagne.

## Verification

Debug app and test APKs built successfully and the app was installed on the connected Infinix X6871. The full unit suite passed, including coordinated finish selection across all app themes, legacy defaults and text contrast. All 36 card/editor device checks passed, including live Gold/Silver/Rose editor ink, framed names, saved default stars, group edit permissions, save accessibility, privacy, card flips and wallet selection.

The subsequent navigation/theme refinement also passed its full unit build and 16 device regressions: pages remain full width throughout a held drag and switch in place on release; finite navigation, child card/list gestures, centred navigation labels, colour persistence and one-time migration of old system-mode preferences are covered. Normal and 160% navigation typography and the new Light mode / Dark mode picker were visually inspected. Follow system is no longer offered.

The editor comparison preview's personal-card dependency showed an older cached layout; the installed APK's editor was verified by the device tests. The standalone final card gallery shows the smaller flat sprites and waves reaching the bottom edge.

## Final imagegen prompt

Use case: precise-object-edit / background-extraction.
Asset type: production Android wallet mascot atlas, ONE square PNG with a regular 3-column by 3-row grid of NINE isolated wallet-cat sprites on TRUE TRANSPARENT alpha.
Input image roles: The FIRST of the four attached user images (the small flat cream cat in a yellow wallet holding a debit card, with a small V mouth, simple dot eyes and short ears) is the ONLY identity/style reference and edit target. The second image shows the WRONG oversized round, glossy mascot: do NOT follow it. The third and fourth images are UI error examples, NOT identity references.
Primary request: faithfully extract and cleanly upscale the FIRST reference's exact little hand-drawn cat-wallet illustration. Preserve its simple short body, relatively small head, two plain dot eyes, tiny V mouth, peach cheek marks, thin rounded chocolate outlines, flat pale butter-yellow wallet with horizontal clasp, and small tilted debit card at lower left. It must look like the first reference rather than a new character. Keep the same pose and silhouette in all cells. No big round head, oversized eyes, shiny 3D shading, gradients, furry details, eyelashes, teeth or new facial expression. Small accent rays and a subtle flat oval under the wallet may remain. Do NOT include the separate paw stamp at the right, UI card, text labels, amounts, buttons or rounded UI frame.
Grid/layout: nine equal square cells, all subjects at identical scale and aligned optical centre. Each subject occupies around 72% of its cell width and 65% of its cell height, with at least 12% transparent padding at every edge. All sprites must stay entirely inside their own cells; no dividers, cell background or grid. Ideally 1536x1536 pixels.
ROW 1: (1) original cream cat with pale yellow wallet and chocolate outlines, exactly as first reference; (2) same flat cat with warm gold wallet, suitable for a black/gold theme but no glossy rendering; (3) same with pastel rose-pink wallet and cocoa outlines.
ROW 2: (1) lavender wallet and muted plum outlines; (2) graphite/silver-grey wallet and dark neutral outlines, cream-white cat; (3) ice/ocean blue wallet and navy outlines.
ROW 3: (1) evergreen/teal wallet and deep forest outlines; (2) muted sunset burgundy wallet and deep rose-brown outlines; (3) soft champagne-gold wallet and warm brown outlines.
Keep the cat's face, proportions, debit card, pose and flat line-art style unchanged across all nine; change ONLY wallet/outline colour for each variant. The tiny DEBIT text on the card may remain if legible, otherwise do not add any lettering. True transparent empty cells/gutters/background, not a checkerboard or painted white background. No glow, no 3D gloss, no large cast shadows.
