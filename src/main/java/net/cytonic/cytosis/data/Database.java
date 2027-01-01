package net.cytonic.cytosis.data;

import java.net.SocketAddress;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.google.gson.JsonParser;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Field;
import com.mongodb.client.model.UnwindOptions;
import com.mongodb.client.model.Updates;
import net.minestom.server.codec.Transcoder;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.jetbrains.annotations.NotNullByDefault;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.bootstrap.annotations.CytosisComponent;
import net.cytonic.cytosis.data.enums.PlayerRank;
import net.cytonic.cytosis.data.objects.ChatMessage;
import net.cytonic.cytosis.data.objects.PlayerData;
import net.cytonic.cytosis.data.objects.PlayerFriends;
import net.cytonic.cytosis.data.objects.PlayerJoin;
import net.cytonic.cytosis.data.objects.PlayerSession;
import net.cytonic.cytosis.data.objects.PunishmentData;
import net.cytonic.cytosis.data.objects.preferences.PreferenceData;
import net.cytonic.cytosis.logging.Logger;
import net.cytonic.cytosis.player.CytosisPlayer;
import net.cytonic.cytosis.report.Report;
import net.cytonic.cytosis.report.ReportManager;
import net.cytonic.cytosis.snooper.Snoop;
import net.cytonic.cytosis.utils.Utils;
import net.cytonic.protocol.impl.notify.MuteNotifyPacket;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.gt;
import static com.mongodb.client.model.Filters.or;
import static com.mongodb.client.model.Updates.set;
import static com.mongodb.client.model.Updates.setOnInsert;

@CytosisComponent(dependsOn = {MongoDatabase.class, RedisDatabase.class})
@NotNullByDefault
public non-sealed class Database implements DatabaseSpec {

    // mongo collections
    public static final String BANNED = "player-bans";
    public static final String MUTED = "player-mutes";
    public static final String PLAYERS = "players";
    public static final String SESSIONS = "player-session";
    public static final String PREFERENCES = "player-preferences";
    public static final String FRIENDS = "players-friends";
    public static final String JOIN_LOG = "players-joins";
    public static final String SNOOP_LOG = "snoops";
    public static final String REPORT_LOG = "player-reports";
    public static final String CHAT_LOG = "player-messages";

    /**
     * Matches punishments that are still in effect. Permanent punishments have no expiry, and {@code eq(field, null)}
     * matches both null and missing fields.
     */
    private static Bson activePunishment() {
        return and(eq("active", true), or(eq("expiry", null), gt("expiry", Instant.now().toEpochMilli())));
    }

    /**
     * Older versions could upsert punishments holding nothing but revocation details. Those can't be decoded, and would
     * otherwise stop every player from loading.
     */
    private static Document dropIncompletePunishments(Document entry) {
        for (String key : List.of("banData", "muteData")) {
            if (entry.get(key) instanceof Document punishment && !punishment.containsKey("id")) {
                entry.remove(key);
            }
        }
        return entry;
    }

    private MongoDatabase db() {
        return Cytosis.get(MongoDatabase.class);
    }

    @Override
    public boolean isBanned(UUID player) {
        return db().documentExists(player, BANNED, activePunishment());
    }

    @Override
    public boolean isMuted(UUID player) {
        return db().documentExists(player, MUTED, activePunishment());
    }

    @Override
    public boolean ban(UUID player, PunishmentData data) {
        try {
            db().setDocument(player, BANNED, data, PunishmentData.CODEC);
            Cytosis.get(RedisDatabase.class)
                .addToGlobalHash("banned_players", player.toString(), Utils.toJson(data, PunishmentData.CODEC));
        } catch (Exception e) {
            Logger.error("Error banning player: ", e);
            return false;
        }
        return true;
    }

    @Override
    public boolean mute(UUID player, PunishmentData data) {
        try {
            db().setDocument(player, MUTED, data, PunishmentData.CODEC);
            Cytosis.get(RedisDatabase.class)
                .addToGlobalHash("muted_players", player.toString(), Utils.toJson(data, PunishmentData.CODEC));
            new MuteNotifyPacket.Packet(player).publish();
        } catch (Exception e) {
            Logger.error("Error muting player: ", e);
            return false;
        }
        return true;
    }

    @Override
    public boolean unban(UUID player, @Nullable UUID issuer, String justification) {
        try {
            // not an upsert, revoking a missing punishment must not create a broken one
            db().getCollection(BANNED).updateOne(eq("_id", player), Updates.combine(
                set("active", false),
                set("revoked", true),
                set("revocation_reason", justification),
                set("revoker", issuer == null ? null : issuer.toString())
            ));
            Cytosis.get(RedisDatabase.class)
                .removeFromGlobalHash("banned_players", player.toString());
        } catch (Exception e) {
            Logger.error("Error unbanning player: ", e);
            return false;
        }
        return true;
    }

    @Override
    public boolean unmute(UUID player, @Nullable UUID issuer, String justification) {
        try {
            // not an upsert, revoking a missing punishment must not create a broken one
            db().getCollection(MUTED).updateOne(eq("_id", player), Updates.combine(
                set("active", false),
                set("revoked", true),
                set("revocation_reason", justification),
                set("revoker", issuer == null ? null : issuer.toString())
            ));
            Cytosis.get(RedisDatabase.class)
                .removeFromGlobalHash("muted_players", player.toString());
        } catch (Exception e) {
            Logger.error("Error unmuting player: ", e);
            return false;
        }
        return true;
    }

    @Override
    public PlayerRank getRank(UUID player) {
        return getPlayer(player).rank();
    }

    @Override
    public boolean setRank(UUID player, PlayerRank rank) {
        try {
            db().updateDocument(player, PLAYERS, Updates.set("rank", rank.name()));
        } catch (Exception e) {
            Logger.error("Error changing player rank: ", e);
            return false;
        }
        return true;
    }

    @Override
    public Optional<UUID> findPlayer(String name) {
        PlayerData data = db().getDocument(PLAYERS, PlayerData.CODEC, eq("username", name));
        if (data == null) return Optional.empty();
        return Optional.of(data.uuid());
    }

    @Override
    @Nullable
    public PlayerData getPlayer(UUID player) {
        return db().getDocument(player, PLAYERS, PlayerData.CODEC);
    }

    @Override
    public boolean updateLastSeen(UUID player) {
        try {
            db().updateDocument(player, PLAYERS, Updates.set("last_seen", Instant.now().toEpochMilli()));
        } catch (Exception e) {
            Logger.error("Failed to update last seen: ", e);
            return false;
        }
        return true;
    }

    @Override
    public PlayerSession getSession(UUID player) {
        String raw = Cytosis.get(RedisDatabase.class).getFromHash(SESSIONS, player.toString());
        return PlayerSession.fromJson(raw);
    }

    @Override
    public boolean trackPlayer(CytosisPlayer player) {
        try {
            // only refresh what a join changes, the rest of the record must survive
            long now = Instant.now().toEpochMilli();
            db().updateDocument(player.getUuid(), PLAYERS, Updates.combine(
                set("uuid", player.getUuid().toString()),
                set("username", player.getTrueUsername()),
                set("last_seen", now),
                setOnInsert("rank", player.getTrueRank().name()),
                setOnInsert("amber", 0),
                setOnInsert("first_join", now)
            ));
        } catch (Exception e) {
            Logger.error("Error creating player record: ", e);
            return false;
        }
        return true;
    }

    @Override
    public List<PlayerEntry> loadPlayers() {
        List<Document> docs = db().getCollection(PLAYERS)
            .aggregate(List.of(
                Aggregates.lookup(BANNED, "_id", "_id", "banData"),
                Aggregates.unwind("$banData",
                    new UnwindOptions().preserveNullAndEmptyArrays(true)),

                Aggregates.lookup(MUTED, "_id", "_id", "muteData"),
                Aggregates.unwind("$muteData",
                    new UnwindOptions().preserveNullAndEmptyArrays(true)),

                Aggregates.addFields(new Field<>("data", "$$ROOT"))
            ))
            .into(new ArrayList<>());

        docs.forEach(Database::dropIncompletePunishments);
        return docs.stream().map(
            document -> PlayerEntry.CODEC.decode(Transcoder.JSON, JsonParser.parseString(document.toJson()))
                .orElseThrow()).toList();
    }

    @Override
    public PlayerEntry loadPlayer(UUID uuid) {
        PlayerEntry e = db().getCollection(PLAYERS)
            .aggregate(List.of(
                Aggregates.match(eq("_id", uuid)),

                Aggregates.lookup(BANNED, "_id", "_id", "banData"),
                Aggregates.unwind("$banData",
                    new UnwindOptions().preserveNullAndEmptyArrays(true)),

                Aggregates.lookup(MUTED, "_id", "_id", "muteData"),
                Aggregates.unwind("$muteData",
                    new UnwindOptions().preserveNullAndEmptyArrays(true)),

                Aggregates.addFields(new Field<>("data", "$$ROOT"))
            ))
            .map(Database::dropIncompletePunishments)
            .map(document ->
                PlayerEntry.CODEC.decode(
                    Transcoder.JSON,
                    JsonParser.parseString(document.toJson())
                ).orElseThrow()
            ).first();

        if (e == null) throw new NoSuchElementException("Player does not have a record!");
        return e;
    }


    @Override
    public PreferenceData loadPlayerPreferences(UUID player) {
        PreferenceData d = db().getDocument(player, PREFERENCES, PreferenceData.CODEC);
        if (d == null) return new PreferenceData(new ArrayList<>());
        return d;
    }

    @Override
    public Set<UUID> loadFriends(UUID player) {
        PlayerFriends d = db().getDocument(player, FRIENDS, PlayerFriends.CODEC);
        if (d == null) return new HashSet<>();
        return d.friends();
    }

    @Override
    public boolean addFriend(UUID player, UUID friend) {
        try {
            db().updateDocument(player, FRIENDS, Updates.addToSet("friends", friend.toString()));
        } catch (Exception e) {
            Logger.error("Failed to save friends: ", e);
            return false;
        }
        return true;
    }

    @Override
    public boolean removeFriend(UUID player, UUID friend) {
        try {
            db().updateDocument(player, FRIENDS, Updates.pull("friends", friend.toString()));
        } catch (Exception e) {
            Logger.error("Failed to save friends: ", e);
            return false;
        }
        return true;
    }

    @Override
    public boolean updatePreferences(UUID player, PreferenceData data) {
        try {
            db().setDocumentJson(player, PREFERENCES, data.serialize());
        } catch (Exception e) {
            Logger.error("Failed to save preferences: ", e);
            return false;
        }
        return true;
    }

    @Override
    public boolean logJoin(UUID uuid, SocketAddress ip) {
        try {
            db().setDocumentJson(UUID.randomUUID(), JOIN_LOG, new PlayerJoin(uuid, ip).toJson());
        } catch (Exception e) {
            Logger.error("Failed to log player join: ", e);
            return false;
        }
        return true;
    }

    @Override
    public boolean logSnoop(Snoop snoop) {
        try {
            db().setDocumentJson(UUID.randomUUID(), SNOOP_LOG, snoop.toJson());
        } catch (Exception e) {
            // Logger#error sends a snoop itself, which would end up right back here
            Logger.LOGGER.error("Failed to log snoop: ", e);
            return false;
        }
        return true;
    }

    @Override
    public boolean logChatMessage(ChatMessage message) {
        try {
            db().setDocumentJson(UUID.randomUUID(), CHAT_LOG, message.toJson());
        } catch (Exception e) {
            Logger.error("Failed to chat message: ", e);
            return false;
        }
        return true;
    }

    @Override
    public boolean logReport(Report<?> report) {
        try {
            db().setDocumentJson(report.uuid(), REPORT_LOG,
                Cytosis.get(ReportManager.class).getCodec().toJson(report));
        } catch (Exception e) {
            Logger.error("Failed to log report: ", e);
            return false;
        }
        return true;
    }
}
