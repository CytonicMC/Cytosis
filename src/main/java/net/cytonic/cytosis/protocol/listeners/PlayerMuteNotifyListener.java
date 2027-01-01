package net.cytonic.cytosis.protocol.listeners;

import java.util.UUID;

import net.cytonic.cytosis.CytonicNetwork;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.data.Database;
import net.cytonic.cytosis.data.objects.PunishmentData;
import net.cytonic.cytosis.messaging.Subjects;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.protocol.impl.notify.MuteNotifyPacket;
import net.cytonic.protocol.utils.NotifyHandler;

public class PlayerMuteNotifyListener {

    @NotifyHandler(subject = Subjects.PLAYER_MUTE)
    public static void onPacket(MuteNotifyPacket.Packet packet) {
        UUID player = packet.uuid();
        Thread.startVirtualThread(() -> {
            PunishmentData data = Cytosis.get(Database.class).loadPlayer(player).muteData();
            if (data == null) return;
            Cytosis.get(CytonicNetwork.class).getMutedPlayers().put(player, data);
            Cytosis.getPlayer(player).ifPresent(p -> p.sendMessage(Msg.formatMuteMessage(data)));
        });
    }

}
