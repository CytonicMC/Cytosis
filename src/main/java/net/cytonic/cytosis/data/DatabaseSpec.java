package net.cytonic.cytosis.data;

import java.net.SocketAddress;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import org.jetbrains.annotations.NotNullByDefault;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.data.enums.PlayerRank;
import net.cytonic.cytosis.data.objects.ChatMessage;
import net.cytonic.cytosis.data.objects.PlayerData;
import net.cytonic.cytosis.data.objects.PlayerSession;
import net.cytonic.cytosis.data.objects.PunishmentData;
import net.cytonic.cytosis.data.objects.preferences.PreferenceData;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.report.Report;
import net.cytonic.cytosis.snooper.Snoop;

/**
 * The specification for the Cytosis Database interactions Implemented by {@link Database }
 * <p>
 * Unless otherwise noted, all operations are blocking.
 */
@NotNullByDefault
public sealed interface DatabaseSpec permits Database {

    boolean isBanned(UUID player);

    boolean isMuted(UUID player);

    boolean ban(UUID player, PunishmentData data);

    boolean mute(UUID player, PunishmentData data);

    boolean unban(UUID player, @Nullable UUID issuer, String justification);

    boolean unmute(UUID player, @Nullable UUID issuer, String justification);

    PlayerRank getRank(UUID player);

    boolean setRank(UUID player, PlayerRank rank);

    Optional<UUID> findPlayer(String name);

    @Nullable
    PlayerData getPlayer(UUID player);

    boolean updateLastSeen(UUID player);

    PlayerSession getSession(UUID player); // todo: redis this

    boolean trackPlayer(CytosisPlayer player);

    List<PlayerEntry> loadPlayers();

    PlayerEntry loadPlayer(UUID player);

    PreferenceData loadPlayerPreferences(UUID player);

    Set<UUID> loadFriends(UUID player);

    boolean addFriend(UUID player, UUID friend);

    boolean removeFriend(UUID player, UUID friend);

    boolean updatePreferences(UUID player, PreferenceData data);

    boolean logJoin(UUID uuid, SocketAddress ip);

    boolean logSnoop(Snoop snoop);

    boolean logChatMessage(ChatMessage message);

    boolean logReport(Report<?> report);

    record PlayerEntry(PlayerData data,
                       @Nullable PunishmentData banData,
                       @Nullable PunishmentData muteData) {

        public static final Codec<PlayerEntry> CODEC = StructCodec.struct(
            "data", PlayerData.CODEC, PlayerEntry::data,
            "banData", PunishmentData.CODEC.optional(), PlayerEntry::banData,
            "muteData", PunishmentData.CODEC.optional(), PlayerEntry::muteData,
            PlayerEntry::new
        );
    }
}
