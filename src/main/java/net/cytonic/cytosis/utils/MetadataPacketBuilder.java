package net.cytonic.cytosis.utils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.kyori.adventure.text.Component;
import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.EntityPose;
import net.minestom.server.entity.Metadata;
import net.minestom.server.entity.MetadataDef;
import net.minestom.server.entity.MetadataDef.Entry.BitMask;
import net.minestom.server.entity.metadata.animal.ArmadilloMeta;
import net.minestom.server.entity.metadata.animal.ChickenVariant;
import net.minestom.server.entity.metadata.animal.CowVariant;
import net.minestom.server.entity.metadata.animal.FrogVariant;
import net.minestom.server.entity.metadata.animal.PigVariant;
import net.minestom.server.entity.metadata.animal.SnifferMeta;
import net.minestom.server.entity.metadata.animal.tameable.CatVariant;
import net.minestom.server.entity.metadata.animal.tameable.WolfSoundVariant;
import net.minestom.server.entity.metadata.animal.tameable.WolfVariant;
import net.minestom.server.entity.metadata.other.PaintingVariant;
import net.minestom.server.entity.metadata.villager.VillagerMeta;
import net.minestom.server.instance.block.Block;
import net.minestom.server.item.ItemStack;
import net.minestom.server.network.packet.server.play.EntityMetaDataPacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.registry.RegistryKey;
import net.minestom.server.utils.Direction;
import org.jetbrains.annotations.NotNull;

@SuppressWarnings({"unchecked", "unused"})
public class MetadataPacketBuilder {

    private final int entityID;
    private final Map<Integer, Metadata.Entry<?>> entries;

    private MetadataPacketBuilder(EntityMetaDataPacket packet) {
        this.entityID = packet.entityId();
        this.entries = new HashMap<>(packet.entries());
    }

    @SuppressWarnings("unused")
    private MetadataPacketBuilder() throws UnsupportedOperationException {
        throw new UnsupportedOperationException();
    }

    public static MetadataPacketBuilder empty(int entityID) {
        return new MetadataPacketBuilder(new EntityMetaDataPacket(entityID, new HashMap<>()));
    }

    public static MetadataPacketBuilder builder(EntityMetaDataPacket packet) {
        return new MetadataPacketBuilder(packet);
    }

    public boolean isOnFire() {
        return getBitmask(MetadataDef.IS_ON_FIRE);
    }

    public MetadataPacketBuilder setOnFire(boolean enable) {
        return setBitmask(enable, MetadataDef.IS_ON_FIRE);
    }

    private MetadataPacketBuilder setBitmask(boolean enable, MetadataDef.Entry<Boolean> flag) {
        BitMask bitMask = (BitMask) flag;
        Metadata.Entry<@NotNull Byte> entry = (Metadata.Entry<@NotNull Byte>) entries.get(flag.index());
        byte flags = entry == null ? 0 : entry.value();
        if (enable != flag.defaultValue()) {
            flags |= bitMask.bitMask();
        } else if (entry != null) {
            flags &= (byte) ~bitMask.bitMask();
        } else {
            return this;
        }
        return setByte(flag.index(), flags);
    }

    public MetadataPacketBuilder setByte(int index, byte value) {
        entries.put(index, Metadata.Byte(value));
        return this;
    }

    private boolean getBitmask(MetadataDef.Entry<Boolean> flag) {
        BitMask bitMask = (BitMask) flag;
        Metadata.Entry<@NotNull Byte> entry = (Metadata.Entry<@NotNull Byte>) entries.get(flag.index());
        if (entry == null) {
            return flag.defaultValue();
        }

        boolean bitSet = (entry.value() & bitMask.bitMask()) != 0;
        return bitMask.defaultValue() ? !bitSet : bitSet;
    }

    public boolean isSneaking() {
        return getBitmask(MetadataDef.IS_CROUCHING);
    }

    public MetadataPacketBuilder setSneaking(boolean enable) {
        return setBitmask(enable, MetadataDef.IS_CROUCHING);
    }

    public boolean isSprinting() {
        return getBitmask(MetadataDef.IS_SPRINTING);
    }

    public MetadataPacketBuilder setSprinting(boolean enable) {
        return setBitmask(enable, MetadataDef.IS_SPRINTING);
    }

    public boolean isSwimming() {
        return getBitmask(MetadataDef.IS_SWIMMING);
    }

    public MetadataPacketBuilder setSwimming(boolean enable) {
        return setBitmask(enable, MetadataDef.IS_SWIMMING);
    }

    public boolean isInvisible() {
        return getBitmask(MetadataDef.IS_INVISIBLE);
    }

    public MetadataPacketBuilder setInvisible(boolean enable) {
        return setBitmask(enable, MetadataDef.IS_INVISIBLE);
    }

    public boolean isGlowing() {
        return getBitmask(MetadataDef.HAS_GLOWING_EFFECT);
    }

    public MetadataPacketBuilder setGlowing(boolean enable) {
        return setBitmask(enable, MetadataDef.HAS_GLOWING_EFFECT);
    }

    public boolean isFlyingWithElytra() {
        return getBitmask(MetadataDef.IS_FLYING_WITH_ELYTRA);
    }

    public MetadataPacketBuilder setFlyingWithElytra(boolean enable) {
        return setBitmask(enable, MetadataDef.IS_FLYING_WITH_ELYTRA);
    }

    public MetadataPacketBuilder setVarInt(int index, int value) {
        entries.put(index, Metadata.VarInt(value));
        return this;
    }

    public MetadataPacketBuilder setVarLong(int index, long value) {
        entries.put(index, Metadata.VarLong(value));
        return this;
    }

    public MetadataPacketBuilder setFloat(int index, float value) {
        entries.put(index, Metadata.Float(value));
        return this;
    }

    public MetadataPacketBuilder setString(int index, String value) {
        entries.put(index, Metadata.String(value));
        return this;
    }

    public MetadataPacketBuilder setTextComponent(int index, Component value) {
        entries.put(index, Metadata.Component(value));
        return this;
    }

    public MetadataPacketBuilder setOptionalTextComponent(int index, Component value) {
        entries.put(index, Metadata.OptComponent(value));
        return this;
    }

    /**
     * This is also known as an ItemStack!
     */
    public MetadataPacketBuilder setSlot(int index, ItemStack value) {
        entries.put(index, Metadata.ItemStack(value));
        return this;
    }

    public MetadataPacketBuilder setBoolean(int index, boolean value) {
        entries.put(index, Metadata.Boolean(value));
        return this;
    }

    public MetadataPacketBuilder setRotation(int index, Point value) {
        entries.put(index, Metadata.Rotation(value));
        return this;
    }

    /**
     * Also known as a Block Position!
     */
    public MetadataPacketBuilder setPosition(int index, Point value) {
        entries.put(index, Metadata.BlockPosition(value));
        return this;
    }

    /**
     * Also known as an Optional Block Position!
     */
    public MetadataPacketBuilder setOptionalPosition(int index, Point value) {
        entries.put(index, Metadata.OptBlockPosition(value));
        return this;
    }

    public MetadataPacketBuilder setDirection(int index, Direction value) {
        entries.put(index, Metadata.Direction(value));
        return this;
    }

    /**
     * Also known as an Optional UUID!
     */
    public MetadataPacketBuilder setOptionalLivingEntityReference(int index, UUID value) {
        entries.put(index, Metadata.OptUUID(value));
        return this;
    }

    public MetadataPacketBuilder setBlockState(int index, Block value) {
        entries.put(index, Metadata.BlockState(value));
        return this;
    }

    /**
     * @param value The value of the state in the block state registry!
     */
    public MetadataPacketBuilder setOptionalBlockState(int index, Block value) {
        entries.put(index, Metadata.OptBlockState(value));
        return this;
    }

    public MetadataPacketBuilder setParticle(int index, Particle value) {
        entries.put(index, Metadata.Particle(value));
        return this;
    }

    public MetadataPacketBuilder setParticles(int index, Particle... value) {
        entries.put(index, Metadata.ParticleList(Utils.list(value)));
        return this;
    }

    public MetadataPacketBuilder setParticles(int index, List<Particle> value) {
        entries.put(index, Metadata.ParticleList(value));
        return this;
    }

    public MetadataPacketBuilder setVillagerData(int index, VillagerMeta.VillagerData value) {
        entries.put(index, Metadata.VillagerData(value));
        return this;
    }

    public MetadataPacketBuilder setOptionalVarInt(int index, int value) {
        entries.put(index, Metadata.OptVarInt(value));
        return this;
    }

    public MetadataPacketBuilder setPose(int index, EntityPose value) {
        entries.put(index, Metadata.Pose(value));
        return this;
    }

    public MetadataPacketBuilder setCatVariant(int index, RegistryKey<@NotNull CatVariant> value) {
        entries.put(index, Metadata.CatVariant(value));
        return this;
    }

    public MetadataPacketBuilder setCowVariant(int index, RegistryKey<@NotNull CowVariant> value) {
        entries.put(index, Metadata.CowVariant(value));
        return this;
    }

    public MetadataPacketBuilder setWolfVariant(int index, RegistryKey<@NotNull WolfVariant> value) {
        entries.put(index, Metadata.WolfVariant(value));
        return this;
    }

    public MetadataPacketBuilder setWolfSoundVariant(int index, RegistryKey<@NotNull WolfSoundVariant> value) {
        entries.put(index, Metadata.WolfSoundVariant(value));
        return this;
    }

    public MetadataPacketBuilder setFrogVariant(int index, RegistryKey<@NotNull FrogVariant> value) {
        entries.put(index, Metadata.FrogVariant(value));
        return this;
    }

    public MetadataPacketBuilder setPigVariant(int index, RegistryKey<@NotNull PigVariant> value) {
        entries.put(index, Metadata.PigVariant(value));
        return this;
    }

    public MetadataPacketBuilder setChickenVariant(int index, RegistryKey<@NotNull ChickenVariant> value) {
        entries.put(index, Metadata.ChickenVariant(value));
        return this;
    }

    public MetadataPacketBuilder setPaintingVariant(int index, RegistryKey<@NotNull PaintingVariant> value) {
        entries.put(index, Metadata.PaintingVariant(value));
        return this;
    }

    public MetadataPacketBuilder setSnifferState(int index, SnifferMeta.State value) {
        entries.put(index, Metadata.SnifferState(value));
        return this;
    }

    public MetadataPacketBuilder setArmadilloState(int index, ArmadilloMeta.State value) {
        entries.put(index, Metadata.ArmadilloState(value));
        return this;
    }

    /**
     * Used for things like Scale and Translation for display entities
     */
    public MetadataPacketBuilder setVector3(int index, Vec value) {
        entries.put(index, Metadata.Vector3(value));
        return this;
    }

    /**
     * Used for things like Scale for display entities
     *
     * @throws IllegalArgumentException if {@code value.length} doesn't equal 4
     */
    public MetadataPacketBuilder setQuaternion(int index, float[] value) {
        if (value.length != 4) {
            throw new IllegalArgumentException();
        }
        entries.put(index, Metadata.Quaternion(value));
        return this;
    }

    public EntityMetaDataPacket build() {
        return new EntityMetaDataPacket(entityID, entries);
    }
}
