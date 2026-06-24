package jp.aeroprops.content.propellers;

import org.slf4j.Logger;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import dev.ryanhcode.sable.api.block.propeller.BlockEntityPropeller;
import dev.ryanhcode.sable.api.block.propeller.BlockEntitySubLevelPropellerActor;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;

import jp.aeroprops.AeroPropellers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * プロペラ BlockEntity（Phase 6B: 2x2 Assembly 対応・neighborChanged 検証型）。
 *
 * <h2>責務（厳格ルール遵守）</h2>
 * <ul>
 *   <li>RPM 取得（{@link #getSpeed()}）</li>
 *   <li>向き取得（{@link #getBlockDirection()}）</li>
 *   <li>レベル取得（{@code level} フィールド）</li>
 *   <li>force 送信（{@link #applyForces}）</li>
 *   <li>AssemblyId 保持・永続化（{@link #write} / {@link #read}）</li>
 *   <li>onLoad / read でのアセンブリ復元</li>
 *   <li>neighborChanged でのみ検証（{@link PropellerAssemblyManager#validate(Level, PropellerAssembly)}）</li>
 * </ul>
 *
 * <h2>禁止事項</h2>
 * <ul>
 *   <li>tick からの再構築・検証・探索</li>
 *   <li>DUMMY 探索</li>
 *   <li>自動修復・自動再構築</li>
 *   <li>推力式（{@link PropellerAssembly#computeThrust} へ委譲のみ）</li>
 *   <li>Sable API 直接呼出（{@link ForceModel} 経由のみ）</li>
 *   <li>KineticNetwork への介入</li>
 * </ul>
 *
 * <h2>検証失敗時の挙動</h2>
 * <p>{@link #neighborChanged} で {@link PropellerAssemblyManager#validate(Level, PropellerAssembly)} が
 * false を返した場合、{@code assembly = null} を設定して推力を停止する。
 * 自動修復・自動再構築は行わない。
 */
public class APPropellerBlockEntity extends KineticBlockEntity
        implements BlockEntityPropeller, BlockEntitySubLevelPropellerActor {

    private static final Logger LOGGER = AeroPropellers.LOGGER;

    /** デバッグモードフラグ。問題切り分け時に true にする。 */
    private static final boolean DEBUG = true;

    /** ログ出力間隔（tick）。20 = 1秒。 */
    private static final int LOG_INTERVAL_TICKS = 20;

    /** ログ出力頻度抑制用カウンタ。 */
    private int tickCounter = 0;

    /** この BlockEntity に対応するアセンブリ。 */
    private PropellerAssembly assembly;

    /** アセンブリ再構築済みフラグ（onLoad での多重再構築防止）。 */
    private boolean assemblyRebuilt = false;

    public APPropellerBlockEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
    }

    // ======================================================================
    // アセンブリアクセス（キャッシュ付き）
    // ======================================================================

    /**
     * @return この BlockEntity に対応するプロペラアセンブリ。
     *         未構築または検証失敗時は {@code null}。
     */
    private PropellerAssembly assembly() {
        return assembly;
    }

    /**
     * アセンブリを確保する。
     * <p>未構築の場合は新規生成。既構築の場合はそのまま返す。
     *
     * @return アセンブリ
     */
    private PropellerAssembly ensureAssembly() {
        if (assembly != null) {
            return assembly;
        }
        if (level == null) {
            return null;
        }
        if (!(getBlockState().getBlock() instanceof APPropellerBlock block)) {
            return null;
        }
        // 新規設置: Manager 経由で生成（単一ブロック構成）
        // 注意: 2x2 構成は neighborChanged 等で検証後に昇格する設計も可能だが、
        // Phase 6B では設置時に create2x2 を呼ぶのは Block 側の責務とする
        assembly = PropellerAssemblyManager.create(level, block.getSpec(), worldPosition);
        return assembly;
    }

    // ======================================================================
    // ライフサイクル: onLoad（chunk 読込完了時）
    // ======================================================================

    @Override
    public void onLoad() {
        super.onLoad();

        // クライアント側では再構築しない
        if (level == null || level.isClientSide) {
            return;
        }
        // 多重再構築防止
        if (assemblyRebuilt) {
            return;
        }

        // アセンブリ未構築の場合は ensureAssembly で新規生成
        if (assembly == null) {
            ensureAssembly();
        }
        assemblyRebuilt = true;

        if (assembly != null) {
            LOGGER.info("[AeroProps] onLoad: 位置={} AssemblyId={} 仕様={} gridSize={}",
                    worldPosition,
                    assembly.id().uuid(),
                    assembly.spec().serialId(),
                    assembly.gridSize());
        }
    }

    // ======================================================================
    // ライフサイクル: NBT 永続化（chunk unload / 再読込対応）
    // ======================================================================

    /**
     * NBT に状態を保存する。
     * <p>AssemblyId と AssemblyInfo を保存し、chunk unload 後も永続化する。
     * <p>MASTER のみ保存。DUMMY は保存しない。
     */
    @Override
    protected void write(final CompoundTag compound, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.write(compound, registries, clientPacket);

        // サーバー側のみ保存
        if (level == null || level.isClientSide) {
            return;
        }

        // アセンブリ未構築の場合は確保
        final PropellerAssembly a = ensureAssembly();
        if (a != null) {
            PropellerAssemblyManager.write(compound, a);
        }
    }

    /**
     * NBT から状態を読み込む。
     * <p>AssemblyId と AssemblyInfo を復元し、アセンブリを再構築する。
     * これにより chunk 再読込後も AssemblyId が不変。
     */
    @Override
    protected void read(final CompoundTag compound, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.read(compound, registries, clientPacket);

        // クライアント側では再構築しない
        if (level == null || level.isClientSide) {
            return;
        }

        // NBT からアセンブリを再構築
        final PropellerAssembly rebuilt = PropellerAssemblyManager.rebuild(level, compound);
        if (rebuilt != null) {
            assembly = rebuilt;
            assemblyRebuilt = true;
            LOGGER.info("[AeroProps] read: 位置={} AssemblyId 復元={} 仕様={} gridSize={}",
                    worldPosition,
                    assembly.id().uuid(),
                    assembly.spec().serialId(),
                    assembly.gridSize());
        } else {
            // NBT に情報がない場合は新規生成（初回設置時など）
            assembly = null;
            assemblyRebuilt = false;
        }
    }

    // ======================================================================
    // ライフサイクル: neighborChanged（隣接ブロック変化時）
    // ======================================================================

    /**
     * 隣接ブロック変化時に呼ばれる。
     *
     * <p><b>Phase 6B 設計</b>: このメソッドは Block 側から呼ばれる。
     * 以下の処理を行う:
     * <ol>
     *   <li>アセンブリが未構築の場合は ensureAssembly を試行</li>
     *   <li>アセンブリが構築済みの場合は {@link PropellerAssemblyManager#validate(Level, PropellerAssembly)} で検証</li>
     *   <li>検証失敗時（DUMMY 欠損等）は {@code assembly = null} を設定して推力停止</li>
     * </ol>
     *
     * <p><b>禁止</b>:
     * <ul>
     *   <li>自動修復（DUMMY 再設置等）</li>
     *   <li>自動再構築</li>
     *   <li>DUMMY からの通知受信（DUMMY は通知しない）</li>
     * </ul>
     *
     * @param level         対象レベル
     * @param pos           自位置
     * @param neighborBlock 隣接ブロック
     * @param neighborPos   隣接位置
     */
    public void onNeighborChanged(final Level level, final BlockPos pos,
                                  final net.minecraft.world.level.block.Block neighborBlock,
                                  final BlockPos neighborPos) {
        if (level == null || level.isClientSide) {
            return;
        }

        // アセンブリ未構築の場合は確保を試行
        if (assembly == null) {
            ensureAssembly();
            return;
        }

        // アセンブリ検証（Level 必須版）
        // DUMMY が欠損している場合は false が返る
        final boolean valid = PropellerAssemblyManager.validate(level, assembly);
        if (!valid) {
            LOGGER.warn("[AeroProps] neighborChanged: アセンブリ検証失敗 位置={} AssemblyId={} gridSize={}",
                    pos,
                    assembly.id().uuid(),
                    assembly.gridSize());
            // 検証失敗: assembly を無効化して推力停止
            // 自動修復・自動再構築は行わない
            assembly = null;
        } else {
            if (DEBUG) {
                LOGGER.info("[DEBUG] neighborChanged: アセンブリ検証OK 位置={} AssemblyId={}",
                        pos, assembly.id().uuid());
            }
        }
    }

    // ======================================================================
    // ライフサイクル: 破棄
    // ======================================================================

    @Override
    public void remove() {
        // 破棄前に Manager へ通知（DUMMY の air 化を行う）
        if (level != null && !level.isClientSide && assembly != null) {
            PropellerAssemblyManager.dispose(level, assembly);
        }
        super.remove();
    }

    // ======================================================================
    // tick (KineticBlockEntity 標準 + 日本語ログ)
    // ======================================================================

    /**
     * {@inheritDoc}
     *
     * <p>Phase 6B 制約: tick からアセンブリ再構築・検証・探索を行わない。
     * アセンブリは {@code onLoad} / {@code read} / {@code neighborChanged} でのみ操作される。
     * tick はキャッシュされた {@code assembly} フィールドの取得のみ行う。
     */
    @Override
    public void tick() {
        // 必ず super.tick() を先に呼ぶ
        super.tick();

        // null-safe ガード
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            return;
        }

        // ログ頻度抑制
        tickCounter++;
        if (tickCounter < LOG_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;

        final PropellerAssembly a = assembly();
        if (a == null) {
            // アセンブリ未構築または検証失敗で無効化済み
            return;
        }

        final float rpm = getSpeed();
        final double thrust = a.computeThrust(Math.abs(rpm));

        LOGGER.info("[AeroProps] tick 仕様={} 位置={} AssemblyId={} 回転速度={} rpm 推力={} N",
                a.spec().serialId(),
                worldPosition,
                a.id().uuid(),
                rpm,
                thrust);

        if (rpm != 0.0f) {
            LOGGER.info("[AeroProps] kinetic 接続確認: 回転力供給あり (仕様={}, rpm={})",
                    a.spec().serialId(), rpm);
        }
    }

    // ======================================================================
    // BlockEntityPropeller 実装（assembly 委譲）
    // ======================================================================

    @Override
    public Direction getBlockDirection() {
        return getBlockState().getValue(BlockStateProperties.FACING);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Phase 6B 設計: BlockEntity は推力式を持たない。
     * {@link PropellerAssembly#computeThrust(double)} → {@link BalanceModel#computeThrust} に完全委譲。
     * assembly が null の場合は 0.0 を返す（検証失敗時の推力停止）。
     */
    @Override
    public double getThrust() {
        final PropellerAssembly a = assembly();
        if (a == null) {
            return 0.0;
        }
        return a.computeThrust(Math.abs(getSpeed()));
    }

    /**
     * {@inheritDoc}
     *
     * <p>Phase 6B 設計: BlockEntity は気流式を持たない。
     */
    @Override
    public double getAirflow() {
        final PropellerAssembly a = assembly();
        if (a == null) {
            return 0.0;
        }
        return a.computeAirflow(Math.abs(getSpeed()));
    }

    @Override
    public boolean isActive() {
        // assembly が null の場合は非アクティブ（検証失敗時）
        if (assembly() == null) {
            return false;
        }
        return BalanceModel.isActive(getSpeed());
    }

    // ======================================================================
    // BlockEntitySubLevelPropellerActor 実装
    // ======================================================================

    @Override
    public BlockEntityPropeller getPropeller() {
        return this;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Phase 6B 最終設計: BlockEntity は force 計算式を持たない。
     * {@link ForceModel#computeForce} で変換し、{@link ForceModel#injectForce} で投入。
     *
     * <p>Sable API は ForceModel 経由のみで呼出。timeStep を必ず使用。
     * substep 数に依存しない（Sable 既定の sable$physicsTick が substep ごとに呼ぶ）。
     *
     * <p>assembly が null の場合は force 送信を行わない（検証失敗時の推力停止）。
     */
    @Override
    public void applyForces(final ServerSubLevel subLevel, final Vec3 thrustDirection, final double timeStep) {
        // null-safe ガード
        if (subLevel == null) {
            return;
        }
        if (level == null || level.isClientSide) {
            return;
        }
        if (!isActive()) {
            return;
        }

        final PropellerAssembly a = assembly();
        if (a == null) {
            // 検証失敗時: force 送信を行わない
            return;
        }

        // ---- 推力計算（assembly 委譲）----
        final double thrust = a.computeThrust(Math.abs(getSpeed()));

        // ---- force 変換（ForceModel 委譲、timeStep 使用）----
        final double force = ForceModel.computeForce(thrust, timeStep);

        // ---- force injection（ForceModel 委譲、Sable API はここからのみ）----
        final Vec3 applicationPos = ForceModel.blockCenter(getBlockPos());
        ForceModel.injectForce(subLevel, applicationPos, thrustDirection, force);

        // ---- 日本語ログ出力 ----
        final float rpm = getSpeed();
        LOGGER.info("[AeroProps] 物理適用: 仕様={} 回転速度={} rpm 推力={} N force={}",
                a.spec().serialId(),
                rpm,
                thrust,
                force);

        if (DEBUG) {
            final Direction facing = getBlockDirection();
            final double ratedRpm = a.spec().size().ratedRpm();
            final double efficiency = BalanceModel.computeEfficiency(
                    Math.abs(rpm),
                    ratedRpm,
                    a.spec().material().maxEfficiencyRatio());

            LOGGER.info("[DEBUG] 仕様={} facing={} 推力方向={} 定格RPM={} 効率={} worldScale={}",
                    a.spec().serialId(),
                    facing,
                    thrustDirection,
                    ratedRpm,
                    efficiency,
                    ForceModel.worldScale());
        }
    }
}
