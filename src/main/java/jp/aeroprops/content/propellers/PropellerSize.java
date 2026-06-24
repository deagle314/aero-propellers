package jp.aeroprops.content.propellers;

/**
 * プロペラのサイズティア（Phase 5 最終設計）。
 *
 * <p>Phase 5 では「サイズ倍率」を完全に廃止し、現実の物理寸法（メートル）を採用。
 * 推力は {@code diameter²} に比例するため、サイズ間の推力比は現実的になる:
 * <ul>
 *   <li>SMALL  = 1.0m → diameter² = 1</li>
 *   <li>MEDIUM = 2.0m → diameter² = 4</li>
 *   <li>LARGE  = 3.0m → diameter² = 9</li>
 * </ul>
 *
 * <p>各サイズには定格回転数 (ratedRPM) を持ち、これを基準に効率計算を行う:
 * <ul>
 *   <li>低回転: 効率悪い</li>
 *   <li>定格回転: 最大効率</li>
 *   <li>過回転: 効率低下（過回転ペナルティ）</li>
 * </ul>
 *
 * <p>これにより大型プロペラが高速回転しても暴走しない構造となる。
 */
public enum PropellerSize {

    /** 小型: 直径 1.0m、定格 180 RPM。高回転型。I-16 / Po-2 等の軽飛行機向け。 */
    SMALL(
        "small",
        1.0,      // diameterMeters
        180.0,    // ratedRpm
        0.55,     // pitchCoefficient
        0.06      // inertiaMultiplier (小型は軽量)
    ),

    /** 中型: 直径 2.0m、定格 120 RPM。1920-30年代の輸送機・小型飛行船向け。 */
    MEDIUM(
        "medium",
        2.0,
        120.0,
        0.70,
        0.22
    ),

    /** 大型: 直径 3.0m、定格 70 RPM。低回転・高推力。B-29 / B-17 等の四発重爆撃機向け。 */
    LARGE(
        "large",
        3.0,
        70.0,
        0.78,
        0.55
    );

    private final String serialId;
    private final double diameterMeters;
    private final double ratedRpm;
    private final double pitchCoefficient;
    private final double inertiaMultiplier;

    PropellerSize(final String serialId,
                  final double diameterMeters,
                  final double ratedRpm,
                  final double pitchCoefficient,
                  final double inertiaMultiplier) {
        this.serialId          = serialId;
        this.diameterMeters    = diameterMeters;
        this.ratedRpm          = ratedRpm;
        this.pitchCoefficient  = pitchCoefficient;
        this.inertiaMultiplier = inertiaMultiplier;
    }

    /** シリアルID（ブロックID 用）。 */
    public String serialId()          { return serialId; }

    /** プロペラ直径 [m]。推力は直径の二乗に比例する。 */
    public double diameterMeters()    { return diameterMeters; }

    /** 定格回転数 [RPM]。この回転数で最大効率。 */
    public double ratedRpm()          { return ratedRpm; }

    /** ピッチ係数（airflow 計算で使用）。 */
    public double pitchCoefficient()  { return pitchCoefficient; }

    /** 慣性倍率（質量モデルで使用）。大型ほど高慣性。 */
    public double inertiaMultiplier() { return inertiaMultiplier; }
}
