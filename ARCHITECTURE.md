# AHFlip Architecture

## Project Information
- Project: AHFlip
- Minecraft: 1.21.4
- Mod Loader: Fabric
- Java: 21
- Package: `com.ahflip`
- Repository: https://github.com/fayerind555-art/ahflips

## Source Structure

### AhFlipMod.java
Main mod entry point. Handles initialization and command registration.

### Config.java
Stores configuration and user-adjustable settings.

### FlipBot.java
Handles the auction house flipping automation.

## Development Rules

1. Read the existing source code before making changes.
2. Do not assume older project documentation matches the current code.
3. Do not rewrite entire files unless necessary.
4. Preserve existing working functionality.
5. Explain the purpose of each significant change.
6. Build the mod after making changes.
7. Report build errors honestly.
8. Do not claim a feature works without testing it.
9. Coordinate changes through GitHub and `PROGRESS.md`.
10. Avoid simultaneous edits to the same files.

## AI Collaboration

- GPT: Project coordinator and technical reviewer.
- Claude: Primary implementation and development.
- Gemini: Independent code review and alternative solutions.

All AI agents must read this file and `PROGRESS.md` before working.

## Important Rule

The actual source code is the source of truth. If documentation conflicts with the implementation, inspect the code and update the documentation.