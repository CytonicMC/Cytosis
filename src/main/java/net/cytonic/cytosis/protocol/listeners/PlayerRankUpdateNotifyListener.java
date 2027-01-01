package net.cytonic.cytosis.protocol.listeners;

import java.util.concurrent.CompletableFuture;

import com.google.errorprone.annotations.Keep;
import net.kyori.adventure.text.Component;

import net.cytonic.cytosis.CytonicNetwork;
import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.data.Database;
import net.cytonic.cytosis.data.enums.PlayerRank;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.managers.RankManager;
import net.cytonic.cytosis.utils.Msg;
import net.cytonic.cytosis.utils.Utils;
import net.cytonic.protocol.NotifyData;
import net.cytonic.protocol.impl.notify.PlayerRankUpdateNotifyPacket.Packet;
import net.cytonic.protocol.notify.NotifyListener;

@Keep
public class PlayerRankUpdateNotifyListener implements NotifyListener<Packet> {

    @Override
    public void onMessage(Packet message, NotifyData notifyData) {
        PlayerRank requestedRank;
        try {
            requestedRank = PlayerRank.valueOf(message.rank());
        } catch (IllegalArgumentException e) {
            Logger.warn("Ignoring invalid player rank update for %s: %s", message.player(), message.rank());
            return;
        }

        CompletableFuture.supplyAsync(() -> Cytosis.get(Database.class).getRank(message.player()))
            .whenComplete((authoritativeRank, throwable) -> {
                if (throwable != null) return; // logged below
                if (authoritativeRank != requestedRank) {
                    Logger.warn("Ignoring non-authoritative rank update for %s", message.player());
                    return;
                }

                applyRank(message, requestedRank);
            }).exceptionally(throwable -> {
                Logger.error("Failed to process a rank update for " + message.player(), throwable);
                return null;
            });
    }

    private void applyRank(Packet message, PlayerRank rank) {
        RankManager rankManager = Cytosis.get(RankManager.class);
        Cytosis.getPlayer(message.player()).ifPresentOrElse(player -> {
            // they are on this server, so we need to update their cosmetics
            rankManager.changeRank(player, rank);
            Component badge = rank.getPrefix()
                .append(Component.text(Utils.captializeFirstLetters(rank.name().toLowerCase()),
                    rank.getTeamColor().textColor()));
            player.network("Your rank has been updated to %s.", Msg.toMini(badge));
        }, () -> {
            rankManager.changeRankSilently(message.player(), rank);
            Cytosis.get(CytonicNetwork.class).updateCachedPlayerRank(message.player(), rank);
        });
    }
}
