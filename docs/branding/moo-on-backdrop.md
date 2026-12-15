# Theme-coloured reference backdrop and fixed authentication logo

The user supplied a dark violet portrait background with mist, orbital lines and translucent folds, and asked for it to follow the selected app colour. A neutral monochrome adaptation retains that composition, then a runtime colour matrix maps its luminance into each palette. Light themes remain light; Brown, Gold and Silver remain dark. The brightest permitted tint preserves normal-text contrast.

Asset: [moo_on_ambient_background.png](../../app/src/main/res/drawable-nodpi/moo_on_ambient_background.png), opaque portrait PNG, adapted with the built-in imagegen tool. It is a reference-derived adaptation, not the original attachment bytes. The original generated file remains at `C:/Users/user/.codex/generated_images/01a1f73f-0324-7693-9fac-b025a6763673/exec-610fa89f-2c83-47fd-ae4c-a2ed728a429d.png`.

The image is decoded once per theme tree, centre-cropped without stretching, and drawn behind page content. Main navigation, groups, chat, detail screens, loading/error states and authentication use the same backdrop. Card artwork and the launch animation retain their own existing treatments.

Login and signup use the same fixed 144 dp square in a full-width centred slot. The visible alpha bounds of each themed wallet mascot are fitted and centred inside that square; different transparent margins in atlas cells no longer shift the illustration. The later [card alignment correction](moo-on-card-alignment-contrast.md) applies the same visible-bounds normalisation to wallet sprites on personal, group and payment cards. Navigation peeks retain their original rendering.

## Checks

Both debug APKs built successfully; all 221 unit tests passed, including foreground contrast against both backdrop tint endpoints in every palette. Nineteen regressions passed on the connected Infinix X6871: three new tests verify visible mascot pixel bounds across all seven sprites, stable real login/signup logo bounds across all palettes, and opaque image coverage with per-theme colour and surviving texture. Existing appearance persistence, large-text wallets, finite main-page swipes, full-width viewport coverage during gestures, navigation geometry and local inner-tab gestures also passed. The production home screen was visually inspected with the themed background. The updated app is installed. Tests used empty auth callbacks and did not submit account forms.

## Imagegen prompt

Use case: precise-object-edit / lighting-weather.
Asset type: production portrait Android app background, ONE full-bleed opaque raster image, approximately 9:20 aspect ratio.
Input roles: the FIRST of the two latest user images is the exact background reference and edit target. The second image is a login screenshot showing a layout bug; do not include or imitate any of its UI.
Primary request: preserve the first reference's composition, fine mist/grain, broad diffuse central glow, restrained tiny particle dots, thin curving orbital lines at the side edges, translucent curved folds across the top and bottom, and broad quiet space for app content. Create a clean neutral GREYSCALE version of that same background for runtime colour mapping in the app. Change only the colour to neutral monochrome; preserve the shapes and locations closely. This is a faithful background adaptation, not a new scene.
Tonal specification: very dark charcoal corners and edges, a soft mid-grey luminous area through the middle/lower centre, delicate lighter grey edge curves and sparse small grey dots. Black through light grey only, NO residual purple, blue, gold or other colour. Keep the glow smooth and atmospheric, without a hard circular spot. Do not brighten the whole centre to white; keep restrained contrast suitable for a finance-app background.
Layout: same tall portrait framing and decorative placement as the reference, ideally 1024x2240 or a similar tall portrait size. Entire image filled; no border, rounded rectangle, phone, frames or margins. The main content region remains visually quiet.
No text, no logo, no cat, no wallet, no buttons, no interface, no new objects, no watermark. Opaque background, not transparent.
