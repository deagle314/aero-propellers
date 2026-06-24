package jp.aeroprops.content.propellers;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

/**
 * プロペラアセンブリの構造情報スナップショット（Phase 6A）。
 *
 * <p>アセンブリの不変情報と将来拡張用の可変情報を保持する。
 * NBT 保存・読込機能を自身に持つ（{@link #save(CompoundTag)} / {@link #load(CompoundTag)}）。
 *
 * <h2>構成要素</h2>
 * <ul>
 *   <li><b>不変情報</b>: spec, center, blades, diameter, gridSize</li>
 *   <li><b>将来拡張領域</b>: damage, pitch, health, inertia（現在は未使用だが保存領域を確保）</li>
 * </ul>
 *
 * <h2>永続性保証</h2>
 * <p>以下のすべての状況で AssemblyId が変化しない:
 * <ul>
 *   <li>ワールド再起動</li>
 *   <li>chunk unload / 再読込</li>
 *   <li>/reload</li>
 *   <li>BlockEntity 再生成</li>
 * </ul>
 *
 * <p>これは本クラスが不変な構造情報のみを保持し、AssemblyId は
 * {@link AssemblyId#read(CompoundTag, String)} / {@link AssemblyId#write(CompoundTag, String)}
 * で単純な UUID として保存・読込されるため。
 *
 * <h2>将来拡張</h2>
 * <p>以下のフィールドは Phase 6A では未使用だが、NBT 保存領域を確保済み:
 * <ul>
 *   <li>{@code damage} - プロペラ損傷度（Phase 7+）</li>
 *   <li>{@code pitch} - 可変ピッチ角度（Phase 7+）</li>
 *   <li>{@code health} - プロペラ耐久値（Phase 7+）</li>
 *   <li>{@code inertia} - カスタム慣性モーメント（Phase 7+）</li>
 * </ul>
 */
public final class AssemblyInfo {

    // ======================================================================
    // 不変構造情報
    // ======================================================================

    /** プロペラ仕様。 */
    private final PropellerSpec spec;

    /** MASTER ブロック位置。 */
    private final BlockPos center;

    /** ブレード位置リスト（Phase 6A では空）。 */
    private final List<BlockPos> blades;

    /** 実効直径 [m]。 */
    private final double diameter;

    /** マルチブロック構成（1=単一、2=2x2、3=3x3）。 */
    private final int gridSize;

    // ======================================================================
    // 将来拡張領域（現在は未使用、NBT 保存領域のみ確保）
    // ======================================================================

    /** プロペラ損傷度（0.0 = 無傷、1.0 = 完全破損）。現在は 0.0 固定。 */
    private final double damage;

    /** 可変ピッチ角度 [deg]（0 = 定格、正 = 増ピッチ、負 = 減ピッチ）。現在は 0.0 固定。 */
    private final double pitch;

    /** プロペラ耐久値 [0..1]。現在は 1.0 固定。 */
    private final double health;

    /** カスタム慣性モーメント倍率。現在は spec.size().inertiaMultiplier() に従う（-1.0 = 自動）。 */
    private final double inertia;

    // ======================================================================
    // コンストラクタ
    // ======================================================================

    private AssemblyInfo(final PropellerSpec spec,
                         final BlockPos center,
                         final List<BlockPos> blades,
                         final double diameter,
                         final int gridSize,
                         final double damage,
                         final double pitch,
                         final double health,
                         final double inertia) {
        this.spec = spec;
        this.center = center;
        this.blades = List.copyOf(blades);
        this.diameter = diameter;
        this.gridSize = gridSize;
        this.damage = damage;
        this.pitch = pitch;
        this.health = health;
        this.inertia = inertia;
    }

    // ======================================================================
    // ファクトリメソッド
    // ======================================================================

    /**
     * 単一ブロック構成の AssemblyInfo を生成する。
     *
     * @param spec   プロペラ仕様
     * @param center MASTER ブロック位置
     * @return 単一ブロック AssemblyInfo
     */
    public static AssemblyInfo singleBlock(final PropellerSpec spec, final BlockPos center) {
        return new AssemblyInfo(
                spec, center, List.of(),
                spec.size().diameterMeters(),
                1,             // gridSize
                0.0,           // damage（将来用、現在 0）
                0.0,           // pitch（将来用、現在 0）
                1.0,           // health（将来用、現在満タン）
                -1.0           // inertia（将来用、-1.0 = 自動）
        );
    }

    /**
     * マルチブロック構成の AssemblyInfo を生成する（Phase 6B 以降用）。
     */
    public static AssemblyInfo multiBlock(final PropellerSpec spec,
                                          final BlockPos center,
                                          final List<BlockPos> blades,
                                          final double diameter,
                                          final int gridSize) {
        if (gridSize < 1) {
            throw new IllegalArgumentException("gridSize は 1 以上である必要があります: " + gridSize);
        }
        return new AssemblyInfo(
                spec, center, blades,
                diameter, gridSize,
                0.0, 0.0, 1.0, -1.0
        );
    }

    // ======================================================================
    // NBT 保存・読込
    // ======================================================================

    /** NBT キー: 仕様ID。 */
    private static final String KEY_SPEC = "Spec";
    /** NBT キー: 中心位置。 */
    private static final String KEY_CENTER = "Center";
    /** NBT キー: ブレード位置リスト。 */
    private static final String KEY_BLADES = "Blades";
    /** NBT キー: 直径。 */
    private static final String KEY_DIAMETER = "Diameter";
    /** NBT キー: グリッドサイズ。 */
    private static final String KEY_GRID_SIZE = "GridSize";
    /** NBT キー: 損傷度（将来用）。 */
    private static final String KEY_DAMAGE = "Damage";
    /** NBT キー: ピッチ角度（将来用）。 */
    private static final String KEY_PITCH = "Pitch";
    /** NBT キー: 耐久値（将来用）。 */
    private static final String KEY_HEALTH = "Health";
    /** NBT キー: 慣性モーメント（将来用）。 */
    private static final String KEY_INERTIA = "Inertia";

    /**
     * 自身を NBT に保存する。
     *
     * @param compound 保存先 NBT（null 不可）
     */
    public void save(final CompoundTag compound) {
        if (compound == null) {
            return;
        }
        compound.putString(KEY_SPEC, spec.serialId());
        compound.put(KEY_CENTER, NbtUtils.writeBlockPos(center));
        compound.putDouble(KEY_DIAMETER, diameter);
        compound.putInt(KEY_GRID_SIZE, gridSize);

        // 将来拡張領域（現在は固定値だが保存）
        compound.putDouble(KEY_DAMAGE, damage);
        compound.putDouble(KEY_PITCH, pitch);
        compound.putDouble(KEY_HEALTH, health);
        compound.putDouble(KEY_INERTIA, inertia);

        // ブレード位置リスト（Phase 6A では空）
        if (!blades.isEmpty()) {
            final ListTag bladesList = new ListTag();
            for (final BlockPos blade : blades) {
                bladesList.add(NbtUtils.writeBlockPos(blade));
            }
            compound.put(KEY_BLADES, bladesList);
        }
    }

    /**
     * NBT から AssemblyInfo を読み込む。
     *
     * @param compound 読込元 NBT
     * @return 復元された AssemblyInfo。情報が不正な場合は {@code null}。
     */
    public static AssemblyInfo load(final CompoundTag compound) {
        if (compound == null || compound.isEmpty()) {
            return null;
        }

        // 仕様復元
        final String specId = compound.getString(KEY_SPEC);
        final PropellerSpec spec = resolveSpec(specId);
        if (spec == null) {
            return null;
        }

        // 中心位置復元
        final BlockPos center = NbtUtils.readBlockPos(compound, KEY_CENTER).orElse(null);
        if (center == null) {
            return null;
        }

        final double diameter = compound.getDouble(KEY_DIAMETER);
        final int gridSize = compound.getInt(KEY_GRID_SIZE);

        // Phase 6B では gridSize = 1 または 2 を許可
        if (gridSize != 1 && gridSize != 2) {
            return null;
        }

        // 将来拡張領域（デフォルト付きで読込）
        final double damage = compound.contains(KEY_DAMAGE) ? compound.getDouble(KEY_DAMAGE) : 0.0;
        final double pitch = compound.contains(KEY_PITCH) ? compound.getDouble(KEY_PITCH) : 0.0;
        final double health = compound.contains(KEY_HEALTH) ? compound.getDouble(KEY_HEALTH) : 1.0;
        final double inertia = compound.contains(KEY_INERTIA) ? compound.getDouble(KEY_INERTIA) : -1.0;

        // ブレード位置リスト（Phase 6A では空）
        final List<BlockPos> blades = new ArrayList<>();
        if (compound.contains(KEY_BLADES, Tag.TAG_LIST)) {
            final ListTag bladesList = compound.getList(KEY_BLADES, Tag.TAG_COMPOUND);
            for (int i = 0; i < bladesList.size(); i++) {
                final BlockPos blade = NbtUtils.readBlockPos(bladesList.getCompound(i), "").orElse(null);
                if (blade != null) {
                    blades.add(blade);
                }
            }
        }

        return new AssemblyInfo(spec, center, blades, diameter, gridSize, damage, pitch, health, inertia);
    }

    /**
     * 仕様ID文字列（例: "small_wood"）から PropellerSpec を復元する。
     */
    private static PropellerSpec resolveSpec(final String specId) {
        if (specId == null || specId.isEmpty()) {
            return null;
        }
        final String[] parts = specId.split("_", 2);
        if (parts.length != 2) {
            return null;
        }
        try {
            final PropellerSize size = PropellerSize.valueOf(parts[0].toUpperCase());
            final PropellerMaterial material = PropellerMaterial.valueOf(parts[1].toUpperCase());
            return new PropellerSpec(size, material);
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }

    // ======================================================================
    // プロパティアクセサ
    // ======================================================================

    /** @return プロペラ仕様 */
    public PropellerSpec spec() { return spec; }

    /** @return MASTER ブロック位置 */
    public BlockPos center() { return center; }

    /** @return ブレード位置リスト（Phase 6A では空） */
    public List<BlockPos> blades() { return blades; }

    /** @return 実効直径 [m] */
    public double diameter() { return diameter; }

    /** @return マルチブロック構成（1=単一、2=2x2、3=3x3） */
    public int gridSize() { return gridSize; }

    /** @return プロペラ損傷度 [0..1]（将来用、現在 0.0） */
    public double damage() { return damage; }

    /** @return 可変ピッチ角度 [deg]（将来用、現在 0.0） */
    public double pitch() { return pitch; }

    /** @return プロペラ耐久値 [0..1]（将来用、現在 1.0） */
    public double health() { return health; }

    /** @return カスタム慣性モーメント倍率（将来用、-1.0 = 自動） */
    public double inertia() { return inertia; }

    /** @return マルチブロック構成かどうか（gridSize > 1） */
    public boolean isMultiBlock() { return gridSize > 1; }

    /** @return ブロック総数（MASTER + DUMMY 群） */
    public int totalBlockCount() { return 1 + blades.size(); }

    // ======================================================================
    // 将来拡張用ビルダー（Phase 7+ で使用）
    // ======================================================================

    /**
     * 損傷度を変更した新しい AssemblyInfo を返す（Phase 7+ 用）。
     *
     * @param newDamage 新しい損傷度
     * @return 更新された AssemblyInfo
     */
    public AssemblyInfo withDamage(final double newDamage) {
        return new AssemblyInfo(spec, center, blades, diameter, gridSize,
                newDamage, pitch, health, inertia);
    }

    /**
     * ピッチ角度を変更した新しい AssemblyInfo を返す（Phase 7+ 用）。
     */
    public AssemblyInfo withPitch(final double newPitch) {
        return new AssemblyInfo(spec, center, blades, diameter, gridSize,
                damage, newPitch, health, inertia);
    }

    /**
     * 耐久値を変更した新しい AssemblyInfo を返す（Phase 7+ 用）。
     */
    public AssemblyInfo withHealth(final double newHealth) {
        return new AssemblyInfo(spec, center, blades, diameter, gridSize,
                damage, pitch, newHealth, inertia);
    }

    /**
     * 慣性モーメントを変更した新しい AssemblyInfo を返す（Phase 7+ 用）。
     */
    public AssemblyInfo withInertia(final double newInertia) {
        return new AssemblyInfo(spec, center, blades, diameter, gridSize,
                damage, pitch, health, newInertia);
    }
}
