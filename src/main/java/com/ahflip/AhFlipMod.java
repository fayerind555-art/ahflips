package com.ahflip;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.command.argument.ItemStackArgumentType;
import net.minecraft.item.Item;
import net.minecraft.text.Text;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class AhFlipMod implements ClientModInitializer {
    public static final FlipBot BOT = new FlipBot();

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(BOT::tick);
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> BOT.onChat(msg.getString()));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
            dispatcher.register(literal("ahflip")
                .then(literal("stop").executes(c -> {
                    BOT.stop("dihentikan.");
                    return 1;
                }))
                .then(literal("dry").executes(c -> {
                    Config.dryRun = !Config.dryRun;
                    say(c.getSource(), "dryRun = " + Config.dryRun + (Config.dryRun ? " (tidak beli)" : " (BELI BENERAN)"));
                    return 1;
                }))
                .then(literal("status").executes(c -> {
                    say(c.getSource(), BOT.status());
                    return 1;
                }))
                .then(literal("set")
                    .then(argument("key", StringArgumentType.word())
                        .suggests((ctx, b) -> { for (String k : Config.KEYS) b.suggest(k); return b.buildFuture(); })
                        .then(argument("value", DoubleArgumentType.doubleArg())
                            .executes(c -> {
                                String k = StringArgumentType.getString(c, "key");
                                double v = DoubleArgumentType.getDouble(c, "value");
                                say(c.getSource(), Config.set(k, v) ? k + " = " + v : "key tidak dikenal");
                                return 1;
                            }))))
                .then(argument("item", ItemStackArgumentType.itemStack(access))
                    .executes(c -> {
                        Item item = ItemStackArgumentType.getItemStackArgument(c, "item").getItem();
                        BOT.start(item);
                        return 1;
                    })));
        });
    }

    static void say(FabricClientCommandSource src, String s) {
        src.sendFeedback(Text.literal("[AHFlip] " + s));
    }
}
