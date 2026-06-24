package jp.aeroprops.content.propellers;

/**
 * プロペラの仕様（サイズ × 材質）を表す不変レコード。
 *
 * <p>Phase 4 のデータ駆動設計の中核。
 * 6種のプロペラ（3サイズ × 2材質）はすべて {@link PropellerSpec} インスタンスとして生成され、
 * {@link PropellerBalance} の統一関数に渡される。
 *
 * @param size     プロペラサイズ
 * @param material プロペラ材質
 */
public record PropellerSpec(PropellerSize size, PropellerMaterial material) {

    /**
     * ブロックID 用のシリアル文字列を返す。
     * 例: {@code small_wood}, {@code large_metal}
     */
    public String serialId() {
        return size.serialId() + "_" + material.serialId();
    }

    /**
     * 表示名用のキーを返す。
     * 例: {@code block.aeroprops.small_wood_propeller}
     */
    public String translationKey() {
        return "block.aeroprops." + serialId() + "_propeller";
    }
}
