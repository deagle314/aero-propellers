package jp.aeroprops.content.propellers;

import java.util.ArrayList;
import java.util.List;

import jp.aeroprops.AeroPropellers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import org.slf4j.Logger;

/**
 * プロペラアセンブリの生成・検証・破棄・再構築を管理する（Phase 6B: 2x2 対応）。
 *
 * <h2>重要制約</h2>
 * <ul>
 *   <li><b>static Map 禁止</b>: ワールド跨ぎキャッシュを持たない</li>
 *   <li><b>Level 依存</b>: すべての操作は {@link Level} インスタンスに対して行う</li>
 *   <li><b>ステートレス</b>: インスタンスフィールド・static フィールドによるキャッシュを持たない</li>
 *   <li><b>再構築は tick から呼ばない</b>: {@code onLoad} / {@code read} / {@code neighborChanged} からのみ</li>
 *   <li><b>許可メソッド</b>: {@code create}, {@code create2x2}, {@code validate}, {@code dispose}, {@code rebuild}, {@code forRegistration}</li>
 * </ul>
 *
 * <p>Sable API・Create KineticNetwork への直接アクセスは一切行わない。
 *
 * <h2>Phase 6B での 2x2 構成</h2>
 * <ul>
 *   <li>MASTER 1 個 + DUMMY 3 個</li>
 *   <li>DUMMY は {@link APPropellerDummyBlock}（通常 Block、BlockEntity なし）</li>
 *   <li>MASTER 破壊時に {@link #dispose} が全 DUMMY を air 化</li>
 *   <li>DUMMY 破壊時は次回 {@code neighborChanged} で MASTER が検知し、assembly を無効化</li>
 * </ul>
 */
public final class PropellerAssemblyManager {

    private static final Logger LOGGER = AeroPropellers.LOGGER;

    /** NBT 保存キー: AssemblyId。 */
    private static final String KEY_ASSEMBLY_ID = "AssemblyId";

    /** NBT 保存キー: AssemblyInfo。 */
    private static final String KEY_ASSEMBLY_INFO = "AssemblyInfo";

    private PropellerAssemblyManager() {
        // インスタンス化禁止（ステートレス・ユーティリティ）
    }

    // ======================================================================
    // 生成
    // ======================================================================

    /**
     * 新規プロペラアセンブリ（単一ブロック構成）を生成する。
     *
     * @param level 対象レベル
     * @param spec  プロペラ仕様
     * @param pos   MASTER ブロック位置
     * @return 生成されたアセンブリ
     */
    public static PropellerAssembly create(final Level level,
                                           final PropellerSpec spec,
                                           final BlockPos pos) {
        final AssemblyId id = AssemblyId.generate();
        final AssemblyInfo info = AssemblyInfo.singleBlock(spec, pos);
        final PropellerAssembly assembly = PropellerAssembly.fromInfo(id, info);

        LOGGER.info("[AeroProps] アセンブリ生成(単一): レベル={} ID={} 仕様={} 位置={}",
                level != null ? level.dimension() : "null",
                id.uuid(),
                spec.serialId(),
                pos);

        return assembly;
    }

    /**
     * 2x2 マルチブロック構成のアセンブリを生成する（Phase 6B）。
     *
     * <p>本メソッドは以下を行う:
     * <ol>
     *   <li>AssemblyId と AssemblyInfo を生成</li>
     *   <li>FACING に基づき DUMMY 位置を計算（{@link AssemblyLayout#grid2x2}）</li>
     *   <li>DUMMY 位置に {@link APPropellerDummyBlock} を設置</li>
     *   <li>AssemblyInfo に DUMMY 位置リストを保存</li>
     * </ol>
     *
     * <p>DUMMY は通常 Block であり、BlockEntity は生成しない。
     * DUMMY 位置の既存ブロックが空気以外の場合は設置をスキップし、警告ログを出す。
     *
     * @param level  対象レベル
     * @param spec   プロペラ仕様
     * @param pos    MASTER ブロック位置
     * @param facing MASTER の FACING
     * @return 生成されたアセンブリ
     */
    public static PropellerAssembly create2x2(final Level level,
                                              final PropellerSpec spec,
                                              final BlockPos pos,
                                              final Direction facing) {
        if (level == null || spec == null || pos == null || facing == null) {
            return null;
        }

        // DUMMY 相対位置を計算
        final List<BlockPos> dummyOffsets = AssemblyLayout.grid2x2(facing);
        final List<BlockPos> dummyPositions = new ArrayList<>(dummyOffsets.size());
        for (final BlockPos offset : dummyOffsets) {
            dummyPositions.add(pos.offset(offset));
        }

        // 直径は gridSize=2 のため spec.size().diameterMeters() × 2 とする
        // （2x2 配置で直径が約2倍になる物理モデル）
        final double diameter = spec.size().diameterMeters() * 2.0;

        // DUMMY ブロックを設置
        // 注意: DUMMY は BlockEntity なしの通常 Block
        for (final BlockPos dummyPos : dummyPositions) {
            final BlockState existingState = level.getBlockState(dummyPos);
            if (!existingState.isAir() && !existingState.canBeReplaced()) {
                LOGGER.warn("[AeroProps] DUMMY 設置スキップ: 位置={} に既存ブロックあり ({})",
                        dummyPos, existingState);
                continue;
            }
            // DUMMY ブロックを設置
            // 注意: DUMMY は BlockEntity なしの通常 Block
            level.setBlock(dummyPos, getDummyBlockState(spec), 3);
        }

        // AssemblyId と AssemblyInfo を生成
        final AssemblyId id = AssemblyId.generate();
        final AssemblyInfo info = AssemblyInfo.multiBlock(spec, pos, dummyPositions, diameter, 2);
        final PropellerAssembly assembly = PropellerAssembly.fromInfo(id, info);

        LOGGER.info("[AeroProps] アセンブリ生成(2x2): レベル={} ID={} 仕様={} 中心={} DUMMY数={} 直径={}m",
                level.dimension(),
                id.uuid(),
                spec.serialId(),
                pos,
                dummyPositions.size(),
                diameter);

        return assembly;
    }

    /**
     * 指定した仕様に対応する DUMMY ブロックの BlockState を取得する。
     * <p>Phase 6B では仕様に関わらず共通の DUMMY ブロックを使用。
     * 将来の Phase 7 で仕様別 DUMMY を追加可能。
     *
     * @param spec プロペラ仕様（Phase 6B では未使用）
     * @return DUMMY ブロックの BlockState
     */
    private static BlockState getDummyBlockState(final PropellerSpec spec) {
        // Phase 6B: 共通 DUMMY ブロックを使用
        // 注: 実際のブロック登録は APBlocks で行うため、ここでは遅延取得
        return jp.aeroprops.index.APBlocks.getDummyBlockState();
    }

    /**
     * ブロック登録時専用のアセンブリを構築する（Level 不要）。
     *
     * <p>このメソッドは {@link jp.aeroprops.index.APBlocks#createPropeller} からのみ呼ばれる。
     * Level が存在しない登録時点では {@link #create} が使えないため、
     * SU impact 計算のみに使用する仮アセンブリを生成する。
     *
     * @param spec プロペラ仕様
     * @return 仮アセンブリ（SU 計算用）
     */
    public static PropellerAssembly forRegistration(final PropellerSpec spec) {
        final AssemblyId id = AssemblyId.generate();
        final AssemblyInfo info = AssemblyInfo.singleBlock(spec, BlockPos.ZERO);
        return PropellerAssembly.fromInfo(id, info);
    }

    // ======================================================================
    // 検証
    // ======================================================================

    /**
     * アセンブリの基本整合性を検証する（Level 不要）。
     *
     * <p>Phase 6B では以下を検証:
     * <ul>
     *   <li>assembly が非 null</li>
     *   <li>AssemblyId が非 null</li>
     *   <li>AssemblyInfo が非 null</li>
     *   <li>spec / center / diameter が有効</li>
     * </ul>
     *
     * @param assembly 検証対象アセンブリ
     * @return 検証OKの場合 true
     */
    public static boolean validate(final PropellerAssembly assembly) {
        if (assembly == null) {
            return false;
        }
        if (assembly.id() == null) {
            return false;
        }
        if (assembly.info() == null) {
            return false;
        }
        if (assembly.spec() == null) {
            return false;
        }
        if (assembly.center() == null) {
            return false;
        }
        if (assembly.diameter() <= 0.0) {
            return false;
        }
        return true;
    }

    /**
     * アセンブリのワールド整合性を検証する（Level 必須）。
     *
     * <p>本メソッドは {@code neighborChanged} からのみ呼ばれる。
     * {@code tick} からは呼ばない。
     *
     * <p>検証内容:
     * <ul>
     *   <li>基本整合性（{@link #validate(PropellerAssembly)}）</li>
     *   <li>MASTER ブロックが存在し、{@link APPropellerBlock} である</li>
     *   <li>gridSize = 2 の場合、全 DUMMY 位置に {@link APPropellerDummyBlock} が存在</li>
     * </ul>
     *
     * <p>DUMMY が 1 つでも欠損している場合、false を返す。
     * この場合、呼出元は {@code assembly = null} を設定して推力を停止する。
     *
     * @param level     対象レベル
     * @param assembly  検証対象アセンブリ
     * @return 検証OKの場合 true、DUMMY 欠損等の場合 false
     */
    public static boolean validate(final Level level, final PropellerAssembly assembly) {
        if (level == null) {
            return false;
        }
        if (!validate(assembly)) {
            return false;
        }

        // gridSize = 1（単一ブロック）の場合は追加検証不要
        if (assembly.gridSize() == 1) {
            return true;
        }

        // gridSize = 2（2x2）の場合、全 DUMMY が存在するか検証
        if (assembly.gridSize() == 2) {
            final BlockPos masterPos = assembly.center();
            final BlockState masterState = level.getBlockState(masterPos);
            if (!(masterState.getBlock() instanceof APPropellerBlock)) {
                LOGGER.warn("[AeroProps] 検証失敗: MASTER 位置 {} に APPropellerBlock がない ({})",
                        masterPos, masterState);
                return false;
            }

            for (final BlockPos dummyPos : assembly.blades()) {
                final BlockState dummyState = level.getBlockState(dummyPos);
                if (!(dummyState.getBlock() instanceof APPropellerDummyBlock)) {
                    LOGGER.warn("[AeroProps] 検証失敗: DUMMY 位置 {} に APPropellerDummyBlock がない ({})",
                            dummyPos, dummyState);
                    return false;
                }
            }
            return true;
        }

        // gridSize = 3 は Phase 7 で対応
        LOGGER.warn("[AeroProps] 検証失敗: 未対応 gridSize={}", assembly.gridSize());
        return false;
    }

    // ======================================================================
    // 再構築（tick から呼ばない）
    // ======================================================================

    /**
     * chunk 再読込後に NBT からアセンブリを再構築する。
     *
     * <p><b>呼出元制限</b>: このメソッドは以下からのみ呼ばれることを想定:
     * <ul>
     *   <li>{@code APPropellerBlockEntity#onLoad}</li>
     *   <li>{@code APPropellerBlockEntity#read}</li>
     * </ul>
     *
     * <p><b>禁止</b>: {@code neighborChanged} / {@code tick} からの呼出
     *
     * @param level    対象レベル
     * @param compound BlockEntity の NBT
     * @return 再構築されたアセンブリ。NBT に情報がない場合は {@code null}。
     */
    public static PropellerAssembly rebuild(final Level level, final CompoundTag compound) {
        if (compound == null) {
            return null;
        }
        if (!compound.contains(KEY_ASSEMBLY_INFO)) {
            return null;
        }

        final AssemblyId id = AssemblyId.read(compound, KEY_ASSEMBLY_ID);
        if (id == null) {
            LOGGER.warn("[AeroProps] アセンブリ再構築失敗: AssemblyId が NBT に存在しない");
            return null;
        }

        final AssemblyInfo info = AssemblyInfo.load(compound.getCompound(KEY_ASSEMBLY_INFO));
        if (info == null) {
            LOGGER.warn("[AeroProps] アセンブリ再構築失敗: AssemblyInfo が不正");
            return null;
        }

        final PropellerAssembly assembly = PropellerAssembly.fromInfo(id, info);

        LOGGER.info("[AeroProps] アセンブリ再構築: レベル={} ID={} 仕様={} 位置={} gridSize={}",
                level != null ? level.dimension() : "null",
                id.uuid(),
                info.spec().serialId(),
                info.center(),
                info.gridSize());

        return assembly;
    }

    // ======================================================================
    // 永続化ヘルパ
    // ======================================================================

    /**
     * アセンブリ情報を NBT に書き込む。
     *
     * @param compound  NBT
     * @param assembly  アセンブリ
     */
    public static void write(final CompoundTag compound, final PropellerAssembly assembly) {
        if (compound == null || assembly == null) {
            return;
        }
        assembly.id().write(compound, KEY_ASSEMBLY_ID);
        final CompoundTag infoTag = new CompoundTag();
        assembly.info().save(infoTag);
        compound.put(KEY_ASSEMBLY_INFO, infoTag);
    }

    // ======================================================================
    // 破棄
    // ======================================================================

    /**
     * アセンブリを破棄する。
     *
     * <p>本メソッドは MASTER BlockEntity の {@code remove} から呼ばれる。
     * 以下を行う:
     * <ol>
     *   <li>全 DUMMY 位置を air 化（{@link Blocks#AIR}）</li>
     *   <li>破棄ログを出力</li>
     * </ol>
     *
     * <p>DUMMY が既に破壊されている場合（air の場合）は何もしない。
     * DUMMY 位置に別のブロックが存在する場合は警告ログのみ（破壊しない）。
     *
     * @param level    対象レベル
     * @param assembly 破棄対象アセンブリ
     */
    public static void dispose(final Level level, final PropellerAssembly assembly) {
        if (level == null || assembly == null) {
            return;
        }

        LOGGER.info("[AeroProps] アセンブリ破棄: レベル={} ID={} 仕様={} 中心={} gridSize={}",
                level.dimension(),
                assembly.id().uuid(),
                assembly.spec().serialId(),
                assembly.center(),
                assembly.gridSize());

        // gridSize = 2 の場合、全 DUMMY を air 化
        if (assembly.gridSize() == 2) {
            for (final BlockPos dummyPos : assembly.blades()) {
                final BlockState dummyState = level.getBlockState(dummyPos);
                if (dummyState.getBlock() instanceof APPropellerDummyBlock) {
                    // DUMMY を air 化
                    level.setBlock(dummyPos, Blocks.AIR.defaultBlockState(), 3);
                    LOGGER.info("[AeroProps] DUMMY 除去: 位置={}", dummyPos);
                } else if (!dummyState.isAir()) {
                    // 別のブロックが存在する場合は警告のみ（破壊しない）
                    LOGGER.warn("[AeroProps] DUMMY 除去スキップ: 位置={} に別ブロックあり ({})",
                            dummyPos, dummyState);
                }
            }
        }
    }
}
