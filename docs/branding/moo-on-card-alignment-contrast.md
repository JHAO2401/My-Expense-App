# Card alignment and foreground contrast

The user's compact-card screenshot showed the eye control crowding the wallet mascot; changing finish also moved the visible illustration because atlas cells have different transparent margins. The recovery-page screenshot showed black default text on a dark transparent page.

## Corrections

- All wallet mascots now use visible alpha bounds by default, fitted into the same small centred frame. This includes personal, group and payment cards plus their previews. Navigation peeks keep their original rendering.
- The wallet eye follows the label's natural width, with a compact visual gap. A bounded header reserves space for the right-hand mascot in home, editor, small and custom-image cards; hidden amounts retain the same control position, and changing labels keeps the eye adjacent.
- The application theme now supplies its normal foreground through LocalContentColor inside MaterialTheme. Bare text and transparent page surfaces inherit the correct colour in both light and dark themes.
- Recovery pages explicitly pair their transparent surface with onBackground, covering request, verification, error and completion states.
- The audit found a fixed brown background on the bill-reminder Save button and fixed dark red destructive profile labels/icons. These now use the theme's paired action/error colours. Selected bill avatars also use the theme's selection colours.
- Dark-theme error text is brighter so it clears the brightest backdrop tint. Pink, Pastel and Blue secondary text is slightly darker so it reaches 4.5:1 contrast on raised panels. Contrast checks cover page backgrounds, both background-image tint endpoints, normal/raised surfaces, actions, semantic amounts and card finishes.
- Receipt paper and camera/media overlays retain their explicit contrasting foreground/background pairs.

## Direct add actions and group-card loading

Visible Add buttons now open their editor with one tap, including bills, shared bills, group cards, empty wallets and the split drawer. Record option menus and card-surface long presses retain their existing behavior.

The group overview reserves the final card height with a small progress indicator while its first card request is pending. It does not construct a default-colour card or render Loading as a balance. Once data arrives, it displays the saved design, name and amounts. Failed requests show a retry action; retry switches back to progress immediately. Member-card actions remain disabled until card data is ready.

Validation: both debug APKs built, all 221 unit tests passed, and 39 device regressions passed on the connected Infinix X6871. Checks cover one-tap add and disabled actions, preserved record/card holds, initial group-card loading without a fabricated card, saved-design reveal without a height jump, failed-load retry, group privacy/permissions, adjacent eye placement across all seven palettes and 160% text, real wallet editors, payment drawers and group-card gesture priority. The updated eye spacing was also inspected in the card preview. The app is installed.

## Validation

Both debug APKs built successfully and the full 221-test unit suite passed. Forty-five distinct device regressions passed across this change and its targeted follow-ups: card alignment/contrast (4), backdrop/auth alignment (3), appearance (3), wallet settings (4), group cards (16), payment drawers (6) and account security (9). The final wallet geometry check covers all seven themes in home, editor, small, custom-image and 160% text layouts; it verifies unclipped balance text, a visible eye adjacent to its label, separation from the mascot, and stable positions when amounts are hidden. Visible-pixel checks cover every wallet sprite, and actual recovery text is checked through request, verified, expired-link and completed states. Before/after previews confirmed the recovery foreground and compact-eye separation. The final app is installed on the connected Infinix X6871. Authentication checks used fake services and did not send mail or change a real password.

Preview: [card alignment and dark recovery](../../app/src/debug/java/com/example/myexpenseapp/ui/screens/CardAlignmentContrastPreviews.kt).
Regression checks: [card alignment and contrast](../../app/src/androidTest/java/com/example/myexpenseapp/ui/screens/CardAlignmentContrastRegressionTest.kt).
