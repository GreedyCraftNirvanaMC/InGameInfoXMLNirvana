# Changelog

## 1.0.0

- Ported InGame Info XML to Minecraft 1.21.1 and NeoForge with Java 21.
- Added a configurable HUD with nine screen anchors, item icons, armor durability, status effects and localized labels.
- Preserved XML, JSON and TXT layouts, legacy expression aliases and 471 tag keys. Use `/igi taglist` to search them in game.
- Added `/igi config` and an example [exploration layout](examples/InGameInfoExplore.xml). Existing Forge settings need to be re-entered.
- Removed the LunatriusCore requirement. Clients can join unmodified servers. Servers can opt in to sharing the world seed for slime chunk checks.
