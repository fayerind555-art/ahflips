# AHFlip Project Progress

## Environment
- Minecraft: 1.21.4
- Loader: Fabric
- Java: 21
- Language: Java

## Repository
- GitHub: https://github.com/fayerind555-art/ahflips
- Local folder: C:\mymod\ahflip
- Package: com.ahflip

## Current Status
- [x] Git repository connected to GitHub.
- [x] Initial source code uploaded.
- [x] Architecture documentation added.
- [ ] Baseline build verified.
- [ ] Existing implementation reviewed.
- [ ] Server behavior tested.

## AI Responsibilities
- GPT: Coordinator and technical reviewer.
- Claude: Primary developer.
- Gemini: Independent reviewer.

## Current Development Priority
1. Verify the project builds.
2. Review existing auction-house scanning logic.
3. Identify bugs and missing features.
4. Agree on changes before implementation.

## Important
Do not edit the project without reviewing the current source code first. Do not claim something works without testing it.

## Runtime Test Report — Piston Flip

**Status:** Observed in LIVE mode  
**Source:** Minecraft server chat screenshot interpreted by Grok

### Observed behavior
- `dryRun = false`
- Started flipping Pistons.
- Scanned 165 listings across 8 pages.
- Bought 64 Pistons.
- Purchase confirmation showed approximately $249,000.
- Another log message reported 64 Pistons bought at $1,000,000 from `?`.
- Listed 64 Pistons for approximately $2,475,000.
- Listing tax displayed approximately $49,500.
- Session estimated profit displayed $1,435,500.

### Known server limitation
- DonutSMP does not display seller names for these auction listings.
- `?` is expected behavior.
- Do not attempt to fix seller identification or treat missing seller names as an error.

### Issues requiring investigation

1. **Purchase price inconsistency**
   - One message reports $249,000.
   - Another reports $1,000,000.
   - Trace both values and determine why they differ.

2. **Profit calculation**
   - Verify that profit uses the actual purchase cost, actual listing price, and 2% tax.
   - Do not trust estimated profit until verified.

3. **Transaction verification**
   - Confirm that the bot verifies the actual purchased quantity and cost before recording a successful flip.

### Instructions for AI developers
- Inspect the existing implementation before changing anything.
- Trace the purchase-price value from auction scanning through buying, logging, and profit calculation.
- Identify the root cause before editing.
- Avoid unrelated changes.
- Do not modify seller identification behavior.

### Testing requirement
After fixing, test with dry-run first. Then verify a controlled live transaction and compare displayed values against actual server balance changes.
