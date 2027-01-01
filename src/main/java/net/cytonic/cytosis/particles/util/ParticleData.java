package net.cytonic.cytosis.particles.util;

import java.util.Objects;

import lombok.AccessLevel;
import lombok.Getter;
import net.kyori.adventure.text.format.TextColor;
import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.network.NetworkBuffer;
import net.minestom.server.network.NetworkBufferTemplate;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.network.packet.server.play.ParticlePacket.Randomization;
import net.minestom.server.particle.Particle;
import org.jetbrains.annotations.NotNull;

@Getter(AccessLevel.PRIVATE)
public class ParticleData {

    public static final NetworkBuffer.Type<ParticleData> NETWORK_TYPE = NetworkBufferTemplate.template(
        Particle.NETWORK_TYPE, ParticleData::getParticle,
        NetworkBuffer.BOOLEAN, ParticleData::isOverrideLimiter,
        NetworkBuffer.BOOLEAN, ParticleData::isLongDistance,
        NetworkBuffer.POS.transform(pos -> pos, Point::asPos), ParticleData::getOffset,
        NetworkBuffer.FLOAT, ParticleData::getMaxSpeedX,
        NetworkBuffer.FLOAT, ParticleData::getMaxSpeedY,
        NetworkBuffer.FLOAT, ParticleData::getMaxSpeedZ,
        NetworkBuffer.VAR_INT, ParticleData::getParticleCount,
        ParticleData::new
    );

    Particle particle;
    boolean overrideLimiter;
    boolean longDistance;
    Point offset;
    float maxSpeedX;
    float maxSpeedY;
    float maxSpeedZ;
    int particleCount;

    private ParticleData(@NotNull Particle particle, boolean overrideLimiter, boolean longDistance, Point offset,
        float maxSpeedx, float maxSpeedy, float maxSpeedz, int particleCount) {
        this.particle = particle;
        this.overrideLimiter = overrideLimiter;
        this.longDistance = longDistance;
        this.offset = offset;
        this.maxSpeedX = maxSpeedx;
        this.maxSpeedY = maxSpeedy;
        this.maxSpeedZ = maxSpeedz;
        this.particleCount = particleCount;
    }

    public static ParticleData fromPacket(ParticlePacket p) {
        return new ParticleData(p.particle(), p.overrideLimiter(), p.longDistance(),
            new Pos(p.offsetX(), p.offsetY(), p.offsetZ()), p.maxSpeedX(), p.maxSpeedY(), p.maxSpeedZ(),
            p.particleCount());
    }

    public static ParticleData simple(Particle p) {
        return simple(p, 1);
    }

    public static ParticleData simple(Particle p, int particleCount) {
        return of(p, false, false, Pos.ZERO, 0, 0, 0, particleCount);
    }

    public static ParticleData of(Particle p, boolean overrideLimiter, boolean longDistance, Point offset,
        float maxSpeedx, float maxSpeedy, float maxSpeedz, int particleCount) {
        return new ParticleData(p, overrideLimiter, longDistance, offset, maxSpeedx, maxSpeedy, maxSpeedz,
            particleCount);
    }

    public static ParticleData of(Particle p, Point offset, float maxSpeedx, float maxSpeedy, float maxSpeedz,
        int particleCount) {
        return of(p, false, false, offset, maxSpeedx, maxSpeedy, maxSpeedz, particleCount);
    }

    public static ParticleData dust(String hexColor) {
        return dust(hexColor, 1);
    }

    public static ParticleData dust(String hexColor, float scale) {
        return dust(hexColor, scale, 1);
    }

    public static ParticleData dust(String hexColor, float scale, int particleCount) {
        Particle p = Particle.DUST.withProperties(Objects.requireNonNull(TextColor.fromHexString(hexColor)), scale);
        return new ParticleData(p, false, false, Pos.ZERO, 0, 0, 0, particleCount);
    }

    public ParticlePacket getPacket(Point pos) {
        return new ParticlePacket(particle, overrideLimiter, longDistance, pos.x(), pos.y(), pos.z(),
            (float) offset.x(), (float) offset.y(), (float) offset.z(), maxSpeedX, maxSpeedY, maxSpeedZ,
            particleCount, Randomization.DEFAULT);
    }
}
