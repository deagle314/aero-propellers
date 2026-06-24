package jp.aeroprops.content.propellers;

/**
 * プロペラ推力・気流の最終物理モデル（Phase 5）。
 *
 * <p>本クラスは「推力計算」を完全にカプセル化し、BlockEntity から分離する。
 * これにより数式を変更しても BlockEntity を書き換える必要がなくなる。
 *
 * <h2>推力方程式（最終設計）</h2>
 * <pre>
 *   thrust = baseThrust
 *          × diameter²
 *          × sqrt(rpm / ratedRPM)
 *          × materialFactor
 *          × atmosphereFactor
 *          × efficiencyPenalty(rpm, ratedRPM)
 * </pre>
 *
 * <h2>RPM 理論</h2>
 * <ul>
 *   <li>低回転 (rpm &lt; ratedRPM): 効率線形上昇</li>
 *   <li>定格回転 (rpm = ratedRPM): 最大効率</li>
 *   <li>過回転 (rpm &gt; ratedRPM): 過回転ペナルティで効率低下</li>
 * </ul>
 *
 * <pre>
 *   efficiency = rpm / ratedRPM                         (rpm ≤ ratedRPM)
 *   efficiency = 1.0 / (1.0 + overSpeed)               (rpm > ratedRPM)
 *   overSpeed = (rpm - ratedRPM) / ratedRPM
 * </pre>
 *
 * <h2>禁止事項</h2>
 * <ul>
 *   <li>rpm² / rpm^1.5 / rpm³ 等の高次関数 → 暴走しやすい</li>
 *   <li>定数による clamp → 不連続で不自然</li>
 * </ul>
 *
 * <h2>airflow 理論</h2>
 * <pre>
 *   airflow = diameter × rpm × pitchCoefficient
 * </pre>
 * 推力とは独立。気流・パーティクル・エンティティ押し出しを独立調整可能。
 */
public final class BalanceModel {

    /**
     * 基本推力定数 [N]。diameter=1m, rpm=ratedRPM, material=METAL のとき推力の基準値。
     * <p>この値自体は関数内で使用され、diameter² と materialFactor でスケールされる。
     */
    private static final double BASE_THRUST = 25.0;

    /**
     * 大気係数の既定値。海面標準大気 = 1.0。
     * <p>Phase 5 では固定だが、Phase 6 で高度・ディメンション対応予定。
     */
    private static final double DEFAULT_ATMOSPHERE_FACTOR = 1.0;

    private BalanceModel() {
        // インスタンス化禁止
    }

    // ======================================================================
    // 推力計算
    // ======================================================================

    /**
     * 指定したアセンブリ仕様と RPM に対する推力を計算する。
     *
     * <p>計算式:
     * <pre>
     *   thrust = BASE_THRUST
     *          × diameter²
     *          × sqrt(rpm / ratedRPM)
     *          × materialFactor
     *          × atmosphereFactor
     *          × efficiencyPenalty(rpm, ratedRPM)
     * </pre>
     *
     * @param assembly プロペラアセンブリ（サイズ・材質・直径を保持）
     * @param rpm      現在の回転速度 (RPM)
     * @return 推力 [N]。RPM ≤ 0 のとき 0。
     */
    public static double computeThrust(final PropellerAssembly assembly, final double rpm) {
        if (rpm <= 0.0) {
            return 0.0;
        }

        final PropellerSize size     = assembly.spec().size();
        final PropellerMaterial mat  = assembly.spec().material();
        final double diameter        = assembly.diameter();
        final double ratedRpm        = size.ratedRpm();

        // 直径の二乗（推力は面積に比例する物理モデル）
        final double diameterSquared = diameter * diameter;

        // RPM 効率（sqrt で線形性を緩和）
        final double rpmFactor = Math.sqrt(rpm / ratedRpm);

        // 過回転ペナルティ
        final double efficiency = computeEfficiency(rpm, ratedRpm, mat.maxEfficiencyRatio());

        // 大気係数（Phase 5 では固定）
        final double atmosphere = DEFAULT_ATMOSPHERE_FACTOR;

        return BASE_THRUST
             * diameterSquared
             * rpmFactor
             * mat.materialFactor()
             * atmosphere
             * efficiency;
    }

    // ======================================================================
    // 気流計算
    // ======================================================================

    /**
     * 指定したアセンブリ仕様と RPM に対する気流を計算する。
     *
     * <p>計算式:
     * <pre>
     *   airflow = diameter × rpm × pitchCoefficient
     * </pre>
     *
     * <p>推力とは完全に独立。パーティクル・エンティティ押し出し用。
     *
     * @param assembly プロペラアセンブリ
     * @param rpm      現在の回転速度 (RPM)
     * @return 気流 [m/s]。RPM ≤ 0 のとき 0。
     */
    public static double computeAirflow(final PropellerAssembly assembly, final double rpm) {
        if (rpm <= 0.0) {
            return 0.0;
        }

        final PropellerSize size = assembly.spec().size();
        return assembly.diameter()
             * rpm
             * size.pitchCoefficient();
    }

    // ======================================================================
    // 効率計算
    // ======================================================================

    /**
     * RPM 効率を計算する。
     *
     * <p>計算式:
     * <pre>
     *   rpm ≤ ratedRPM:
     *     efficiency = (rpm / ratedRPM) × maxEfficiencyRatio
     *
     *   rpm > ratedRPM (過回転):
     *     overSpeed = (rpm - ratedRPM) / ratedRPM
     *     efficiency = maxEfficiencyRatio / (1.0 + overSpeed)
     * </pre>
     *
     * <p>これにより:
     * <ul>
     *   <li>定格回転で最大効率に到達</li>
     *   <li>過回転では効率が滑らかに低下</li>
     *   <li>大型が高速回転しても暴走しない</li>
     * </ul>
     *
     * @param rpm                現在の回転速度
     * @param ratedRpm           定格回転数
     * @param maxEfficiencyRatio 材質ごとの最大効率到達比
     * @return 効率（0.0 〜 maxEfficiencyRatio）
     */
    public static double computeEfficiency(final double rpm, final double ratedRpm, final double maxEfficiencyRatio) {
        if (ratedRpm <= 0.0) {
            return 0.0;
        }

        if (rpm <= ratedRpm) {
            // 低回転〜定格: 線形効率上昇
            return (rpm / ratedRpm) * maxEfficiencyRatio;
        }

        // 過回転: ペナルティ適用
        final double overSpeed = (rpm - ratedRpm) / ratedRpm;
        return maxEfficiencyRatio / (1.0 + overSpeed);
    }

    // ======================================================================
    // 補助
    // ======================================================================

    /**
     * 指定したアセンブリ仕様に対する Stress Unit impact を計算する。
     *
     * <p>計算式:
     * <pre>
     *   su = BASE_SU × diameter × loadFactor(material)
     * </pre>
     *
     * @param assembly プロペラアセンブリ
     * @return SU impact（1 RPM あたり）
     */
    public static double computeStressImpact(final PropellerAssembly assembly) {
        final double BASE_SU = 4.0;
        return BASE_SU
             * assembly.diameter()
             * assembly.spec().material().loadFactor();
    }

    /**
     * プロペラがアクティブかどうかを判定する。
     *
     * @param rpm 現在の回転速度
     * @return RPM の絶対値が 0.01 を超える場合 true
     */
    public static boolean isActive(final double rpm) {
        return Math.abs(rpm) > 0.01;
    }
}
