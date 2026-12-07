# Clan KDR Tracker (Fabric, Minecraft 26.3)

Client-side mod for Stray PvP (eu.stray.gg / na.stray.gg). Shows kills / deaths / KDR of YOUR clan members only.

## Get the jar (GitHub)
1. Create a new GitHub repo and upload ALL files from this folder (keep the .github folder).
2. Open the "Actions" tab -> "Build mod jar" -> wait for the green check.
3. Open the finished run -> "Artifacts" -> download kdr-tracker-jar -> unzip -> put kdr-tracker-1.2.0.jar in your mods folder (together with Fabric API 0.160.6+26.3). Remove the old kdr-tracker-1.1.0.jar.

## Use
- /kdr gui     - main window (remembers the last tab)
- /kdr start   - start war (resets stats, detects your clan via /guild who <you>)
- /kdr end     - end war (the war is saved to the Wars history)
- /kdr reset, /kdr hud, /kdr status
- /kdr guild <name> - set your clan manually
- /kdr add <nick> / remove <nick> - force a player in/out of your clan list

## Main window tabs
- **Ranking**  - clan leaderboard with gold/silver/bronze rank badges, K / D / KDR and a KDR bar
- **Streaks**  - top killstreak (kills in a row without dying): best streak, current streak
- **Kill log** - live feed of kills/deaths involving your clan
- **Best KDR** - best KDR (min. 5 kills) + that player's best streak
- **Wars**     - history of finished wars (date, length, enemy clan, K/D, KDR); click a war for the per-player breakdown
- **HUD**      - HUD settings: background colour (presets + R/G/B sliders), opacity (0% = fully transparent),
                 border on/off, "Top streak" line on/off, "Move HUD", "Defaults"

## Moving the HUD
HUD tab -> **Move HUD**, then drag the overlay anywhere (it snaps to the edges and the screen centre).
Arrow buttons give 1 px fine adjustment, "Reset pos" puts it back in the top-left corner. Esc / Done saves.

## Saved files (config folder)
- kdr-tracker.json       - your clan + guild cache (as before)
- kdr-tracker-hud.json   - HUD position / colour / options
- kdr-tracker-wars.json  - war history (last 50 wars)
