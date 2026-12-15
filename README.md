# AH Flip (Fabric 1.21.4, client-side)

Build: `gradle build` (Java 21) -> `build/libs/ahflip-1.0.0.jar` -> taruh di folder mods (butuh Fabric API).

Command:
- `/ahflip <item>`  mulai (default DRY-RUN: cuma lapor peluang)
- `/ahflip dry`     toggle dry-run / live
- `/ahflip stop`    berhenti
- `/ahflip status`
- `/ahflip set <key> <value>`  minProfitPct, minProfitAbs, undercut, tax, maxPrice, budget, minComps, maxPages, pageDelay, cooldown, timeout

Yang HARUS dicek di server (belum ada akses ke DonutSMP dari sini):
1. Format lore harga -> regex PRICE/DOLLAR di FlipBot.java.
2. Tombol halaman berikutnya bernama "next"; layar konfirmasi punya tombol "confirm" atau lime glass.
3. Pesan gagal beli -> Config.failRegex.
4. Cek aturan server soal automation sebelum mode live.
