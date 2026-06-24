package jp.aeroprops.content.propellers;

import dev.ryanhcode.sable.api.physics.force.ForceGroup;
import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3dc;

/**
 * プロペラ推力 → Sable 物理力 変換モデル（Phase 5）。
 *
 * <p>本クラスは「推力を Sable 物理系に投入する force へ変換」する責務を持つ。
 * BlockEntity から完全に分離されており、force 計算式を変更しても BlockEntity を書き換える必要がない。
 *
 * <h2>force 理論（最終設計）</h2>
 * <pre>
 *   force = thrust × worldScale × timestep
 * </pre>
 *
 * <p>禁止事項:
 * <ul>
 *   <li>{@code force = thrust * 0.1} のような直値倍率</li>
 *   <li>clamp による硬い上限</li>
 * </ul>
 *
 * <p>{@code worldScale} は Minecraft 世界と Sable 物理系のスケール調整用。
 * 推力は BalanceModel で既に soft cap 済みのため、force も自然に漸近する。
 */
public final class ForceModel {

    /**
     * ワールドスケール係数。Minecraft ブロックと Sable 物理単位の変換比。
     * <p>Phase 5 では 0.01 を採用。推力 1000N → force 10。
     */
    private static final double WORLD_SCALE = 0.01;

    private ForceModel() {
        // インスタンス化禁止
    }

    // ======================================================================
    // force 計算
    // ======================================================================

    /**
     * 推力から Sable 物理系に投入する force を計算する。
     *
     * <p>計算式:
     * <pre>
     *   force = thrust × worldScale × timestep
     * </pre>
     *
     * <p>thrust は BalanceModel で soft cap 済みのため、clamp 不要。
     *
     * @param thrust   推力 [N]
     * @param timeStep 物理タイムステップ [s]
     * @return force（impulse 換算済み）
     */
    public static double computeForce(final double thrust, final double timeStep) {
        return thrust * WORLD_SCALE * timeStep;
    }

    /**
     * ワールドスケール係数を取得する。
     *
     * @return WORLD_SCALE
     */
    public static double worldScale() {
        return WORLD_SCALE;
    }

    // ======================================================================
    // Sable 物理系への force injection
    // ======================================================================

    /**
     * 指定した位置・方向・力を Sable 物理系の PROPULSION グループに投入する。
     *
     * <p>このメソッドは Phase 6 のマルチブロック化でも変更不要。
     * MASTER ブロックからのみ呼ばれる前提。
     *
     * @param subLevel        対象 Sub-Level
     * @param applicationPos  force を適用する位置（ブロック中心等）
     * @param thrustDirection 推力方向（正規化済み）
     * @param force           force 大きさ（thrust × worldScale × timestep）
     */
    public static void injectForce(final ServerSubLevel subLevel,
                                   final Vec3 applicationPos,
                                   final Vec3 thrustDirection,
                                   final double force) {
        if (subLevel == null) {
            return;
        }
        if (force <= 0.0) {
            return;
        }

        // force ベクトル = 方向 × 大きさ
        final Vec3 forceVec = thrustDirection.scale(force);

        // Vector3dc に変換
        final Vector3dc pointJoml = JOMLConversion.toJOML(applicationPos);
        final Vector3dc forceJoml = JOMLConversion.toJOML(forceVec);

        // PROPULSION グループに投入
        final ForceGroup propulsionGroup = ForceGroups.PROPULSION.get();
        final QueuedForceGroup forceGroup = subLevel.getOrCreateQueuedForceGroup(propulsionGroup);
        forceGroup.applyAndRecordPointForce(pointJoml, forceJoml);
    }

    /**
     * ブロック中心位置を取得するヘルパー。
     *
     * @param pos ブロック位置
     * @return ブロック中心の Vec3
     */
    public static Vec3 blockCenter(final BlockPos pos) {
        return Vec3.atCenterOf(pos);
    }
}
