package jp.aeroprops.index;

import com.tterrag.registrate.util.entry.BlockEntityEntry;

import jp.aeroprops.AeroPropellers;
import jp.aeroprops.content.propellers.APPropellerBlockEntity;
import jp.aeroprops.content.propellers.PropellerMaterial;
import jp.aeroprops.content.propellers.PropellerSize;
import jp.aeroprops.content.propellers.PropellerSpec;

/**
 * BlockEntityType 登録クラス（Phase 4: 6種プロペラ = 3サイズ × 2材質）。
 *
 * <p>注意: 6種のプロペラはすべて同じ {@link APPropellerBlockEntity} クラスを使用する。
 * 仕様（{@link PropellerSpec}）は BlockEntity の保持する BlockState から取得するため、
 * BlockEntityType を分ける必要はないが、将来的な拡張（renderer/visual 差分）を見据えて
 * 6種それぞれ個別の BlockEntityEntry として登録する。
 */
public final class APBlockEntityTypes {

    /** 小型木製プロペラ用 BE タイプ。 */
    public static final BlockEntityEntry<APPropellerBlockEntity> SMALL_WOOD_PROPELLER =
            createBlockEntity("small_wood_propeller", APBlocks.SMALL_WOOD_PROPELLER);

    /** 小型金属プロペラ用 BE タイプ。 */
    public static final BlockEntityEntry<APPropellerBlockEntity> SMALL_METAL_PROPELLER =
            createBlockEntity("small_metal_propeller", APBlocks.SMALL_METAL_PROPELLER);

    /** 中型木製プロペラ用 BE タイプ。 */
    public static final BlockEntityEntry<APPropellerBlockEntity> MEDIUM_WOOD_PROPELLER =
            createBlockEntity("medium_wood_propeller", APBlocks.MEDIUM_WOOD_PROPELLER);

    /** 中型金属プロペラ用 BE タイプ。 */
    public static final BlockEntityEntry<APPropellerBlockEntity> MEDIUM_METAL_PROPELLER =
            createBlockEntity("medium_metal_propeller", APBlocks.MEDIUM_METAL_PROPELLER);

    /** 大型木製プロペラ用 BE タイプ。 */
    public static final BlockEntityEntry<APPropellerBlockEntity> LARGE_WOOD_PROPELLER =
            createBlockEntity("large_wood_propeller", APBlocks.LARGE_WOOD_PROPELLER);

    /** 大型金属プロペラ用 BE タイプ。 */
    public static final BlockEntityEntry<APPropellerBlockEntity> LARGE_METAL_PROPELLER =
            createBlockEntity("large_metal_propeller", APBlocks.LARGE_METAL_PROPELLER);

    // ======================================================================
    // 登録ヘルパー
    // ======================================================================

    /**
     * 指定した名前とブロックエントリで BlockEntityType を登録する。
     *
     * @param name      BlockEntityType 名
     * @param validBlock 紐付けるブロックエントリ
     * @return BlockEntityEntry
     */
    private static BlockEntityEntry<APPropellerBlockEntity> createBlockEntity(
            final String name,
            final com.tterrag.registrate.util.entry.BlockEntry<? extends jp.aeroprops.content.propellers.APPropellerBlock> validBlock) {
        return APBlocks.registrate()
                .blockEntity(name, APPropellerBlockEntity::new)
                .validBlocks(validBlock)
                .register();
    }

    private APBlockEntityTypes() {
        // インスタンス化禁止
    }

    /**
     * 指定した仕様に対応する BlockEntityType を取得する。
     * {@link jp.aeroprops.content.propellers.APPropellerBlock#getBlockEntityType()} から呼ばれる。
     *
     * @param spec プロペラ仕様
     * @return BlockEntityType
     */
    public static net.minecraft.world.level.block.entity.BlockEntityType<? extends APPropellerBlockEntity> get(final PropellerSpec spec) {
        if (spec.size() == PropellerSize.SMALL && spec.material() == PropellerMaterial.WOOD) {
            return SMALL_WOOD_PROPELLER.get();
        }
        if (spec.size() == PropellerSize.SMALL && spec.material() == PropellerMaterial.METAL) {
            return SMALL_METAL_PROPELLER.get();
        }
        if (spec.size() == PropellerSize.MEDIUM && spec.material() == PropellerMaterial.WOOD) {
            return MEDIUM_WOOD_PROPELLER.get();
        }
        if (spec.size() == PropellerSize.MEDIUM && spec.material() == PropellerMaterial.METAL) {
            return MEDIUM_METAL_PROPELLER.get();
        }
        if (spec.size() == PropellerSize.LARGE && spec.material() == PropellerMaterial.WOOD) {
            return LARGE_WOOD_PROPELLER.get();
        }
        if (spec.size() == PropellerSize.LARGE && spec.material() == PropellerMaterial.METAL) {
            return LARGE_METAL_PROPELLER.get();
        }
        throw new IllegalArgumentException("不明なプロペラ仕様: " + spec);
    }

    /**
     * クラスの static フィールドを強制ロードするための呼び出し。
     * {@link AeroPropellers} から {@link APBlocks#init()} の後に呼ばれる。
     */
    public static void init() {
        AeroPropellers.LOGGER.info("[AeroProps] APBlockEntityTypes.init() - 6種 BlockEntity 登録確認");
        @SuppressWarnings("unused")
        final Object unused = new Object[]{
                SMALL_WOOD_PROPELLER, SMALL_METAL_PROPELLER,
                MEDIUM_WOOD_PROPELLER, MEDIUM_METAL_PROPELLER,
                LARGE_WOOD_PROPELLER, LARGE_METAL_PROPELLER
        };
    }
}
