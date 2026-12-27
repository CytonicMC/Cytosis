package net.cytonic.cytosis.server.session;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

import dev.minestomunited.entrypoint.session.PlayerSession;
import dev.minestomunited.entrypoint.session.SessionService;
import net.minestom.server.entity.PlayerSkin;
import org.jetbrains.annotations.Blocking;
import org.jetbrains.annotations.Nullable;

import net.cytonic.cytosis.Cytosis;
import net.cytonic.cytosis.data.RedisDatabase;

public class SessionServiceImpl implements SessionService {

    public static final String HASH = "player-session";

    @Blocking
    @Override
    public PlayerSession createSession(UUID uuid, String username, @Nullable PlayerSkin playerSkin, String ip,
        @Nullable String proxy, String version) {
        net.cytonic.cytosis.data.objects.PlayerSession ps = new net.cytonic.cytosis.data.objects.PlayerSession(
            uuid, username, playerSkin, Instant.now(), ip, proxy, Cytosis.CONTEXT.SERVER_ID, version
        );
        Cytosis.get(RedisDatabase.class).addToHash(HASH, uuid.toString(), ps.toJson());

        return ps;
    }

    @Blocking
    @Override
    public void deleteSession(UUID uuid) {
        Cytosis.get(RedisDatabase.class).removeFromHash(HASH, uuid.toString());
    }

    @Blocking
    @Override
    public Collection<net.cytonic.cytosis.data.objects.PlayerSession> sync() {
        return Cytosis.get(RedisDatabase.class).getHash(HASH).values().stream()
            .map(net.cytonic.cytosis.data.objects.PlayerSession::fromJson).toList();
    }
}
