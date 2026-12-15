package com.ahflip;

/** Semua nilai bisa diubah in-game: /ahflip set <key> <value> */
public class Config {
    public static boolean dryRun = true;        // true = cuma lapor peluang, tidak beli
    public static double minProfitPct = 15;     // profit bersih minimum (%)
    public static double minProfitAbs = 1000;   // profit bersih minimum (uang in-game)
    public static double undercut = 0.01;       // jual sedikit di bawah harga pasar (1%)
    public static double tax = 0.02;            // tax AH (2%)
    public static double maxPrice = 5_000_000;  // harga maks per pembelian
    public static double budget = 20_000_000;   // total belanja maks per sesi
    public static int minComps = 3;             // minimal listing pembanding
    public static int maxPages = 8;             // maks halaman AH yang discan
    public static int pageDelay = 8;            // tick tunggu setelah ganti halaman
    public static int cooldownTicks = 40;       // jeda antar siklus
    public static int timeout = 100;            // tick timeout per state

    // Sesuaikan dengan format pesan server
    public static String failRegex = "(?i)(not enough|insufficient|already (been )?(sold|purchased|bought)|no longer|can'?t afford|cannot afford|doesn'?t exist)";

    public static boolean set(String key, double v) {
        switch (key) {
            case "minProfitPct" -> minProfitPct = v;
            case "minProfitAbs" -> minProfitAbs = v;
            case "undercut" -> undercut = v;
            case "tax" -> tax = v;
            case "maxPrice" -> maxPrice = v;
            case "budget" -> budget = v;
            case "minComps" -> minComps = (int) v;
            case "maxPages" -> maxPages = (int) v;
            case "pageDelay" -> pageDelay = (int) v;
            case "cooldown" -> cooldownTicks = (int) v;
            case "timeout" -> timeout = (int) v;
            default -> { return false; }
        }
        return true;
    }

    public static final String[] KEYS = {"minProfitPct","minProfitAbs","undercut","tax","maxPrice","budget","minComps","maxPages","pageDelay","cooldown","timeout"};
}
