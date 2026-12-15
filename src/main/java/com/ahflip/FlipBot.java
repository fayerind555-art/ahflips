package com.ahflip;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class FlipBot {

    enum State {
        IDLE, OPEN_AH, WAIT_AH, SCAN, EVALUATE,
        BUY_NAV, BUY_CLICK, BUY_CONFIRM_WAIT, BUY_VERIFY,
        SELL_PREP, SELL_CMD, SELL_WAIT, COOLDOWN
    }

    record Listing(int page, int slot, String key, int count, double price, String seller) {
        double unit() { return price / count; }
    }

    private static final Pattern PRICE = Pattern.compile("(?i)price[^\\d]*(\\d[\\d,]*(?:\\.\\d+)?)\\s*([kmb])?");
    private static final Pattern DOLLAR = Pattern.compile("\\$\\s*(\\d[\\d,]*(?:\\.\\d+)?)\\s*([kmb])?", Pattern.CASE_INSENSITIVE);
    private static final Pattern SELLER = Pattern.compile("(?i)(?:seller|sold by)\\s*:?\\s*(\\w+)");

    private State state = State.IDLE;
    private Item target;
    private String query;

    private int stateTicks, delay, totalTicks;
    private int page, navPage, retries, pickSlot;
    private String lastSig = "";
    private boolean buyPhase, confirmClicked;
    private final List<Listing> listings = new ArrayList<>();

    private Listing pick;
    private double refUnit;
    private long sellPrice;
    private int invBefore, syncBefore;
    private int failTick = -1, chatMark;

    private double spent, estProfit;
    private int flips;

    // ---------- public API ----------

    public void start(Item item) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        target = item;
        query = item.getName().getString().toLowerCase(Locale.ROOT);
        retries = 0;
        buyPhase = false;
        msg("Mulai flip: " + query + (Config.dryRun ? " [DRY-RUN, pakai /ahflip dry untuk beli beneran]" : " [LIVE]"));
        go(State.OPEN_AH, 0);
    }

    public void stop(String why) {
        if (state != State.IDLE) msg("Berhenti: " + why);
        state = State.IDLE;
    }

    public String status() {
        return "state=" + state + ", item=" + query + ", flips=" + flips
            + ", spent=" + (long) spent + ", estProfit=" + (long) estProfit + ", dry=" + Config.dryRun;
    }

    public void onChat(String s) {
        if (state == State.IDLE) return;
        if (Pattern.compile(Config.failRegex).matcher(s).find()) failTick = totalTicks;
    }

    // ---------- main loop ----------

    public void tick(MinecraftClient mc) {
        totalTicks++;
        if (state == State.IDLE) return;
        if (mc.player == null || mc.interactionManager == null) { state = State.IDLE; return; }
        stateTicks++;
        if (delay > 0) { delay--; return; }

        switch (state) {
            case OPEN_AH -> {
                mc.player.closeHandledScreen();
                mc.player.networkHandler.sendChatCommand("ah " + query);
                go(State.WAIT_AH, 0);
            }
            case WAIT_AH -> {
                HandledScreen<?> h = screen(mc);
                if (h != null && stateTicks > 3 && hasAnyItem(mc, h)) {
                    if (buyPhase) { navPage = 0; lastSig = ""; go(State.BUY_NAV, 3); }
                    else { page = 0; listings.clear(); lastSig = ""; go(State.SCAN, 3); }
                } else if (stateTicks > Config.timeout) {
                    if (++retries > 3) stop("AH tidak terbuka (cek command / koneksi).");
                    else go(State.OPEN_AH, 20);
                }
            }
            case SCAN -> doScan(mc);
            case EVALUATE -> doEvaluate(mc);
            case BUY_NAV -> doBuyNav(mc);
            case BUY_CLICK -> doBuyClick(mc);
            case BUY_CONFIRM_WAIT -> doBuyConfirmWait(mc);
            case BUY_VERIFY -> {
                int got = countItem(mc) - invBefore;
                spent += pick.price();
                flips++;
                msg("Beli " + got + "x " + query + " @ " + fmt(pick.price()) + " dari " + pick.seller());
                mc.player.closeHandledScreen();
                go(State.SELL_PREP, 5);
            }
            case SELL_PREP -> doSellPrep(mc);
            case SELL_CMD -> {
                if (!mc.player.getMainHandStack().isOf(target)) {
                    stop("Item gagal dipindah ke tangan. Item masih di inventory, jual manual.");
                    return;
                }
                mc.player.networkHandler.sendChatCommand("ah sell " + sellPrice);
                confirmClicked = false;
                go(State.SELL_WAIT, 3);
            }
            case SELL_WAIT -> doSellWait(mc);
            case COOLDOWN -> {
                if (stateTicks == 1) mc.player.closeHandledScreen();
                if (stateTicks >= Config.cooldownTicks) { buyPhase = false; retries = 0; go(State.OPEN_AH, 0); }
            }
            default -> {}
        }
    }

    // ---------- phases ----------

    private void doScan(MinecraftClient mc) {
        HandledScreen<?> h = screen(mc);
        if (h == null) { go(State.OPEN_AH, 10); return; }

        StringBuilder sig = new StringBuilder();
        List<Listing> pageListings = new ArrayList<>();
        for (Slot s : ahSlots(mc, h)) {
            ItemStack st = s.getStack();
            if (st.isEmpty() || !st.isOf(target)) continue;
            double p = parsePrice(st);
            if (p <= 0) continue;
            sig.append(s.id).append(':').append(p).append(':').append(st.getCount()).append(';');
            pageListings.add(new Listing(page, s.id, keyOf(st), st.getCount(), p, parseSeller(st)));
        }
        String sg = sig.toString();
        boolean repeated = sg.equals(lastSig);
        if (!repeated) listings.addAll(pageListings);

        Slot next = findByName(mc, h, "next");
        if (repeated || next == null || page + 1 >= Config.maxPages) {
            go(State.EVALUATE, 0);
            return;
        }
        lastSig = sg;
        click(mc, h, next);
        page++;
        go(State.SCAN, Config.pageDelay);
    }

    private void doEvaluate(MinecraftClient mc) {
        mc.player.closeHandledScreen();
        String me = mc.player.getName().getString();
        Listing best = null;
        double bestNet = 0, bestRef = 0, bestPct = 0;

        for (Listing c : listings) {
            if (c.seller() != null && c.seller().equalsIgnoreCase(me)) continue;
            if (c.price() > Config.maxPrice || spent + c.price() > Config.budget) continue;

            List<Listing> comps = new ArrayList<>();
            for (Listing o : listings)
                if (o != c && o.key().equals(c.key()) && o.unit() > c.unit() * 1.0001) comps.add(o);
            List<Listing> same = comps.stream().filter(o -> o.count() == c.count()).toList();
            if (same.size() >= Config.minComps) comps = new ArrayList<>(same);
            if (comps.size() < Config.minComps) continue;

            double ref = comps.stream().mapToDouble(Listing::unit).min().orElse(0);
            double sellUnit = ref * (1 - Config.undercut);
            double net = sellUnit * c.count() * (1 - Config.tax) - c.price();
            double pct = net / c.price() * 100;
            if (pct < Config.minProfitPct || net < Config.minProfitAbs) continue;
            if (net > bestNet) { best = c; bestNet = net; bestRef = ref; bestPct = pct; }
        }

        msg("Scan: " + listings.size() + " listing, " + (page + 1) + " hal.");
        if (best == null) { msg("Tidak ada peluang."); go(State.COOLDOWN, 0); return; }

        if (Config.dryRun) {
            msg("[DRY] Peluang: " + best.count() + "x @ " + fmt(best.price()) + " (" + best.seller() + "), pasar/unit "
                + fmt(bestRef) + ", est profit " + fmt(bestNet) + " (" + String.format("%.1f", bestPct) + "%)");
            go(State.COOLDOWN, 0);
            return;
        }
        if (countItem(mc) > 0) { stop("Inventory sudah berisi " + query + " (bisa merge). Kosongkan dulu."); return; }
        if (mc.player.getInventory().getEmptySlot() == -1) { stop("Inventory penuh."); return; }

        pick = best;
        refUnit = bestRef;
        estProfit += bestNet;
        buyPhase = true;
        retries = 0;
        go(State.OPEN_AH, 0);
    }

    /** Cari listing yang sama persis (item+jumlah+harga) di halaman mana pun; urutan AH bisa berubah. */
    private void doBuyNav(MinecraftClient mc) {
        HandledScreen<?> h = screen(mc);
        if (h == null) { abortBuy("GUI hilang."); return; }

        String sig = pageSignature(mc, h);
        if (sig.equals(lastSig) && stateTicks < 40) return; // halaman belum ter-update

        for (Slot s : ahSlots(mc, h)) {
            ItemStack st = s.getStack();
            if (st.isEmpty() || !st.isOf(target)) continue;
            if (keyOf(st).equals(pick.key()) && st.getCount() == pick.count()
                && Math.abs(parsePrice(st) - pick.price()) <= 0.5) {
                pickSlot = s.id;
                go(State.BUY_CLICK, 1);
                return;
            }
        }

        Slot next = findByName(mc, h, "next");
        if (next == null || navPage + 1 >= Config.maxPages) {
            abortBuy("Listing sudah tidak ada (kemungkinan diambil orang lain).");
            return;
        }
        lastSig = sig;
        click(mc, h, next);
        navPage++;
        go(State.BUY_NAV, 3);
    }

    private String pageSignature(MinecraftClient mc, HandledScreen<?> h) {
        StringBuilder sb = new StringBuilder();
        for (Slot s : ahSlots(mc, h)) {
            ItemStack st = s.getStack();
            if (!st.isEmpty() && st.isOf(target))
                sb.append(s.id).append(':').append(parsePrice(st)).append(':').append(st.getCount()).append(';');
        }
        return sb.toString();
    }

    private void doBuyClick(MinecraftClient mc) {
        HandledScreen<?> h = screen(mc);
        if (h == null) { abortBuy("GUI hilang."); return; }
        Slot s = h.getScreenHandler().getSlot(pickSlot);
        ItemStack st = s.getStack();
        if (st.isEmpty() || !st.isOf(target) || !keyOf(st).equals(pick.key())
            || st.getCount() != pick.count() || Math.abs(parsePrice(st) - pick.price()) > 0.5) {
            abortBuy("Listing sudah berubah / diambil orang lain.");
            return;
        }
        invBefore = countItem(mc);
        syncBefore = h.getScreenHandler().syncId;
        confirmClicked = false;
        chatMark = totalTicks;
        click(mc, h, s);
        go(State.BUY_CONFIRM_WAIT, 2);
    }

    private void doBuyConfirmWait(MinecraftClient mc) {
        if (countItem(mc) > invBefore) { go(State.BUY_VERIFY, 0); return; }
        if (failTick > chatMark) { abortBuy("Server menolak pembelian."); return; }
        HandledScreen<?> h = screen(mc);
        if (h != null && h.getScreenHandler().syncId != syncBefore && !confirmClicked) {
            Slot cs = findConfirm(mc, h);
            if (cs != null) { click(mc, h, cs); confirmClicked = true; delay = 3; return; }
        }
        if (stateTicks > Config.timeout) abortBuy("Timeout menunggu pembelian.");
    }

    private void doSellPrep(MinecraftClient mc) {
        int first = -1, stacks = 0, total = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (st.isOf(target)) { if (first < 0) first = i; stacks++; total += st.getCount(); }
        }
        if (first < 0) { stop("Item hasil beli tidak ditemukan di inventory."); return; }
        if (stacks > 1) { stop("Ada >1 stack " + query + ". Jual manual."); return; }

        sellPrice = Math.max(1, Math.round(refUnit * (1 - Config.undercut) * total));
        if (first < 9) {
            mc.player.getInventory().selectedSlot = first;
        } else {
            mc.interactionManager.clickSlot(0, first, mc.player.getInventory().selectedSlot, SlotActionType.SWAP, mc.player);
        }
        go(State.SELL_CMD, 5);
    }

    private void doSellWait(MinecraftClient mc) {
        HandledScreen<?> h = screen(mc);
        if (h != null && !confirmClicked) {
            Slot cs = findConfirm(mc, h);
            if (cs != null) { click(mc, h, cs); confirmClicked = true; delay = 3; return; }
        }
        if (countItem(mc) == 0) {
            msg("Listed @ " + fmt(sellPrice) + ". Total estimasi profit sesi: " + fmt(estProfit));
            go(State.COOLDOWN, 0);
            return;
        }
        if (stateTicks > Config.timeout) stop("Tidak yakin item ter-list. Cek inventory & /ah.");
    }

    private void abortBuy(String why) {
        msg("Batal beli: " + why);
        estProfit -= 0; // estimasi dihitung saat evaluate; tidak dikoreksi
        buyPhase = false;
        go(State.COOLDOWN, 0);
    }

    // ---------- helpers ----------

    private void go(State s, int d) { state = s; stateTicks = 0; delay = d; }

    private void msg(String s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) mc.player.sendMessage(Text.literal("[AHFlip] " + s), false);
    }

    private static String fmt(double v) { return String.format(Locale.ROOT, "%,.0f", v); }

    private HandledScreen<?> screen(MinecraftClient mc) {
        if (mc.currentScreen instanceof HandledScreen<?> h && !(h instanceof InventoryScreen)) return h;
        return null;
    }

    private List<Slot> ahSlots(MinecraftClient mc, HandledScreen<?> h) {
        List<Slot> out = new ArrayList<>();
        for (Slot s : h.getScreenHandler().slots)
            if (s.inventory != mc.player.getInventory()) out.add(s);
        return out;
    }

    private boolean hasAnyItem(MinecraftClient mc, HandledScreen<?> h) {
        for (Slot s : ahSlots(mc, h)) if (!s.getStack().isEmpty()) return true;
        return false;
    }

    private void click(MinecraftClient mc, HandledScreen<?> h, Slot s) {
        mc.interactionManager.clickSlot(h.getScreenHandler().syncId, s.id, 0, SlotActionType.PICKUP, mc.player);
    }

    private Slot findByName(MinecraftClient mc, HandledScreen<?> h, String needle) {
        for (Slot s : ahSlots(mc, h)) {
            ItemStack st = s.getStack();
            if (!st.isEmpty() && st.getName().getString().toLowerCase(Locale.ROOT).contains(needle)) return s;
        }
        return null;
    }

    private Slot findConfirm(MinecraftClient mc, HandledScreen<?> h) {
        Slot byName = findByName(mc, h, "confirm");
        if (byName != null) return byName;
        for (Slot s : ahSlots(mc, h)) {
            ItemStack st = s.getStack();
            if (st.isOf(Items.LIME_STAINED_GLASS_PANE) || st.isOf(Items.LIME_STAINED_GLASS)
                || st.isOf(Items.GREEN_STAINED_GLASS_PANE)) return s;
        }
        return null;
    }

    private int countItem(MinecraftClient mc) {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (st.isOf(target)) n += st.getCount();
        }
        return n;
    }

    /** Identitas item untuk pencocokan "item yang sama": tipe + enchant + nama custom + damage. */
    private String keyOf(ItemStack st) {
        return Registries.ITEM.getId(st.getItem()) + "|"
            + st.get(DataComponentTypes.ENCHANTMENTS) + "|"
            + st.get(DataComponentTypes.STORED_ENCHANTMENTS) + "|"
            + st.get(DataComponentTypes.CUSTOM_NAME) + "|"
            + st.get(DataComponentTypes.POTION_CONTENTS) + "|"
            + st.getDamage();
    }

    private List<String> loreLines(ItemStack st) {
        List<String> out = new ArrayList<>();
        LoreComponent lore = st.get(DataComponentTypes.LORE);
        if (lore != null) for (Text t : lore.lines()) out.add(t.getString());
        return out;
    }

    /** Parse harga total dari lore. Sesuaikan regex di atas kalau format server beda. */
    private double parsePrice(ItemStack st) {
        List<String> lines = loreLines(st);
        for (String l : lines) { double v = matchPrice(PRICE.matcher(l)); if (v > 0) return v; }
        for (String l : lines) { double v = matchPrice(DOLLAR.matcher(l)); if (v > 0) return v; }
        return -1;
    }

    private double matchPrice(Matcher m) {
        if (!m.find()) return -1;
        double v = Double.parseDouble(m.group(1).replace(",", ""));
        String suf = m.group(2);
        if (suf != null) {
            switch (suf.toLowerCase(Locale.ROOT)) {
                case "k" -> v *= 1_000;
                case "m" -> v *= 1_000_000;
                case "b" -> v *= 1_000_000_000;
            }
        }
        return v;
    }

    private String parseSeller(ItemStack st) {
        for (String l : loreLines(st)) {
            Matcher m = SELLER.matcher(l);
            if (m.find()) return m.group(1);
        }
        return "?";
    }
}
