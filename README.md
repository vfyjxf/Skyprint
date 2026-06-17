# Skyprint

Skyprint is an experimental Minecraft blueprint mod for NeoForge 1.21.1.

It focuses on factory-game style blueprint workflows: select or load a
structure, preview it in a planning view, validate placement requirements, and
construct it through player-aware placement rules.

The project is still in internal development, so APIs may change freely while
the preview, placement, configuration, and compatibility boundaries are refined.

## Development Client

```bash
./gradlew :blueprint-neoforge:runClient
```

In game, use the blueprint tool to open the planning mode, pick a development
blueprint, preview it, adjust its placement, and send a build request to the
server.
