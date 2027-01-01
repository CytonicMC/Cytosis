package net.cytonic.cytosis.data.objects;

import java.time.Instant;
import java.util.UUID;

import net.minestom.server.codec.Codec;
import net.minestom.server.codec.StructCodec;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.utils.Utils;

/**
 * A Record that contains information about a player's punishment
 *
 * @param reason   The reason they were banned
 * @param expiry   The Instant when they will be unbanned
 * @param active If the player is banned
 */
public record PunishmentData(String id, @Nullable String reason, @Nullable Instant expiry, @Nullable UUID issuer,
                             @Nullable UUID revoker, boolean active, boolean revoked, String revocationReason) {

    public static final Codec<PunishmentData> CODEC = StructCodec.struct(
        "id", Codec.STRING, PunishmentData::id,
        "reason", Codec.STRING.optional(), PunishmentData::reason,
        "expiry", Utils.INSTANT_MILLIS.optional(), PunishmentData::expiry,
        "issuer", Codec.UUID_STRING.optional(), PunishmentData::issuer,
        "revoker", Codec.UUID_STRING.optional(), PunishmentData::revoker,
        "active", Codec.BOOLEAN, PunishmentData::active,
        "revoked", Codec.BOOLEAN, PunishmentData::revoked,
        "revocation_reason", Codec.STRING.optional(), PunishmentData::revocationReason,
        PunishmentData::new
    );

    public PunishmentData(String id, @Nullable String reason, UUID issuer, @Nullable Instant expiry) {
        this(id, reason, expiry, issuer, null, true, false, null);
    }

    public PunishmentData(String id, @Nullable String reason, @Nullable Instant expiry, boolean active) {
        this(id, reason, expiry, null, null, active, false, null);
    }

    public PunishmentData(String id, @Nullable String reason, @Nullable Instant expiry) {
        this(id, reason, expiry, null, null, true, false, null);
    }

    /**
     * @return if this punishment is active, and either permanent or not expired yet
     */
    public boolean isInEffect() {
        return active && (expiry == null || expiry.isAfter(Instant.now()));
    }
}
