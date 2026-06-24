package jp.aeroprops.content.propellers;

/**
 * プロペラの材質（Phase 5 最終設計）。
 *
 * <p>材質は推力係数・負荷係数・最大推力比を持つ。物理的意味:
 * <ul>
 *   <li>{@link #WOOD}  - 軽量・低推力・低負荷。1920年代以前の航空機向け。</li>
 *   <li>{@link #METAL} - 高推力・高負荷・高耐久。1930年代以降の近代航空機向け。</li>
 * </ul>
 *
 * <p>Phase 5 では dragFactor / suFactor を分離して整理し、材質ごとの物理的意味を明確化。
 */
public enum PropellerMaterial {

    /** 木製: 軽量・低推力・低負荷。 */
    WOOD(
        "wood",
        0.8,      // materialFactor (推力係数)
        0.7,      // loadFactor (Stress Unit 消費係数)
        0.5       // maxEfficiencyRatio (最大効率到達比)
    ),

    /** 金属製: 高推力・高負荷・高耐久。 */
    METAL(
        "metal",
        1.2,      // materialFactor = WOOD の 1.5 倍
        1.8,      // loadFactor = WOOD の 2.57 倍
        0.85      // maxEfficiencyRatio (より高効率到達)
    );

    private final String serialId;
    private final double materialFactor;
    private final double loadFactor;
    private final double maxEfficiencyRatio;

    PropellerMaterial(final String serialId,
                      final double materialFactor,
                      final double loadFactor,
                      final double maxEfficiencyRatio) {
        this.serialId            = serialId;
        this.materialFactor      = materialFactor;
        this.loadFactor          = loadFactor;
        this.maxEfficiencyRatio  = maxEfficiencyRatio;
    }

    /** シリアルID（ブロックID 用）。 */
    public String serialId()            { return serialId; }

    /** 推力係数。材質ごとの推力倍率。 */
    public double materialFactor()      { return materialFactor; }

    /** 負荷係数。Stress Unit 消費倍率。 */
    public double loadFactor()          { return loadFactor; }

    /** 最大効率到達比。材質ごとの推力上限効率。 */
    public double maxEfficiencyRatio()  { return maxEfficiencyRatio; }
}
