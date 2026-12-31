# UI and UX system plan

**Status:** step 1 is done. Steps 2 to 6 are open.

**Goal:** every screen is built from one design system, handles every state, works in light and dark, and is protected by tests, as the Android Development Standards require.

## Where the app stands

Measured in `feature/`, `app/` and `core/ui/` on 1 January 2027.

| Standard | Today | Gap |
|---|---|---|
| Design tokens | Colors, type, spacing and shapes exist and are widely used | 76 lines with raw `dp`, 19 raw colors, 1 raw corner shape. No tokens for icon sizes, control sizes or motion |
| Reusable components | 17 `K*` components | Fields, sheets, dialogs, chips and segmented buttons are styled separately in each feature |
| Screen states | Sign-in handles loading and errors. Failed chat messages can be retried. Payments have processing, success and failure | Most screens have no loading or error state. Lists start as "empty" until data arrives, so the empty message can flash |
| Light and dark | Both themes exist | Some light colors fail contrast (below). No previews or screenshots check either theme |
| ViewModel and lifecycle | Every feature has a ViewModel, and state is collected with the lifecycle | 9 screen files also contain their ViewModel |
| Composable size | Mostly small | `ThreadScreen.kt` is 418 lines. `WalletScreen.kt`, `DeskDrawer.kt` and `AuthScreens.kt` are over 300 |
| Accessibility | Many icons have labels | Two 32 dp touch targets, no reduced-motion support, no heading semantics |
| Tablet and landscape | Chat text has a maximum width | No layout adapts to window size |
| Bangla | A Bengali font is bundled | No Bangla strings, and the font isn't used |
| Tests | 1 test file (Markdown) | No ViewModel, UI or screenshot tests. No formatter |

**Contrast problems** (WCAG AA needs 4.5:1 for normal text, 3:1 for large text and icons)

| Color | Contrast | Used for |
|---|---|---|
| Light `success` `#16A34A` on white | 3.3 | Incoming amounts in Wallet |
| Light `warning` `#D97706` on white | 3.2 | Low credit balance (passes only as large text) |
| Light `primary` `#0E8A6B` with white text | 4.3 | Text on brand color |
| Dark `danger` `#F87171` with white text | 2.8 | Material's `onError` role |

## Which design is the real one

The repo describes two different designs:

- **What is built:** a neutral, chat-first look with a side drawer, Inter, and black or white primary buttons. `SPEC.md` says the look follows `04-mobile-ui-spec.md`, but that file isn't in this repo.
- **What [core/designsystem/SPEC.md](core/designsystem/SPEC.md) describes:** the "Kantha" look, with indigo and marigold, folded corners, stitched lines, Anek Bangla, and a bottom bar.

**Decided: keep what is built.** Step 2 rewrites the design system spec to match. The built design is consistent across every screen, close to Material 3, and needs far fewer custom components.

## Design foundations

**Principles**
1. Chat comes first. Everything else is one step away in the drawer.
2. One primary button per screen.
3. The user always knows the credit cost before spending.
4. Every failure says what happened and offers one next step.
5. Never lose what the user typed.

**Tokens to add** (all in `:core:designsystem`)

| Token | Contents |
|---|---|
| `KSizes` | Icons 16, 20, 24. Controls 48, 56. Avatars 32, 40, 64 |
| `KMotion` | Quick 120 ms, standard 240 ms, plus a reduced-motion version |
| `KColors` | `onSuccess`, `onWarning`, `onDanger`, and media overlay colors for camera and image viewer |
| `KBrandColors` | Fixed bKash, Nagad and Google colors, kept apart from theme colors |

Also fix the four contrast problems above and apply `KBengali` when the app language is Bangla.

**Components to add.** Each wraps a Material 3 component and replaces copies that exist today. Nothing is added without at least two uses.

| Component | Replaces |
|---|---|
| `KTextField`, `KSearchField` | Fields in sign-in, drawer, agents |
| `KSecondaryButton`, `KTextButton`, `KIconButton` | Raw buttons in up to 7 files. `KIconButton` guarantees a 48 dp target |
| `KSheet` | 4 bottom sheets |
| `KDialog` | 2 dialogs |
| `KSegmented` | 4 segmented controls |
| `KFilterChip` | 3 chip rows |
| `KCard`, `KListRow` | Tiles and rows in wallet, plans, usage, library |
| `KEmptyState`, `KErrorState`, `KSkeleton` | Loose text, or nothing |

## Screen state pattern

Every screen that loads data uses the same small type in `:core:ui`:

```kotlin
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data object Failed : LoadState<Nothing>
    data class Ready<T>(val data: T) : LoadState<T>
}
```

| State | What the user sees |
|---|---|
| Loading | Skeleton shaped like the content, shown only after a short delay to avoid flicker |
| Success | Content |
| Empty | One line on what belongs here, and a button to create the first item |
| Error | What failed and **Try again**. If older content is available, keep it and show the error inline |
| Offline | Existing banner. Saved content stays readable, and sending is disabled with a reason |

Each feature follows one file layout: `XRoute` (gets the ViewModel), `XScreen` (state in, events out, previewable), `XViewModel`, and `XUiState`. Add a use case only when two ViewModels share the same logic.

## Steps

Each step is its own pull request and leaves the app working.

### 1. Safety net (done)

- The standards are in [ANDROID_STANDARDS.md](ANDROID_STANDARDS.md).
- Spotless with ktlint formats the code, and lint is part of the checks.
- 34 screens and states have baseline screenshots in light and dark, using the app's fake data. The live camera view isn't covered, because it needs a device.
- `.\gradlew.bat checkAll` runs formatting, lint, unit and screenshot checks.

The `:core:testing` module moves to step 3, when a second module first needs shared test helpers.

**Found by the screenshots, to fix in step 4:**
- Lens permission screen: the close button is black on black in dark theme.
- Account screen: shows no name and 0 credits until the data loads.

### 2. Foundations

- Add the tokens above and fix contrast.
- Rewrite `core/designsystem/SPEC.md` to match the chosen design.
- Add tests that check the contrast of every text and background color pair.

**Done when** the contrast tests pass, and only the intended colors change in the screenshots.

### 3. Components and states

- Add shared test helpers in a new `:core:testing` module.
- Build the components and `LoadState`, each with light, dark and large-text previews and screenshots.
- Add a debug-only gallery screen that shows every component.

**Done when** every component has screenshots, a 48 dp touch target and screen reader labels.

### 4. Move features over

One pull request per group, riskiest first:

| Order | Features | Main work |
|---|---|---|
| 1 | Chat, drawer | Split `ThreadScreen` and `DeskDrawer`, add loading and error states for the chat and chat list |
| 2 | Wallet, plans, usage | Clear cost and payment states, contrast, shared cards, `LoadState` |
| 3 | Sign-in, onboarding | Shared fields and buttons, official Google logo |
| 4 | Images, docs, lens, library | Media overlay colors, empty and error states, camera permission refused |
| 5 | Agents, workspaces, settings | Shared rows, search field, empty and error states |

**Done when**, for each feature, there are no raw colors or dimensions, all relevant states exist, ViewModel tests cover them, and the main action has a UI test.

### 5. Accessibility, Bangla and large screens

- **Accessibility:** headings, reduced motion, 200% text size, and a TalkBack pass through chat, top-up and sign-in.
- **Bangla:** translate all strings, switch fonts and line height, and add a language setting.
- **Large screens:** permanent drawer on wide windows, with content kept to the reading width.

**Done when** the main flows work in Bangla, at 200% text, with TalkBack, and on a tablet.

### 6. Keep it that way

- Add lint rules that reject raw colors, raw dimensions and hardcoded text in feature modules.
- Run all checks on every pull request.

**Done when** a pull request with a raw color fails automatically.

## Tests

| Type | Covers |
|---|---|
| Unit | Every ViewModel: loading, success, empty, error and retry |
| Screenshot | Every component and screen state, in light and dark. Key screens also in Bangla and at 200% text |
| UI | Send and stop a message, switch model, top up, sign in, create an image, delete a chat |

Screenshot baselines change only when the visual change is intended, and the pull request shows before and after.

## New dependencies

| Dependency | Why | Ships in the app? |
|---|---|---|
| Spotless + ktlint | Formatting, required by the standards | No |
| Roborazzi + Robolectric | Screenshot tests on the PC, with no emulator | No |
| Compose UI Test, coroutines-test | UI and ViewModel tests | No |
| Material 3 window size class | Layouts for tablet and landscape | Yes, small |

**Architecture change:** one new module, `:core:testing`, plus a `:lint-rules` module in step 6. Neither ships in the app.

## Not included

- Connecting the backend. Error states are built and tested with fake failures until then.
- New features or a visual redesign.

## Decisions needed

1. **What is the final brand color?** The code marks the current green as a placeholder. Settle it before step 2 to avoid recording screenshots twice.
2. **Is Bangla needed for the first release?** If so, translate during step 4 rather than after it.
