<div align="center">
  <img src="app/src/main/res/drawable-nodpi/chess_hero_art.png" width="270" alt="Two chess knights beneath a golden crown">
  <h1>Two Brothers Chess</h1>
  <p><strong>Chess for two on Android</strong><br>
  Pass the phone after each move or play on separate devices.</p>
  <p>
    <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-FFC247?style=flat-square&labelColor=352015">
    <img alt="Kotlin and Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-FFC247?style=flat-square&labelColor=352015">
    <img alt="Kotlin Kotlin and Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-FFC247?style=flat-square&labelColor=352015">
    <a href="LICENSE"><img alt="MIT license" src="https://img.shields.io/badge/License-MIT-FFC247?style=flat-square&labelColor=352015"></a>
  </p>
  <p><a href="#play">Start a game</a> · <a href="#build">Build the APK</a> · <a href="MULTIPLAYER_ROADMAP.md">Roadmap</a></p>
</div>

чй
<p align="center">
  <img src="design/screenshots/06-2d.png" width="30%" alt="Classic 2D chessboard with coordinates">
  &nbsp;
  <img src="design/screenshots/06-3d.png" width="30%" alt="3D chessboard with wooden pieces">
  &nbsp;
  <img src="design/screenshots/07-Moves.png" width="30%" alt="Move history below the board">
</p>

<a id="play"></a>
## Start a game

You can play locally without an internet connection. Choose a mode based on how many phones you have.

| Mode | How to play |
| --- | --- |
| **One phone · Pass & Play** | Choose a time control and take turns on the same screen. |
| **Two phones · Bluetooth** | Enable Bluetooth on both phones. One player hosts a game and the other joins it from the list of nearby games. |
| **Two phones · Wi-Fi Direct** | Turn on Wi-Fi and allow nearby device discovery. Host a game on one phone and search for it on the other. |

### At the board

- **Board view.** Switch between 2D and 3D during a game. Adjust the viewing angle, toggle coordinates, and customize move highlighting.
- **Chess clock.** Set each player’s starting time and increment. For example, **5+3** gives each player five minutes to start and adds three seconds to their clock after every move.
- **Move history.** Open the move list below the board to review how the position developed.
- **Rematch.** Invite your opponent to play again when the game ends.

The interface is available in English and Russian.

<a id="build"></a>
## Build for Android

You’ll need Android Studio, Android SDK Platform **37.1**, and a device or emulator running **Android 8.0** (API 26) or later. Use Android Studio’s bundled JDK for Gradle.
