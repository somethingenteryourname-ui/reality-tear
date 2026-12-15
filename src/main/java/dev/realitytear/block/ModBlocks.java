package dev.realitytear.block;

import dev.realitytear.RealityTear;
import dev.realitytear.item.ModItems;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Rarity;

import java.util.function.Function;

public final class ModBlocks {

    public static Block REALITY_SCAR;
    public static Block FRACTURED_STONE;
    public static Block GLITCH_BLOCK;
    public static Block RIFT_ANCHOR;
    public static Block SEAM_PYLON;
    public static Block CORE_PEDESTAL;
    public static Block SEAM_HEART;

    private ModBlocks() {
    }

    private static Block register(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings,
                                  Rarity rarity, boolean fireproof) {
        RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, RealityTear.id(name));
        Block block = Registry.register(Registries.BLOCK, key, factory.apply(settings.registryKey(key)));
        RegistryKey<Item> itemKey = RegistryKey.of(RegistryKeys.ITEM, RealityTear.id(name));
        Item.Settings is = new Item.Settings().registryKey(itemKey).useBlockPrefixedTranslationKey().rarity(rarity);
        if (fireproof) is = is.fireproof();
        Item item = Registry.register(Registries.ITEM, itemKey, new BlockItem(block, is));
        ModItems.ALL.add(item);
        return block;
    }

    public static void init() {
        REALITY_SCAR = register("reality_scar", RealityScarBlock::new, AbstractBlock.Settings.create()
                .mapColor(MapColor.PURPLE).strength(-1f, 3600000f).dropsNothing().ticksRandomly()
                .luminance(s -> 10).sounds(BlockSoundGroup.AMETHYST_BLOCK), Rarity.EPIC, true);
        FRACTURED_STONE = register("fractured_stone", Block::new, AbstractBlock.Settings.create()
                .mapColor(MapColor.TERRACOTTA_PURPLE).strength(2.5f, 6f).requiresTool()
                .luminance(s -> 3).sounds(BlockSoundGroup.DEEPSLATE), Rarity.UNCOMMON, false);
        GLITCH_BLOCK = register("glitch_block", GlitchBlock::new, AbstractBlock.Settings.create()
                .mapColor(MapColor.MAGENTA).strength(1.5f, 6f)
                .luminance(s -> 13).sounds(BlockSoundGroup.AMETHYST_BLOCK), Rarity.UNCOMMON, false);
        RIFT_ANCHOR = register("rift_anchor", RiftAnchorBlock::new, AbstractBlock.Settings.create()
                .mapColor(MapColor.BLACK).strength(30f, 1200f).requiresTool()
                .luminance(s -> s.get(RiftAnchorBlock.OPEN) ? 15 : 6).sounds(BlockSoundGroup.NETHERITE), Rarity.EPIC, true);
        SEAM_PYLON = register("seam_pylon", SeamPylonBlock::new, AbstractBlock.Settings.create()
                .mapColor(MapColor.BLACK).strength(8f, 1200f).requiresTool().nonOpaque()
                .luminance(s -> s.get(SeamPylonBlock.LIT) ? 14 : 4).sounds(BlockSoundGroup.AMETHYST_BLOCK), Rarity.RARE, true);
        CORE_PEDESTAL = register("core_pedestal", CorePedestalBlock::new, AbstractBlock.Settings.create()
                .mapColor(MapColor.PURPLE).strength(-1f, 3600000f).dropsNothing().nonOpaque()
                .luminance(s -> s.get(CorePedestalBlock.HAS_CORE) ? 15 : 5).sounds(BlockSoundGroup.AMETHYST_BLOCK), Rarity.EPIC, true);
        SEAM_HEART = register("seam_heart", SeamHeartBlock::new, AbstractBlock.Settings.create()
                .mapColor(MapColor.WHITE).strength(-1f, 3600000f).dropsNothing()
                .luminance(s -> 15).sounds(BlockSoundGroup.AMETHYST_BLOCK), Rarity.EPIC, true);
    }
}
