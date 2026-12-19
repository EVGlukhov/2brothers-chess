# Android Bluetooth Chess — Project Plan

## Status

Planning only. No Android application code or project scaffold has been created.

## Product goal

Build an Android app for two people to play a standard chess game on separate phones, connected directly over Bluetooth. The board and pieces are displayed in 3D.

## Confirmed MVP scope

- **Platform:** Android, using Kotlin and Jetpack Compose.
- **App language:** English for the first release; Russian can be added later.
- **Game:** standard chess only; Chess960 is out of scope.
- **Chess rules:** use Chesslib rather than implementing move rules from scratch.
- **Connection:** discover and connect to the other player from within the app, using Bluetooth Classic / RFCOMM. Android may still show its own permission or pairing dialogs.
- **Nearby invitations:** a player can announce a new game to nearby users who have the app open and have enabled availability/discovery. Recipients can accept or decline in the app.
- **Board:** 3D GLB assets, fixed camera, portrait orientation. Each player's view places their own side closest to them.
- **Reconnect:** preserve the active game and allow reconnection while the app session remains active.
- **Backend:** gameplay and nearby invitations require no internet connection, accounts, or server.

## Architecture

Use a **modular Android application (modular monolith)**, not backend microservices. Modules have clear APIs and can be tested or replaced independently, but are assembled and installed as one app.

```text
:app                  Application entry point, navigation, dependency wiring
:core:chess           Chess position and rules API, Chesslib integration
:core:game            Game/session state and use cases
:core:transport-api   Transport contracts and versioned invitation/game messages
:data:bluetooth       Android Bluetooth discovery, invitations, pairing, and RFCOMM transport
:feature:connection   Create/join game screens
:feature:game         Gameplay UI and input
:rendering:board3d    GLB scene, board coordinates, and 3D rendering
```

### Dependency boundaries

- UI features depend on game/session APIs, not on the Bluetooth implementation.
- `:data:bluetooth` implements `:core:transport-api`; core logic does not depend on Android Bluetooth APIs.
- Chess rules do not depend on UI, rendering, or Bluetooth.
- The 3D renderer receives display state and does not own chess rules or connection logic.
- `:app` assembles implementations and provides dependencies to features.

Keep modules cohesive; do not create a separate Gradle module for every class or helper.

### Shared UI kit

- Build a reusable UI kit/design system so screens share one visual language instead of styling each screen independently.
- Centralize semantic colors, typography, spacing, shapes, and component states in the Compose theme.
- Provide reusable Compose components for common UI patterns, such as primary/secondary buttons, screen headings, status indicators, and cards.
- Screens should compose these shared components and define only their layout and screen-specific behavior.
- Start in shared `ui/theme` and `ui/components` packages; extract a separate Gradle module only if the project later justifies it.

### Application state

- Do not introduce a global application store or many scattered screen flags during the initial UI-only work.
- Keep temporary or purely visual screen state local to that Compose screen while the UI layout is being built.
- When real Bluetooth behavior is implemented, introduce UI state classes and a `ViewModel` for the connection/ lobby feature.
- Global application state will be introduced only for data shared across screens or features, such as the active connection and game session.
- Persistent settings such as language or sound will use Android DataStore; they are not required for the UI-only prototype.

## Delivery plan

### 0. Select test devices and Android baseline

- Identify two physical Android phones for development and multiplayer testing.
- Record their Android versions and Bluetooth capabilities.
- Choose the minimum supported Android version based on the devices and permission requirements.

**Exit criteria:** two test devices are available and the initial Android support range is documented.

### 1. Create the modular Android project

- Create the Kotlin/Jetpack Compose project and Gradle modules listed above.
- Set up navigation, dependency wiring, and a basic build/run path.
- Add module dependency rules so UI and domain code cannot import concrete Bluetooth classes.
- Establish the shared UI kit before building out feature screens: central theme tokens and reusable Compose components.

**Exit criteria:** the app builds and runs on a test phone; module boundaries are clear; a sample screen uses the shared theme and components rather than duplicating their styling.

### 2. Integrate and verify Chesslib

- Add Chesslib in `:core:chess` and verify Android build compatibility.
- Cover standard move generation, check, checkmate, stalemate, castling, en passant, and promotion with focused tests.
- Verify draw handling for repetition, the 50-move rule, and insufficient material.
- Keep Chess960 out of the MVP.

**Exit criteria:** tested chess API can produce and validate legal moves and identify the agreed game endings without UI or Bluetooth.

### 3. Prove the 3D board on a phone

- Load the supplied board and individual piece GLB files in `:rendering:board3d`.
- Align the board and piece axes, then set piece scale and square positions.
- Map all 64 board squares to chess coordinates and support square selection/highlighting.
- Verify the fixed camera, portrait layout, and per-player board orientation.
- Check rendering performance on the lower-capability test phone.

**Exit criteria:** the initial position renders correctly and a tapped square maps to the intended chess square.

### 4. Build the local game experience

- Add create/join flow and gameplay screens.
- Connect UI input to Chesslib-backed game state.
- Render legal moves, captures, special moves, and game-end states.
- Keep session state independent from the selected transport.

**Exit criteria:** a complete standard game can be played locally using the 3D board.

### 5. Add Bluetooth multiplayer

- Implement device discovery and RFCOMM connection in `:data:bluetooth`.
- Handle required Android permissions, Bluetooth-disabled state, pairing, connection errors, and disconnects.
- Let a player announce a game to nearby users currently available in the app; let recipients accept or decline.
- Define versioned messages for invitations, starting a game, making a move, and ending a game.
- Preserve the active session and support reconnecting while both app sessions remain active.
- Ensure both phones agree on whose turn it is and the current position.
- Verify whether an invitation can be presented when the receiving app is backgrounded; do not promise delivery when the app is closed or outside Bluetooth range.

**Exit criteria:** an available nearby player can receive and accept an invitation; two phones can play a complete game and recover from a temporary disconnect without diverging game state.

### 6. End-to-end verification

- Test both player roles on two physical phones.
- Exercise standard special moves, draw/game-end cases, denied permissions, connection loss, and reconnect.
- Confirm operation on the documented Android support range.

**Exit criteria:** the MVP acceptance criteria below pass on the selected test devices.

## MVP acceptance criteria

- Two users can discover and connect their phones from within the app.
- A host can announce a nearby game; an available nearby player can see the invitation and accept or decline it.
- The app presents a usable 3D chessboard in portrait orientation on both phones.
- Players can complete a standard chess game, including special moves and supported draw conditions.
- Both devices show the same board position and side to move.
- Bluetooth and permission failures are communicated clearly; a temporary disconnect can be recovered during the active app session.
- No internet access, account, or backend is needed to play.
- Nearby invitations require the receiving app to be open and available for discovery; delivery to a closed app or a remote player is not guaranteed.

## Asset notes

- Supplied assets include individual white and black models for all six piece types, a piece-preview GLB, and a separate wooden-board GLB.
- The board model contains 64 separately named square objects, such as `square_a8`.
- Piece models are Y-up, with an approximate base diameter of one unit. The board geometry appears to lie in the X–Y plane with thickness along Z, so its orientation must be normalized before placing pieces.
- Piece bases may need scaling to leave visual margin inside each square.
- Use the individual piece models at runtime; keep the combined preview out of the game scene.
- The GLB files have not yet been added to the Android project.

## Explicitly out of scope for the MVP

- Online play, accounts, and backend services.
- Chess AI.
- Chess960.
- Chat, clocks, ratings, and leaderboards.
- Camera rotation/zoom.
- Restoring a game after either app has been closed.
- Remote invitations and push notifications to players outside Bluetooth range or while their app is closed.
- Russian localization in the first release.

## Learning and collaboration approach

- This is a learning project as well as an app project. The user will write the application code.
- The assistant must not implement or modify application code unless the user explicitly changes this instruction.
- The assistant should explain Kotlin, Java interoperability, Android, architecture, and debugging step by step; review code written by the user and help diagnose errors.
