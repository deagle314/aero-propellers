package jp.aeroprops.content.propellers;

import java.util.UUID;

import net.minecraft.nbt.CompoundTag;

/**
 * アセンブリ識別子（Phase 6A）。
 *
 * <p>各プロペラアセンブリに割り当てられる一意の UUID。
 * MASTER BlockEntity の NBT に保存され、chunk 再読込後に同一アセンブリを再構築するために使用される。
 *
 * <p>Phase 6A では単一ブロック構成でも AssemblyId を導入し、
 * 将来のマルチブロック化（Phase 6B 以降）で DUMMY ブロックも同じ AssemblyId を共有する前提を整備する。
 *
 * <p>不変オブジェクト。等価性は UUID で判定。
 */
public final class AssemblyId {

    /** 内部 UUID。 */
    private final UUID uuid;

    private AssemblyId(final UUID uuid) {
        if (uuid == null) {
            throw new IllegalArgumentException("UUID は null にできません");
        }
        this.uuid = uuid;
    }

    /**
     * 新しいランダム AssemblyId を生成する。
     *
     * @return 新規 AssemblyId
     */
    public static AssemblyId generate() {
        return new AssemblyId(UUID.randomUUID());
    }

    /**
     * 既存の UUID から AssemblyId を構築する。
     *
     * @param uuid 既存 UUID（null 不可）
     * @return AssemblyId
     */
    public static AssemblyId of(final UUID uuid) {
        return new AssemblyId(uuid);
    }

    /**
     * NBT から AssemblyId を読み込む。
     *
     * @param compound NBT（null 不可）
     * @param key      格納キー
     * @return AssemblyId。キーが存在しない場合は {@code null}。
     */
    public static AssemblyId read(final CompoundTag compound, final String key) {
        if (compound == null || !compound.hasUUID(key)) {
            return null;
        }
        return new AssemblyId(compound.getUUID(key));
    }

    /**
     * NBT に AssemblyId を書き込む。
     *
     * @param compound NBT（null 不可）
     * @param key      格納キー
     */
    public void write(final CompoundTag compound, final String key) {
        if (compound == null) {
            return;
        }
        compound.putUUID(key, this.uuid);
    }

    /**
     * @return 内部 UUID
     */
    public UUID uuid() {
        return uuid;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof final AssemblyId other)) return false;
        return this.uuid.equals(other.uuid);
    }

    @Override
    public int hashCode() {
        return uuid.hashCode();
    }

    @Override
    public String toString() {
        return "AssemblyId{" + uuid + "}";
    }
}
