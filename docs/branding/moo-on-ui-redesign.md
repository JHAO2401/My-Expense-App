# Moo On interface redesign

## Direction and audit

- Product: a personal pocket ledger for tracking, sharing and splitting everyday money.
- Character: warm, rounded, playful.
- World: cream paper, chocolate ink and a friendly wallet mascot.
- Moments: the wallet illustration and the selected theme's card finish.
- Signature: gentle waves, paw details and a cat peeking over the navigation.

The previous interface used a neutral ledger palette, a photo-first wallet and small, lightly weighted type. It did not match the supplied Moo On references. The old appearance dialog offered only plain light/dark/system rows. This pass follows the user's explicit request for a complete redesign and all seven reference palettes, including their decorative and metallic treatments.

## Changes across the nine craft passes

1. Spacing: consistent page padding, grouped form labels and fields, compact quick-access tiles, and room for the raised navigation action.
2. Color: Cream, Cocoa, Black & gold, Rose, Macaron, Midnight silver and Ice blue, with legible text and semantic red/green amounts.
3. Icons: use line icons with solid send and bill symbols for small controls; keep a separate swap icon for Split Bill and circular shortcut badges.
4. Copy: retain Moo On branding, existing actions and localized English/Chinese labels.
5. Type: bundled Nunito with rounded headings, balanced body text and tabular money figures; Android supplies Chinese fallback.
6. Layout: illustrated wallet with live text and controls; outlined authentication panel, pill mode switcher and paw submit action; compact colour swatches inside Appearance & Theme, applied immediately when tapped.
7. Details: shared raised outlines, card waves, decorative paws, and a peeking navigation mascot. Existing photo/GIF cards retain their artwork and readable scrim.
8. Visuals: a nine-cell transparent atlas, shared once per theme tree to avoid repeated bitmap decoding.
9. Motion: preserve finite page swipes, local Groups/Friends swipes and the continuously moving navigation selection. No decorative motion loops were added.

Themes apply immediately, persist across app restarts and remain available before login from the top-right theme button. The picker labels light and dark palettes explicitly and no longer offers Follow system. Historical system-mode preferences resolve once to an explicit light/dark choice. Wallet balances, debt, privacy, card settings, long-press add, swipe removal, receipt validation and existing group permissions retain their behavior.

## Card finish refinement

Personal cards, including photo/GIF cards, now share the illustrated card's live header, amount and action layout. The top-right wordmark is replaced by the user's card name in an outlined frame; the name is shown once. Theme cards use the selected finish's outline, while photo cards use a transparent fill and translucent neutral outline. The amount's lower highlight has an 8 dp blur on a separate background layer, keeping the figures sharp; custom images use a restrained grey tint.

Group overview/member cards and the payment drawer use the same name frame, rounded outline and amount treatment. Default group cards now include the matching mascot and waves. Budget totals, card flipping, chart contents, privacy and edit permissions remain available. The group illustration stays above the budget figures, and the chart's ink follows the card finish for light-card readability.

[Card finish gallery](../../app/src/debug/java/com/example/myexpenseapp/ui/screens/MooOnCardFinishPreviews.kt) shows cream and blue wallets, a custom-image card, a group front/back and a payment card. The later [reference corrections](moo-on-card-corrections.md) add the requested smaller flat mascot and coordinated card-design colours.

Validation for this refinement: both debug APKs built successfully; 32 distinct device regressions passed across appearance, wallet decks, group cards, payment drawers and main-page swipes. This includes 160% text, all seven wallet finishes, amount privacy, negative amounts, group edit permissions, weekly chart labels and pinned editor save actions. The gallery was checked again after moving the group mascot clear of its figures, and the final app is installed on the connected Infinix X6871.

## Navigation and theme selector

2026-12-03 navigation-scope follow-up: both debug APKs built and unit tests passed. The Infinix X6871 passed 15 focused native checks covering friend chat, all group-detail tabs, social forms, 160% text with the keyboard, nested group-card editors, return navigation and finite main-page swipes. These fixtures do not send real messages or change financial records.

Main page swipes now leave the current page filling the viewport until release, then directly replace it with the adjacent page. They remain finite, preserve child gesture priority, and no longer slide a page away before its neighbour is composed. Inner tab/list swipes retain their existing animation. The navigation shell paints the selected theme's background underneath content.

The floating navigation appears only on the Home, Groups, Bills and Profile root pages. Friend chat, group details and chat, social forms, QR scanning, split bills and card editors hide it. Nested pages keep it hidden when an editor closes; returning to a root page restores the selected tab. Reports and Smart Tools use their Back action and system-bar insets without the floating bar. Main-page swipes stay disabled inside these child pages.

Navigation icons and labels form centred stacks with a 2 dp gap and 8 dp vertical inset. The selected highlight has room around both the icon and its label, including larger text.

The appearance picker groups Cream, Pink, Pastel and Blue under Light mode, and Brown, Gold and Silver under Dark mode. Colour changes still apply immediately and persist. Follow system is removed from the picker; stored system preferences resolve once during initialisation.

Validation: debug builds and the full unit suite passed. Sixteen device regressions passed for viewport coverage during held gestures, direct page replacement, finite edges, child gestures, navigation label placement, theme persistence and preference migration. Normal/large-text navigation and the grouped picker previews were inspected. The updated app is installed on the connected Infinix X6871.

## Theme-coloured reference backdrop

The latest [background and authentication alignment update](moo-on-backdrop.md) replaces page waves with the user's atmospheric reference composition, recoloured for each palette. Login and signup retain a fixed centred logo position across themes.

## Small icon visibility

The send control pairs its accent surface with the theme's action foreground and uses a 24 dp solid arrow. Its busy indicator uses readable ink on a separate opaque surface. Shared icons inherit their control's foreground, including selected categories and filled buttons.

Bill symbols use solid receipt artwork. Shortcut and settings badges have larger icons; their foreground is checked against the final opaque fill, including legacy light badges in dark themes. Savings notifications use the theme's semantic green.

2026-12-03 validation: both debug APKs and the full unit suite passed. Six Infinix X6871 regressions passed, covering rendered icon contrast in all eight themes, busy controls, selected categories, legacy badge surfaces, logout, 160% chat text, the keyboard and return navigation. The updated app was installed on the phone and emulator.

## Group names

Group owners have a visible edit button beside the name in the details header. It opens the shared cat dialog, prefills the current name, and accepts 2 to 80 characters after trimming outer spaces. Cancel keeps the saved name. While saving, the form prevents another submission or dismissal.

The repository checks the signed-in owner and the actual row returned by Supabase. A zero-row update cannot report success. A successful rename immediately updates the open header and the group list, then refreshes the shared snapshot. Ordinary members have no rename button and the existing owner-only database policy rejects their updates. No SQL change is required.

2026-12-04 validation: debug app and instrumentation APKs built, and the full unit suite passed. Four focused emulator checks passed for the visible owner action, both languages at 160% text, trimmed names, validation, cancellation, busy controls and member restrictions. The legacy menu check passed on rerun after targeting its interactive title text. The social suite passed 136 PostgreSQL assertions, and the complete-installation suite passed 61 checks, including owner update responses under the final public-column grants and rejection of a member supplying the owner's ID. Fixtures used fake callbacks and isolated PostgreSQL data. The updated app is installed on the emulator and Infinix X6871.

## Group removal during split bills

Delete, Leave group, owner transfer on departure, and the last owner's Delete & leave require a successful server check. Checking, failed and blocked states disable the destructive action. The shared cat dialogs explain that the host must finish saving the bill or use End split; Retry remains available after a failed check. Open dialogs refresh every five seconds.

Section 40 protects deletion, ownership changes and self-departures in PostgreSQL. It checks every open group session, including another member's private or dismissed session. Publishing locks the same group row, so a publisher cannot attach an open session after its group is deleted. Completed saved sessions and closed sessions release the block. Confirmed people or fully assigned items alone do not. Custom splits and unrelated groups remain independent.

The fourteen application tables and their columns are unchanged. Account media cleanup also checks active owned groups before returning files to delete. Existing Supabase projects must apply section 40 using [SETUP](../SETUP.md#protect-groups-with-unfinished-split-bills); the SQL is prepared locally and has not been deployed to the connected server.

2026-12-04 validation: both debug APKs built and the full unit suite passed. All eight database suites passed, including 31 new lifecycle assertions and 61 complete-installation checks. Five emulator checks passed for owner/member/solo departures, blocked deletion, failed checks and retry, both languages at 160% text, state recovery and the existing cancellation/successor flows. Tests used fake callbacks and isolated PostgreSQL data.

## Member removal and group balances

An owner removing another member must first pass a server check for that member's group-card Balance. Positive remaining balances and negative balances both block Remove. Exactly zero permits removal, including a nonzero budget that has been fully spent. The calculation includes all assigned expense shares and uses the private stored card values even when money, information or record views are hidden. Personal wallets are separate.

The shared cat dialog shows checking, blocked and retry states in English and Chinese. It refreshes every five seconds, and its action remains disabled until a successful zero-balance check. The database locks the group and checks again at deletion, covering a card edit after preflight. Successful removals confirm an affected row and update the member list immediately while retaining historical shares and card activity.

Section 41 adds functions and a trigger without changing tables or columns. Existing self-departure, whole-group deletion and account cleanup follow their previous rules. Apply section 41 using [SETUP](../SETUP.md#prevent-removing-members-with-a-group-balance) before using this action; the SQL update is prepared locally.

2026-12-04 validation: both debug APKs built and the full unit suite passed. All eight database suites passed. The group lifecycle suite now has 49 assertions, including 18 for member balances, and complete installation retains 61 passing checks. Three emulator checks passed for localized blocked removal at 160% text, failed checks and retry, zero-balance recovery, busy/cancel controls and existing owner-only actions. Fixtures used fake callbacks and isolated PostgreSQL data.

## Receipt split allocation modes

Mode sits beside the Items heading and opens by tapping or pulling down. Default keeps unit assignments. Equal shares the full receipt automatically and displays its items without checkboxes or assignment controls. Percentage replaces item rows with participant names and decimal percentage fields. The UI and database reject totals above 100%, and confirmation requires exactly 100%.

The host chooses the mode and can edit any participant's percentage. Other joined accounts can edit only their own. Mode changes reset assignments and percentages with the shared cat confirmation dialog when needed. Changes to mode, weights or participants invalidate old card approvals. Optimistic percentage edits are queued and reconciled with the canonical shared session; an idempotent RPC updates one person atomically.

Receipt and base-currency cents are apportioned with the same weights in Kotlin and PostgreSQL. Equal item rows and person columns conserve their subtotals without negative remainder cells. Saved summaries show the method and percentage. Legitimate zero shares retain a receipt record; ordinary zero expenses and positive-to-zero edits remain rejected.

Section 42 adds the server functions and guards without changing the fourteen tables or columns. Existing projects must apply it using [SETUP](../SETUP.md#enable-equal-and-percentage-split-modes). The SQL is prepared locally and has not been deployed to Supabase.

2026-12-04 validation: debug app and instrumentation APKs built; the full unit suite passed, including six allocation tests and randomized cent-conservation cases. All nine PostgreSQL suites passed, including 42 mode checks for permissions, retries, partial/overflow values, payment invalidation, zero shares, Custom and Group saves, historical account cleanup and repeat installation. Five focused emulator checks passed for the pull-down picker, read-only Equal items, Percentage validation, mode reset, participant permissions at 160% text, Rejoin expiry and entry consumption. The updated main app is installed on the emulator and Infinix X6871. Tests did not change real bills.

## Expired split Calls

A missed Call window displays a disabled Expired button in English or Chinese. Both first Join and Rejoin observe the server deadline locally, including before the next list refresh. Expired Calls stop contributing attention dots in the recent-split panel. A new Call from the host reopens entry. Participants already inside remain admitted after the window ends; completed bills retain their completion status.

Equal receipt items display their names, quantities and amounts without checkboxes or click actions. The hint explains automatic sharing, and the setup guide matches this behavior.

2026-12-04 follow-up validation: both debug APKs built and the full unit suite passed. Six distinct native checks passed across the emulator and Infinix X6871, covering the changes above and the existing percentage controls. The first-Join timing fixture arms its short deadline after the screen is ready; it passed on Infinix after emulator startup ANRs prevented an isolated rerun. Tests used simulated rows and callbacks. The main app is installed on both devices. This follow-up changes the UI only and needs no additional SQL deployment.

## Member-card privacy

The overview has no privacy gear. Each member can open privacy only on their own existing card, including the group owner's personal member card. Appearance editing remains available by holding the appropriate card.

Privacy uses the shared cat dialog, with a scrolling body and fixed actions at large text sizes in English and Chinese. Its copy makes the member-only scope explicit. The overview and unrelated cards stay accessible when a member hides their own card.

Database section 34 restricts privacy writes to the signed-in member, ignores legacy overview privacy flags, and returns shared overview totals separately from individual redacted budgets. This keeps the group balance accurate without publishing private individual budget fields. Existing projects must apply section 34 as described in [SETUP](../SETUP.md#update-an-existing-projects-group-card-privacy).

Validation: debug app and test APKs built and the full unit suite passed. All six database suites passed, including 113 group-card PostgreSQL assertions and repeated installation checks. Twenty distinct Infinix group-card checks passed across privacy ownership, overview visibility, member masking, the cat dialog, both languages at 160% text, editors and navigation. Two unrelated editor interactions needed isolated reruns after their first device run failed; both reruns passed. A separate read-only deployment check returned the old `owner_privacy_own_records` policy from the connected Supabase project. The SQL update is ready locally but has not been applied to that server; its policy must become `member_card_only_shared_overview_v2`.

## Personal wallet-card settings

The editor shows a direct Delete button instead of a long-press menu. Non-zero balances disable deletion and explain the restriction. A zero-balance card including savings explains how to turn that option off and save first. Deletion still requires confirmation, preserves records in another card, and selects a remaining card.

Creating or renaming a card rejects an existing name in the same account, ignoring case and outer spaces. The name field shows localized inline feedback. The repository checks a fresh cloud list before changing defaults or saving. SQL section 37 adds a per-account name guard without renaming existing cards; existing Supabase projects can apply it using [SETUP](../SETUP.md#update-an-existing-projects-personal-card-name-checks).

2026-12-04: both debug APKs built, the full unit suite passed, and all six database suites passed, including 45 complete-installation checks covering duplicate names, batch rollback, cross-account names and existing duplicate rows. Seven Infinix X6871 checks passed for direct deletion and cancellation, blocked deletion with savings, drafts and defaults, and duplicate-name feedback in English and Chinese at 160% text. The app is installed on the phone; SQL section 37 is prepared locally and still needs to be applied to existing Supabase projects.

## Category name checks

Category creation and renaming reject a name already used by a default or personal category in the same income/expense type. The field shows localized inline feedback, including aliases such as Bills, 账单 and 帳單. Saving rechecks the cloud list and blocks repeated taps while a request is running.

Existing duplicates remain for the user to remove manually, with their transaction and budget references preserved. SQL section 38 adds the matching per-account/type guard, and default category seeding now recognizes case and outer-space variations.

2026-12-04 validation: both debug APKs built and the full unit suite passed. All six database suites passed, including 57 complete-installation checks covering default/translated names, custom names, type/account boundaries, batch rollback and legacy references. Five Infinix X6871 checks passed for localized duplicate feedback at 160% text, editing one's own name, type changes and existing category-choice artwork/layout. The app is installed on the phone; existing Supabase projects still need to apply section 38.

## Transfers between personal wallets

Home has a collapsible **Transfer Between Wallets** panel immediately above the wallet carousel. Tap or pull its header down to reveal two themed card choices, a central swap arrow, and an amount field. Card choices are limited to the signed-in account and always use different source/destination cards.

Amounts follow the selected display currency and are converted to MYR cents. Invalid precision, unavailable rates and insufficient source funds show localized inline feedback. Included savings are excluded from the available balance. A cat dialog reviews the cards and amount before sending anything.

SQL section 39 adds only the `wallet_transfer` function and its permissions. It locks the existing wallet rows, moves equal debit/credit amounts in one transaction, and saves a receipt in the existing notification table. It creates or alters no tables, columns, indexes or triggers. Transfers do not count as income or expenses and do not change budgets or savings. Existing sub-cent fractions from converted opening balances are preserved; they cannot be rounded up to fund a transfer.

The app persists a request before calling the service. Interrupted transfers lock their original cards and amount until retried, including after restarting the app or changing display currency. Reusing the request returns its receipt instead of moving money again. Dismissing a transfer notification preserves this internal receipt.

2026-12-04 validation: both debug APKs built and the full unit suite passed. All seven database suites passed, including 33 transfer assertions for ownership, conserved totals, converted opening balances, invalid amounts, rollback and retries. The complete installation suite passed 58 checks, including a transfer through the supplied fourteen-table schema. Eight distinct Infinix X6871 checks passed for pull-down selection, 160% text in both languages, confirmation cancellation, all eight themes, interrupted-request retry, persistent storage, restored requests and keyboard/navigation placement. Tests used fake callbacks and isolated PostgreSQL data.

The updated app is installed on the phone. Existing Supabase projects still need section 39 applied using [SETUP](../SETUP.md#enable-transfers-in-an-existing-project); the local SQL has not been deployed to the connected server.

## Personal loans and Owed records

In a fully assigned split, the host's App-participant avatar menu offers **Lend / pay for them**. The summary also lets participants tap another person's avatar, including a guest. A shared cat dialog reviews the source personal wallet, amount given, item cost, actual loan and returned change. RM10 given for an RM9.50 item deducts and records RM9.50, even when the recipient's full share is larger.

App borrowers receive the actual principal in their default personal wallet; guests represent external cash. Incoming loan balances refresh in the split and Records views. Loan funding does not approve a card or replace the usual receipt confirmation. Loans and repayments are excluded from income, spending, budgets and savings.

Records / All shows Owed only for actual loans, with the counterparty avatar and name. Mutual debts between the same two people offset oldest first and show the net remaining amount. The original loan, offset and repayment history remain. Full repayment uses exact base-currency cents; partial repayment cannot exceed the balance. Borrowers repay from their own wallet. Creditors can record an external cash/bank repayment into their receiving wallet without debiting the borrower's app wallet.

SQL section 43 uses the existing notification JSON for protected journals and immutable retry receipts. Functions move wallet cash and update debt atomically, enforce ownership, reject stale quotes and preserve exact foreign-currency cents. Unknown network outcomes retain the original request across restarts. Dismissing notifications cannot delete the journal or enable a second debit. Ending a split or removing a group/friend preserves the loan. Account deletion requires settled debts and retains the other person's settled history with the deleted identity removed. Borrowers do not receive private source-wallet metadata.

2026-12-05 validation: both debug APKs built and the full unit suite passed. All ten isolated database suites passed, including 58 personal-debt assertions covering change, costs below a larger share, ordinary receipt saving, zero own Default items, bilateral offsets, full/partial settlement, guests, foreign cents, insufficient funds, wallet deletion, privacy, account cleanup and repeat installation. Eight distinct Infinix X6871 regressions passed for the avatar entry, ordinary records without Owed, creditor partial/full settlement, incoming funds and debtor repayment, Chinese at 160% text, exact network retry, changed debt review and persistent request isolation. Two test fixtures were corrected for nested screen measurement and test-only preference storage; their focused reruns passed. Native tests used fake services and made no real financial changes.

The final app is installed on the Infinix. Section 43 is prepared locally; it has not been deployed to the connected Supabase project. Apply it as described in [SETUP](../SETUP.md#enable-personal-loans-and-repayments). No application tables or columns were changed.

## Itemized loans and guest lenders

The Split bill summary now labels the receipt amount as **Bill share** and adds a loan panel on both parties' pages. It names the borrower and creditor, shows the original loan and outstanding debt, and lists the funded items with their quantities, actual funding, full item price, allocated tax/fees/discounts, returned change, offsets and repayments. Recording a loan returns directly to this summary. Earlier loans retain their exact parties and amounts, with an explicit note when item details were never stored.

Members can long-press the owner's avatar to lend from their own personal wallet. The host's existing member actions remain available. The loan dialog lets users select the items being funded and limits the entered cost to those items' remaining cost. Partial funding follows receipt order. Receipt allocation and payment confirmations retain their previous behavior.

Guest avatars in the summary offer **Lend to** and **Borrow from**. When a guest lends, the logged-in recipient records cash for their own receipt items into their own chosen wallet; other people's wallets cannot be credited or debited by this action. The actual loan excludes change returned to the guest. A guest needs no purchases of their own to lend. Repaying a guest records external cash returned and debits only the borrower's own wallet.

SQL section 44 adds item allocation, guest cash funding and a shared bill summary API using the existing protected JSON journal. Joined participants can see who funded this bill and which items were covered; private source-wallet names and retry metadata remain hidden. The server validates canonical assignments, exact cent remainders, selected item capacity, wallet ownership and immutable retries. Default, Equal and Percentage modes are covered without changing application tables or columns. Existing projects must install section 44 after section 43, as described in [SETUP](../SETUP.md#enable-personal-loans-and-repayments).

2026-12-05 follow-up validation: debug app and instrumentation APKs built, the full unit suite passed, and all ten database suites passed with 85 personal-debt assertions. Thirteen Infinix X6871 checks passed, covering the original lending/repayment flows plus the summary's creditor and item details, item selection with allocated fees, guest cash into an initially empty wallet, a group member lending to the owner, and Chinese summary text at 160%. All financial checks used isolated data or fake services. The updated app is installed on the phone; the signed, non-testOnly `Moo-On.apk` in the project root is refreshed. Section 44 is ready locally and has not been deployed to Supabase.

## Compact debt summary and bill settlement

The separate Cost input is removed. Selecting items calculates the amount needed, including their allocated fees; Amount given still supports partial funding and returned change. Requests retain the computed item cost for server validation and exact retries.

The Split bill summary combines loan history into one row per pair: **Alex owes John**, the net amount and **Settle**. Item and change history remain in Records. Settlement reviews the wallet and applies to this bill only. A successful server response replaces the action with a green Settled badge; other bills involving the same person are retained. Only a borrower or creditor can settle their pair.

Saving a split retains its ordinary receipt-confirmation rules and does not require its loans to be settled. Shared bill cards show **Not settled** with an outline until every loan in that bill has zero remaining debt. Expense payment confirmation no longer masks an unpaid loan as Paid. Once all are settled, the outline disappears and the card shows Settled. Status is fetched in batches and refreshes while the group list is visible and after recording a settlement.

SQL section 45 adds bill-scoped atomic repayment, private status lookup and retry protection using the existing loan journal. It changes no application tables or columns. Apply it after sections 43 and 44 using [SETUP](../SETUP.md#enable-personal-loans-and-repayments). The database update is prepared locally and has not been deployed to Supabase.

2026-12-05 compact-settlement validation: both debug APKs built and the full unit suite passed. All ten isolated database suites passed with 101 personal-debt checks, including saving before settlement, paying only the chosen bill, immutable retries, status privacy and retaining a multi-party bill marker until the final debtor settles. Twenty distinct Infinix checks passed across debt and shared-bill flows, including no Cost field, compact pair rows, green settled status, pending bill outlines, 160% Chinese text and existing shared-list permissions. Two test assertions were corrected for merged semantics and physical-pixel rounding; their focused reruns passed. Tests made no real financial changes. The updated app is installed and the signed sharing APK is refreshed; section 45 still needs manual installation in Supabase.

## Assets and attribution

- [Mascot atlas](../../app/src/main/res/drawable-nodpi/moo_on_mascots.png): 1254 × 1254 transparent PNG, 3 × 3 grid. Six wallet variants and three peeking heads; extracted/adapted with the built-in imagegen tool.
- [Nunito](https://github.com/google/fonts/tree/main/ofl/nunito), bundled at `app/src/main/res/font/nunito.ttf`, with [SIL OFL license](fonts/Nunito-OFL.txt).
- Workflow informed by [unslop by Damir Sokolovsky](https://github.com/heydamir/unslop), CC BY 4.0. The user's supplied visual direction takes precedence over its general style defaults.
- [Theme and sign-up previews](../../app/src/debug/java/com/example/myexpenseapp/ui/screens/MooOnRedesignPreviews.kt).
- Import helper: `tools/branding/Import-RedesignAssets.ps1`.

## Imagegen prompt

Use case: precise-object-edit / background-extraction.
Asset type: production Android UI mascot sprite atlas, one square transparent PNG, exactly a 3-column by 3-row regular grid of NINE isolated sprites, ideally 1536 x 1536 pixels.
Input images: the five supplied Moo On home-screen references are visual sources. Extract the same cute cream cat peeking out of a wallet and holding the small tilted yellow debit card. Preserve the round face, ears, cheek dots, paws, thick rounded chocolate outlines, friendly hand-drawn look and contactless debit-card details of those references. Do not include any screen layout or screenshots in the output.
Layout is critical: nine equally sized square cells, each with generous fully transparent padding of at least 12 percent on every edge, no visible grid, no dividers, no labels, no captions, no wordmark and no background. Keep each subject completely within its own cell. All six wallet sprites use identical pose, proportions and scale.
ROW 1: cell 1, the cream cat with a warm butter-yellow wallet, peach/yellow debit card and dark chocolate outlines (classic cream theme). Cell 2, same wallet mascot with rich gold wallet and golden highlights suitable for a black-and-gold theme. Cell 3, same mascot with rose-pink wallet and deep cocoa outlines.
ROW 2: cell 1, same mascot with lavender wallet and dark violet/chocolate outlines (pastel theme). Cell 2, same mascot with charcoal-black wallet, pale silver outlines and white cat, as in the silver reference. Cell 3, same mascot with ice-blue wallet and deep navy outlines.
ROW 3: three small navigation mascots, HEAD AND TWO PAWS ONLY, no wallet, no body, no card: cream cat head peeking over an invisible horizontal edge, with paws on the edge. Cell 1: cream fur, chocolate outlines. Cell 2: white fur, silver/charcoal outlines, suitable for dark silver theme. Cell 3: cream fur, rose-brown outlines, suitable for pink theme. Both paws and ears must remain fully visible.
Use true transparent alpha for all empty space, including all cell gutters. Avoid cast shadows, glows, UI text, amounts, buttons, frames, watermarks, gradient backgrounds or a checkerboard pattern. This is a reusable asset atlas, not a mockup. Any tiny original DEBIT lettering on the card may remain, but no other text.

## Verification

- Full `:app:testDebugUnitTest` passed, including text contrast in all seven palettes and legacy/unknown preference handling.
- Debug app and instrumentation APKs built successfully and were installed on the connected Infinix X6871.
- 47 distinct device checks passed across appearance (2), navigation (4), inner tabs (3), main page swipes (5), wallet decks (3), payment drawers (6), long-press records, finance UI and account security. These cover immediate colour selection, preference reload, real illustrated carousel artwork, amounts without overflow at 160% text size, privacy, semantic negative colour and the existing gesture priorities.
- Two test interactions were corrected: invoke the wallet's own action instead of its geometric centre (which overlaps the visibility button at large text); scroll the lazy bill list to its payment item before asserting visibility. The original behavior assertions remain.
- Final seven-theme gallery was visually inspected. The production home screen was also checked on the phone; shortcut spacing and the daily net amount's semantic red/green colours were polished afterwards.
- Original user media, account data and branding/splash assets were retained. Security checks used fake callbacks and did not send mail or delete an account.
