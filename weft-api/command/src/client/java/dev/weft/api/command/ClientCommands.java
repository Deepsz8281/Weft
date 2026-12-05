package dev.weft.api.command;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Helpers for client command feedback. Call on the client thread. */
public final class ClientCommands {
    private ClientCommands() {}

    /** Shows a client-side system message in chat. */
    public static void sendFeedback(Component message) {
        Minecraft.getInstance().gui.getChat().addClientSystemMessage(message);
    }

    /** Shows a red client-side system message in chat. */
    public static void sendError(Component message) {
        sendFeedback(message.copy().withStyle(ChatFormatting.RED));
    }
}
