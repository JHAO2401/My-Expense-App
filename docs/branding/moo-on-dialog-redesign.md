# Theme-aware illustrated dialogs

The app-owned dialog surfaces now share `MooOnDialogFrame`: a rounded theme surface and outline, a centred mascot over the top edge, low footer waves, a close control and a separately measured action footer. The eight Appearance & Theme palettes update the panel, text, controls, waves and blue illustration accessories immediately. Warm cat fur, peach ears, chocolate outlines, coins and alpha remain unchanged.

Cancel and Save occupy equal neighbouring columns with a 10 dp gap. A single action fills the footer. Longer or multiple actions can stack without an empty leading half. Forms scroll independently of the footer, and the frame respects safe drawing and keyboard insets.

## Solid controls and reminder hierarchy

Production text/outlined/filled buttons, icon buttons, filter chips and outlined fields use shared opaque theme containers, including disabled variants. Custom option rows, status panels, themed wallet actions, name plates and the navigation bar also hide the backdrop. At the user's later request, wallet visibility controls have no background, and photo/GIF wallet actions use a neutral translucent grey fill with white text. Page artwork and photo viewports remain visible as their own content.

Daily/Weekly/Monthly use an accent fill with its paired foreground when selected, with radio semantics. Save reminder uses a single-line caption that fits available width at large text sizes. Reminder details use the reminder type as the heading, followed by the custom bill name and amount. Notifications follow the same hierarchy; existing reminder IDs resolve their cycle from the user's bill list, with a generic Bill reminder heading when the original bill is unavailable. This display lookup does not change reminder schedules or stored notices.

## Reminder safety and aligned options

Record option captions are measured with the current font scale. Short options share equal-width columns; menus with longer labels use full-width rows. Captions remain on one line, with automatic sizing for narrow screens. Icons and text are centred together, including Reset savings progress and destructive actions.

Bill reminder Date/Time cells share a height and value baseline. A past selection shows a persistent inline error in English or Chinese. The form rechecks when its selected deadline passes, and both Save and the repository's insert/update entry points reject expired timestamps. Editing retains the saved date instead of silently advancing it. Automatic recurring reminder catch-up and resume still use the existing scheduler; historical receipt date/time selection remains allowed.

Finance notifications use themed bell, budget and savings icons instead of a letter avatar. Titles and custom reminder names share the left column; the date and time sit at the upper right. Cards fit their content instead of reserving a tall empty footer. Social avatars, statuses and invitation callbacks remain in place.

## App language and mode defaults

Cream is the Default light palette and Brown is the Default dark palette. Their swatches read Default under the corresponding mode heading; profile summaries distinguish Default light and Default dark. Existing colour selections remain saved.

English and Chinese display formatting now uses the selected app locale explicitly. Reminder forms/list/details, notification timestamps, the home date, chat times, group activity dates and transaction details no longer depend on Android's process-wide locale. Material date/time pickers receive the same locale through a scoped context, configuration and resource provider inside the actual dialog window; the picker state is created with the selected locale as well. Chinese currency names are translated, and home records use the shared built-in category translator. Receipt display times follow the selected language while draft/parser values retain their canonical format.

The audit checked display formatters, literal UI labels, language-option names, built-in category names, notification copy and validation-message translation. Numeric formats and user-entered names remain data, rather than being translated.

## Currency selection and saving

The currency picker lets the shared frame measure the complete ten-option column. Its body scrolls independently above the pinned Done button, including at large text sizes. Selected options use solid accent colours with paired text and radio semantics. Currency names follow the app language; unavailable rates disable the corresponding options.

Selecting a currency saves it and immediately recomputes displayed amounts. Exchange-rate calculations keep full precision. The repository rounds new and edited money amounts to MYR cents before budget checks and RPC submission, covering regular records, savings-funded records, savings deposits and finance forms. The add-record balance warning uses the same rounded amount. A converted positive amount below one cent shows a specific translated error before submission. Existing history is not rewritten and server limits remain in force.

## Coverage

- Shared alert and finance confirmations, record menus and confirmations.
- Record details: category banner, amount/category/date/time icon rows, full notes and receipt actions.
- Bill forms and details, category/budget/savings forms and options, notifications.
- Appearance, profile, avatar, account deletion and email verification.
- Social/group forms, invitations, membership and privacy dialogs.
- Receipt history/details, photo zoom, merchant website, receipt adjustments and code results.
- Split participants, assignments, summaries and embedded group-card settings.
- Date and time selections now use the same frame; date conversion uses UTC calendar days while callbacks retain the existing local date/time values.

System permission prompts, camera/gallery providers and other Android-owned windows retain their platform presentation. Existing financial callbacks, group permissions, account acknowledgement, receipt pan/zoom and feedback-window ownership remain in place.

## Artwork provenance

Generated through the built-in `image_gen` tool (reference adaptation; no CLI/model override).
The user's first two dialog sheets supplied character/style references; the third image specified button spacing.

Saved production atlas:
`app/src/main/res/drawable-nodpi/moo_on_dialog_mascots.png`.

Original generated source:
`C:/Users/user/.codex/generated_images/01a1f73f-0324-7693-9fac-b025a6763673/exec-dfea1de0-ab12-464b-8102-522ddcb55488.png`.

The atlas contains nine transparent cells: calendar peek, receipt peek, plain peek, coin cat, savings jar, megaphone cat, wallet, budget clipboard and coin-stack cat. Code crops visible bounds consistently and recolours only cool accessory pixels at runtime. The source PNG is preserved.

### Exact generation prompt

Use case: illustration-story.
Asset type: ONE production Android UI illustration atlas, square transparent PNG, a strict 3-column by 3-row regular grid with NINE small isolated sprites.
Input image roles: the FIRST and SECOND of the user's latest three images are style and character references for a Moo On finance app's dialogs. The third image only shows button spacing and must NOT be depicted.
Primary request: extract/adapt the same little cream cat, rounded chocolate line art, soft flat colours and playful finance props into nine reusable sprites. Preserve the simple cat face, triangular ears, peach-like cheeks, friendly tiny mouth and the thin rounded hand-drawn outline style. Do not make new large-headed glossy characters.
Grid and padding: all nine cells equal square; each sprite entirely within its cell, with at least 12% completely transparent margins. No UI panel, card frame, background, labels, grid lines or visible cell boundaries. Ideally 1536x1536 pixels.
ROW 1: (cell 1) cat head and two paws peeking over an invisible horizontal edge, with a small calendar beside its right paw; (cell 2) same peeking cat and small receipt beside the paw; (cell 3) same peeking cat with two paws only.
ROW 2: (cell 1) small sitting cat hugging a gold coin, a couple of tiny gold sparkles; (cell 2) cat holding a small savings jar with a star; (cell 3) cat with a small megaphone.
ROW 3: (cell 1) a small wallet with two coins, no cat; (cell 2) a small clipboard with a simple rising bar chart and one gold coin, no cat; (cell 3) cat resting its paws on a short stack of gold coins.
Flat four-colour production palette: chocolate outlines close to #4B2B1B, warm cream fur close to #FFF6E8, buttery gold coins/sparkles close to #FFD56B, and medium blue accessory fills close to #4E9DC7. Keep most accessory fills blue so the app can recolour them at runtime for seven themes. Cheeks can use a tiny soft gold tint. No gradients, glow, 3D shading or heavy cast shadow.
Peeking sprites must have their paws at the same horizontal baseline. Sitting/footer sprites compact with a transparent surrounding area. All details large enough to remain clear when a sprite is shown at 48–96 dp.
No text or numbers on any prop. No money amounts, letters, words, logos, buttons, watermark, phone, screen mockup or panel. True transparent alpha for every gutter and empty pixel.

## Validation

- Preview fixtures: `MooOnDialogsPreview` (blue/brown record details), `MooOnDialogPalettesPreview` (all eight), in `MooOnDialogsPreviews.kt`; `MooOnReminderPolishPreview` covers solid controls, selected frequencies, single-line captions and notification hierarchy in cream, blue and brown.
- `MooOnDialogArtworkTest`: warm-colour/alpha preservation and eight accessory variants.
- 2026-11-26 currency fix: debug and instrumentation APKs built, all unit tests passed (including three money-precision cases), and the isolated finance database suite passed 121 checks. The Infinix X6871 passed six native checks: four currency checks for all ten options at 100%/160% text, a pinned footer, immediate numeric changes in Profile and wallet cards, persisted selection, unavailable rates, Chinese names and ledger conversion; plus budget/savings Continue/Cancel checks. Fixtures use test-package preferences and synthetic records; no real financial records are created.
- `MooOnDialogsRegressionTest`: palette surfaces and text, equal action widths, full-width single action, busy state, large text/keyboard scrolling, date/time round-trips and group validation.
- Existing receipt timestamp test now operates the themed Compose pickers instead of the removed native picker widgets.
- 2026-11-25: debug APK, instrumentation APK and unit tests built successfully. The installed Infinix X6871 passed **56 native UI checks**: 10 dialog/solid-control checks, 4 navigation checks, 5 feedback checks, 7 record actions, 9 account/security checks, 3 appearance checks, 6 payment-card drawer checks, 4 timestamp checks, 4 receipt checks and 4 social-dialog checks.
- Confirmed the Cancel button covers the footer wave in every palette, selected frequencies change fill, Save reminder fits one line at 160% text/320 dp, and reminder details/notifications put the kind above the custom name. Delete-account acknowledgement remains required and is scrollable/tappable as a full row. Nested timestamp tests target the time input rather than underlying receipt fields.
- 2026-11-25 follow-up: rebuilt and installed both APKs; unit tests passed, including 11 `BillScheduleTest` cases for catch-up, monthly anchors, past input, tomorrow's earlier clock time and an expired open form. The Infinix passed 31 focused native checks: 4 new reminder/layout checks, 10 dialog checks, 7 record actions, 5 feedback checks, 3 social checks and 2 receipt checks.
- `ReminderPolishRegressionTest` checks full long captions at 160% text/320 dp, paired short actions, equal-height date/time cells and error recovery in every palette, plus finance notification icons, subjects and aligned timestamps. `MooOnReminderSafetyPreview` in `MooOnReminderSafetyPreviews.kt` renders the savings menu, past-time error and notification list together.
