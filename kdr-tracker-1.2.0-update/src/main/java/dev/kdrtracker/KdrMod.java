package dev.kdrtracker;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class KdrMod implements ClientModInitializer {

    private static void say(com.mojang.brigadier.context.CommandContext<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> c, String msg) {
        c.getSource().sendFeedback(Component.literal("§8[§aKDR§8] §f" + msg));
    }

    @Override
    public void onInitializeClient() {
        Tracker.load();

        // Kill feed
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) Tracker.onMessage(message.getString());
        });

        // Lookup queue + reading the "Guild <name>" GUI opened by /guild who
        ClientTickEvents.END_CLIENT_TICK.register(Tracker::tick);
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof AbstractContainerScreen<?> cs)
                Tracker.onScreenTitle(client, cs.getTitle().getString());
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> Tracker.onShutdown());

        // HUD
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("kdrtracker", "hud"), Hud::render);

        // Commands
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> dispatcher.register(
            ClientCommands.literal("kdr")
                .executes(c -> { say(c, "Commands: gui, start, end, reset, hud, status, guild <name>, add <nick>, remove <nick>"); return 1; })
                .then(ClientCommands.literal("start").executes(c -> {
                    Tracker.start(Minecraft.getInstance());
                    say(c, "War tracking started. Stats reset."); return 1; }))
                .then(ClientCommands.literal("end").executes(c -> {
                    Tracker.stop(); say(c, "War ended."); return 1; }))
                .then(ClientCommands.literal("gui").executes(c -> {
                    Tracker.openGuiNextTick = true; return 1; }))
                .then(ClientCommands.literal("reset").executes(c -> {
                    Tracker.reset(); say(c, "Stats reset."); return 1; }))
                .then(ClientCommands.literal("hud").executes(c -> {
                    Tracker.hudVisible = !Tracker.hudVisible;
                    say(c, "HUD " + (Tracker.hudVisible ? "shown" : "hidden")); return 1; }))
                .then(ClientCommands.literal("status").executes(c -> {
                    say(c, "Tracking: " + Tracker.active + " | My clan: " + Tracker.myGuild
                        + " | Players seen: " + Tracker.playersSeen()
                        + " | Lookups pending: " + Tracker.pendingLookups()); return 1; }))
                .then(ClientCommands.literal("guild").then(ClientCommands.argument("name", StringArgumentType.word()).executes(c -> {
                    Tracker.myGuild = StringArgumentType.getString(c, "name");
                    Tracker.save(); say(c, "My clan set to " + Tracker.myGuild); return 1; })))
                .then(ClientCommands.literal("add").then(ClientCommands.argument("nick", StringArgumentType.word()).executes(c -> {
                    Tracker.addManual(StringArgumentType.getString(c, "nick"));
                    say(c, "Added to my clan list."); return 1; })))
                .then(ClientCommands.literal("remove").then(ClientCommands.argument("nick", StringArgumentType.word()).executes(c -> {
                    Tracker.removeManual(StringArgumentType.getString(c, "nick"));
                    say(c, "Removed from manual list."); return 1; })))
        ));
    }
}
