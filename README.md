# InGameInfoXMLNirvana

[![Build](https://github.com/GreedyCraftNirvanaMC/InGameInfoXMLNirvana/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/GreedyCraftNirvanaMC/InGameInfoXMLNirvana/actions/workflows/build.yml)

A configurable Minecraft 1.21.1 HUD for **NeoForge 21.1.268** and Java 21. Install
`ingameinfoxmlnirvana-1.21.1-1.0.0.jar` in the client's `mods/` directory. Minecraft
and NeoForge supply all runtime dependencies. The client can join a server without
this mod. Server installation is optional.

Download the JAR from **Artifacts** on a successful [main branch build](https://github.com/GreedyCraftNirvanaMC/InGameInfoXMLNirvana/actions/workflows/build.yml?query=branch%3Amain).
Extract the ZIP before installation. GitHub keeps each artifact for seven days.
The build summary lists the JAR's SHA-256 checksum. See the [changelog](CHANGELOG.md)
for version history.

The built-in HUD shows the game clock, biome, light, experience, FPS, entity
counts, held items, armor durability and status effects. The layout language
also exposes coordinates, compass headings, item counts, mouse targets, redstone
signals, nearby players, mount statistics, weather, network and memory data.

## Start with a layout

1. Join a world. Run `/igi taglist` to search tag names, aliases and descriptions.
2. Run `/igi save InGameInfoCustom.xml` to export the active layout into `config/`.
3. Edit that file in UTF-8. Run `/igi load InGameInfoCustom.xml` to select it.
4. Run `/igi reload` after each further edit. A failed load leaves the last
   working layout in use. Run `/igi load default` to return to the bundled layout.

For a ready-made Chinese exploration HUD, copy
[InGameInfoExplore.xml](examples/InGameInfoExplore.xml) to `config/` and run
`/igi load InGameInfoExplore.xml`. It uses all nine anchors. Some lines appear
only when you hold an item, wear armor, have an active effect or target a block.

| Command | Action |
| --- | --- |
| `/igi` | Show the available subcommands. |
| `/igi enable` and `/igi disable` | Show or hide the HUD for the current session. |
| `/igi taglist` | Browse 193 tag definitions, including ranges and aliases for 471 accepted keys. |
| `/igi config` | Open the NeoForge configuration screen. |
| `/igi load <filename>` | Load a layout relative to `config/` and remember it on success. |
| `/igi load default` | Select the resource-pack or built-in layout. |
| `/igi save <filename>` | Export a copy in the format selected by its extension. |
| `/igi reload` | Read the selected layout again. |

The toggle key starts unbound. Assign it in **Options → Controls → Key Binds**
under InGameInfoXMLNirvana. The client settings live in
`config/ingameinfoxmlnirvana-client.toml`. They include scale (0.25–4.0),
per-anchor offsets, visibility in chat and on the player list, vanilla effect
icons, item decorations and a file refresh interval. By default F3 hides this
HUD. With `replaceDebug` enabled, F3 shows this HUD in place of the debug text.

## Layout formats

The layout extension selects XML, JSON or TXT. Each group uses one of these anchors.

| Left | Center | Right |
| --- | --- | --- |
| `topleft` | `topcenter` | `topright` |
| `middleleft` | `middlecenter` | `middleright` |
| `bottomleft` | `bottomcenter` | `bottomright` |

Offsets use `X Y` in scaled GUI pixels. Negative offsets move left or up.
Each row concatenates its expressions. A row that evaluates to an empty string
disappears. Use a single space for an intentional gap. Use `{tag}` inside
strings, or use the `var` expression. `$e` selects yellow and `$r` resets styling.

The following three layouts render the same line.

```xml
<config>
  <lines at="topleft">
    <line>
      <str>$e{mctime} $r</str>
      <if><var>daytime</var><str>Day</str><str>Night</str></if>
    </line>
  </lines>
</config>
```

```json
{
  "topleft": [
    [{"str": "$e{mctime} $r"}, {"if": [{"var": "daytime"}, {"str": "Day"}, {"str": "Night"}]}]
  ]
}
```

```text
<topleft>$e{mctime} $r<if[<daytime>[Day/Night]]>
```

- Use `potionicon0` through `potionicon31` for effects and `nearbyplayername0`
  through `nearbyplayername15` for nearby players. Distance determines player
  order. Sneaking players are excluded.
- Use `if`, `and`, `or`, `xor`, `not`, `equal`, `lesser`, `greater`, `contains`,
  `op`, `min` and `max` for decisions. In `op`, put the operator and base value
  first, then all thresholds, the corresponding results and an optional fallback.
  Operators include `gt`, `ge`, `lt`, `le`, `eq` and `ne`.
- Use `add`, `sub`, `mul`, `div`, `mod`, `modi`, `pct` and `round` for arithmetic.
  For example, `<round[<pct[<xpthislevel>/<xpcap>]>/0]>%` prints progress.
- `str`, `num`, `var`, `concat`, `trans`, `formattedtime` and `formattednumber`
  handle strings, translation keys and Java date or decimal patterns.
  Translation templates accept both `{tag}` and `%s` substitutions.
- `<itemquantity[minecraft:torch]>` counts torches. `<icon[minecraft:torch]>`
  draws one. Texture icons accept a resource path, optional display rectangle
  (`x, y, width, height`) and optional source rectangle with texture dimensions
  (`u, v, width, height, textureWidth, textureHeight`).
- `<file[info.txt]>` displays the first UTF-8 line of `config/info.txt`.
  The default refresh interval is five seconds. Each interval allows up to 64
  distinct files and each line is limited to 4096 characters. Use `.txt` files
  under `config/` or place other formats inside `config/ingameinfo/`.

Layout files are limited to 2 MiB and 64 nested expression levels. XML rejects
DOCTYPE declarations and external entities. Use relative paths in existing
configuration directories. Export to a new filename to preserve an edited original.
XML and JSON support multiline strings. TXT uses one physical line per HUD row.

## Moving from Forge 1.12.2

Copy your old XML, JSON or TXT layouts to `config/`. The first launch looks for
`InGameInfo.xml` there. The old XML form `<value type="variable">day</value>`
and the upstream function aliases still work. Resource packs may override
`assets/ingameinfoxmlnirvana/ingameinfo.xml`. The legacy path
`assets/ingameinfo/ingameinfo.xml` takes precedence when present.

- Re-enter old Forge `.cfg` settings in `/igi config`. There is no automatic
  migration of Forge settings, key bindings, mod integrations or world saves.
  The HUD adds no blocks, entities or persistent world data.
- Use current namespaced item and texture IDs. Numeric block and biome IDs are
  runtime registry indices. `mouseovermetadata` returns the block state's index
  within its own block. Item damage describes wear. Old subtypes use distinct
  registry names after flattening.
- Vanilla dimension IDs remain `-1`, `0` and `1`. Custom dimensions use their
  namespaced IDs. The `daytime` tag follows vanilla sky darkening, so a strong
  thunderstorm can change its result at noon.
- The default HUD localizes its labels, shows the name of a non-damageable item
  and follows the vanilla experience command for points in the current level.
  Infinite effects show the infinity symbol and report a positive tick count.
- In singleplayer the world size is measured asynchronously, at most once a
  minute per active layout. Unavailable sizes return `-1`. Multiplayer weather
  timers return `?`. Remote exhaustion and local difficulty use the data the
  client receives and can differ from the server.

### Optional server seed sharing

Singleplayer uses the integrated server's seed. A remote server can install the
same JAR and set `shareSeed = true` in `config/ingameinfoxmlnirvana-server.toml`.
**This shares the full world seed with every joining player who has the mod.**
It defaults to `false`. Changes take effect for new connections. When the seed
is unavailable, `seed` returns `0` and `slimechunk` returns `false`. The client
clears any received seed on disconnect.

## Development

The mod ID is `ingameinfoxmlnirvana`. Java sources live under
`com.gctn.ingameinfoxmlnirvana`. Use the included Gradle wrapper and a locally
installed Java 21 toolchain. Automatic JDK downloads are disabled.

```powershell
.\gradlew.bat clean build
.\gradlew.bat runClient
.\gradlew.bat runServer
```

Gradle also checks `JDK21_HOME` and `JAVA_HOME_21_X64`. On Windows,
`gradlew.bat` supplies a local JDK 21 candidate from `%ProgramFiles%\Java`
for installations missing from the registry. This leaves `JAVA_HOME` and
`PATH` unchanged. For other locations, pass
`"-Dorg.gradle.java.installations.paths=C:/path/to/jdk-21"` to the wrapper
or set the toolchain location in your IDE.
The client uses `run/` and the development server uses `run/server/`. The
distributable JAR is in `build/libs/`.

`build` runs `layoutTest` through the test task. It checks tag coverage against
the upstream registration list, translations, daylight, legacy layouts, format
conversion, branch evaluation, expression results and invalid file handling.
The verification source set and example layouts stay outside the production JAR.

## Attribution

This port is based on [InGame Info XML 2.8.2 by Lunatrius](https://github.com/Lunatrius/InGame-Info-XML/tree/8bb2d1d90800744d567222f405e099cfc0515737)
for Forge 1.12.2. Upstream also credits DaftPVF and bspkrs. See [LICENSE](LICENSE)
for the MIT terms and [TEMPLATE_LICENSE.txt](TEMPLATE_LICENSE.txt) for the NeoForge MDK.
