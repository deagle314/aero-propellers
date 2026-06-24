package jp.aeroprops.index;

import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.foundation.data.BlockStateGen;
import com.tterrag.registrate.Registrate;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.nullness.NonNullSupplier;

import jp.aeroprops.AeroPropellers;
import jp.aeroprops.content.propellers.APPropellerBlock;
import jp.aeroprops.content.propellers.APPropellerDummyBlock;
import jp.aeroprops.content.propellers.BalanceModel;
import jp.aeroprops.content.propellers.PropellerAssembly;
import jp.aeroprops.content.propellers.PropellerAssemblyManager;
import jp.aeroprops.content.propellers.PropellerMaterial;
import jp.aeroprops.content.propellers.PropellerSize;
import jp.aeroprops.content.propellers.PropellerSpec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;

/**
 * ブロック登録クラス（Phase 5: 6種プロペラ = 3サイズ × 2材質、アセンブリ委譲型）。
 *
 * <p>仕様:
 * <ul>
 *   <li>各プロペラは {@link PropellerSpec} で仕様を定義</li>
 *   <li>{@link APPropellerBlock} コンストラクタに spec を渡す</li>
 *   <li>SU impact は {@link BlockStressValues#IMPACTS} に {@link PropellerAssembly#computeStressImpact} で登録</li>
 *   <li>blockstate は {@link BlockStateGen#directionalBlockProvider(boolean)} で自動生成</li>
 *   <li>レシピ・タグは Phase 6 以降</li>
 * </ul>
 *
 * <p>6種のプロペラ（Phase 5 新計算式: SU = 4.0 × diameter × loadFactor）:
 * <table>
 *   <tr><th>サイズ</th><th>材質</th><th>ブロックID</th><th>直径</th><th>定格RPM</th><th>SU</th></tr>
 *   <tr><td>SMALL</td><td>WOOD</td><td>small_wood_propeller</td><td>1.0m</td><td>180</td><td>2.8</td></tr>
 *   <tr><td>SMALL</td><td>METAL</td><td>small_metal_propeller</td><td>1.0m</td><td>180</td><td>7.2</td></tr>
 *   <tr><td>MEDIUM</td><td>WOOD</td><td>medium_wood_propeller</td><td>2.0m</td><td>120</td><td>5.6</td></tr>
 *   <tr><td>MEDIUM</td><td>METAL</td><td>medium_metal_propeller</td><td>2.0m</td><td>120</td><td>14.4</td></tr>
 *   <tr><td>LARGE</td><td>WOOD</td><td>large_wood_propeller</td><td>3.0m</td><td>70</td><td>8.4</td></tr>
 *   <tr><td>LARGE</td><td>METAL</td><td>large_metal_propeller</td><td>3.0m</td><td>70</td><td>21.6</td></tr>
 * </table>
 */
public final class APBlocks {

    /** Registrate インスタンス。遅延初期化で MOD_ID に紐付け。 */
    private static final NonNullSupplier<Registrate> REGISTRATE_SUPPLIER = NonNullSupplier.lazy(() ->
            Registrate.create(AeroPropellers.MOD_ID));

    // ======================================================================
    // 6種のプロペラブロック
    // ======================================================================

    /** 小型木製プロペラ: I-16 / Po-2 等の軽飛行機向け。 */
    public static final BlockEntry<APPropellerBlock> SMALL_WOOD_PROPELLER =
            createPropeller(new PropellerSpec(PropellerSize.SMALL, PropellerMaterial.WOOD));

    /** 小型金属プロペラ: 1930年代戦闘機向け。 */
    public static final BlockEntry<APPropellerBlock> SMALL_METAL_PROPELLER =
            createPropeller(new PropellerSpec(PropellerSize.SMALL, PropellerMaterial.METAL));

    /** 中型木製プロペラ: 1920-30年代の輸送機・小型飛行船向け。 */
    public static final BlockEntry<APPropellerBlock> MEDIUM_WOOD_PROPELLER =
            createPropeller(new PropellerSpec(PropellerSize.MEDIUM, PropellerMaterial.WOOD));

    /** 中型金属プロペラ: 1930年代後半の爆撃機向け。 */
    public static final BlockEntry<APPropellerBlock> MEDIUM_METAL_PROPELLER =
            createPropeller(new PropellerSpec(PropellerSize.MEDIUM, PropellerMaterial.METAL));

    /** 大型木製プロペラ: 1920年代の大型飛行船向け。 */
    public static final BlockEntry<APPropellerBlock> LARGE_WOOD_PROPELLER =
            createPropeller(new PropellerSpec(PropellerSize.LARGE, PropellerMaterial.WOOD));

    /** 大型金属プロペラ: B-29 / B-17 等の四発重爆撃機向け。 */
    public static final BlockEntry<APPropellerBlock> LARGE_METAL_PROPELLER =
            createPropeller(new PropellerSpec(PropellerSize.LARGE, PropellerMaterial.METAL));

    // ======================================================================
    // DUMMY ブロック（Phase 6B）
    // ======================================================================

    /**
     * プロペラ DUMMY ブロック。
     *
     * <p>Phase 6B では全仕様共通の DUMMY ブロックを使用。
     * 完全受動ブロック（BlockEntity なし、tick なし、NBT なし、neighborChanged なし）。
     */
    public static final BlockEntry<APPropellerDummyBlock> PROPELLER_DUMMY =
            registrate()
                    .block("propeller_dummy", APPropellerDummyBlock::new)
                    .properties(p -> p
                            .sound(SoundType.WOOD)
                            .noOcclusion())
                    .blockstate((ctx, prov) -> prov.simpleBlock(ctx.get(), prov.models()
                            .cubeAll(ctx.getName(), prov.modLoc("block/propeller_dummy"))))
                    .simpleItem()
                    .register();

    // ======================================================================
    // 登録ヘルパー
    // ======================================================================

    /**
     * 指定した仕様のプロペラブロックを登録する。
     *
     * @param spec プロペラ仕様
     * @return 登録されたブロックエントリ
     */
    private static BlockEntry<APPropellerBlock> createPropeller(final PropellerSpec spec) {
        final String blockName = spec.serialId() + "_propeller";

        final BlockEntry<APPropellerBlock> entry = registrate()
                .block(blockName, p -> new APPropellerBlock(p, spec))
                .properties(p -> p
                        .sound(SoundType.WOOD)
                        .noOcclusion())
                .blockstate(BlockStateGen.directionalBlockProvider(true))
                .simpleItem()
                .register();

        // SU impact を BlockStressValues に登録（アドオンからの公式API）
        // Phase 6A 設計: Manager.forRegistration でアセンブリを構築し、BalanceModel に委譲
        // 注意: 登録時点では Level が存在しないため Manager.create は使えない。
        // forRegistration は Level 不要の仮アセンブリ生成メソッド。
        // 計算結果は Level に依存しないため、実運用時の SU 値と一致する。
        final PropellerAssembly tempAssembly = PropellerAssemblyManager.forRegistration(spec);
        final double suImpact = BalanceModel.computeStressImpact(tempAssembly);
        BlockStressValues.IMPACTS.register(entry.get(), () -> suImpact);

        AeroPropellers.LOGGER.info("[AeroProps] ブロック登録: {} 直径={}m 定格RPM={} SU impact={}",
                blockName,
                spec.size().diameterMeters(),
                spec.size().ratedRpm(),
                suImpact);

        return entry;
    }

    private APBlocks() {
        // インスタンス化禁止
    }

    /**
     * Registrate インスタンスを取得する。
     * 同一パッケージの {@link APBlockEntityTypes} からも呼ばれるため package-private。
     */
    static Registrate registrate() {
        return REGISTRATE_SUPPLIER.get();
    }

    /**
     * Registrate のイベントリスナを NeoForge の modEventBus に登録する。
     *
     * @param modEventBus NeoForge の mod 専用イベントバス
     */
    public static void registerEventListeners(final IEventBus modEventBus) {
        registrate().registerEventListeners(modEventBus);
    }

    /**
     * クラスの static フィールドを強制ロードするための呼び出し。
     * {@link AeroPropellers} のコンストラクタから呼ばれる。
     */
    public static void init() {
        AeroPropellers.LOGGER.info("[AeroProps] APBlocks.init() - 6種プロペラ + DUMMY 登録確認");
        // 各フィールドに触れることで初期化を保証
        @SuppressWarnings("unused")
        final Object unused = new Object[]{
                SMALL_WOOD_PROPELLER, SMALL_METAL_PROPELLER,
                MEDIUM_WOOD_PROPELLER, MEDIUM_METAL_PROPELLER,
                LARGE_WOOD_PROPELLER, LARGE_METAL_PROPELLER,
                PROPELLER_DUMMY
        };
    }

    /**
     * 指定した仕様に対応するブロックエントリを取得する。
     *
     * @param spec プロペラ仕様
     * @return ブロックエントリ
     */
    public static BlockEntry<APPropellerBlock> getEntry(final PropellerSpec spec) {
        if (spec.size() == PropellerSize.SMALL && spec.material() == PropellerMaterial.WOOD) {
            return SMALL_WOOD_PROPELLER;
        }
        if (spec.size() == PropellerSize.SMALL && spec.material() == PropellerMaterial.METAL) {
            return SMALL_METAL_PROPELLER;
        }
        if (spec.size() == PropellerSize.MEDIUM && spec.material() == PropellerMaterial.WOOD) {
            return MEDIUM_WOOD_PROPELLER;
        }
        if (spec.size() == PropellerSize.MEDIUM && spec.material() == PropellerMaterial.METAL) {
            return MEDIUM_METAL_PROPELLER;
        }
        if (spec.size() == PropellerSize.LARGE && spec.material() == PropellerMaterial.WOOD) {
            return LARGE_WOOD_PROPELLER;
        }
        if (spec.size() == PropellerSize.LARGE && spec.material() == PropellerMaterial.METAL) {
            return LARGE_METAL_PROPELLER;
        }
        throw new IllegalArgumentException("不明なプロペラ仕様: " + spec);
    }

    /**
     * DUMMY ブロックのデフォルト BlockState を取得する。
     *
     * <p>Phase 6B では {@link PropellerAssemblyManager#create2x2} から呼ばれ、
     * DUMMY ブロックの設置に使用される。
     *
     * @return DUMMY ブロックの BlockState
     */
    public static BlockState getDummyBlockState() {
        return PROPELLER_DUMMY.getDefaultState();
    }
}
