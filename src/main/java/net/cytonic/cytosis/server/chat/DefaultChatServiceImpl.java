package net.cytonic.cytosis.server.chat;

import net.kyori.adventure.text.Component;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.managers.ChatManager;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.utils.Preferences;

public class DefaultChatServiceImpl<P extends CytosisPlayer> implements ChatService<P> {

    @Override
    public void handleAllChat(P player, String originalMessage) {
        Component message = player.formattedName().append(ChatManager.renderMessage(originalMessage, player.getRank()));
        Cytosis.getOnlinePlayers().forEach((p) -> {
            if (p.getPreference(Preferences.IGNORED_CHAT_CHANNELS).all()) return;
            p.sendMessage(message);
        });
    }
}