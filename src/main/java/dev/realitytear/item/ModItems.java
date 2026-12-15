package dev.realitytear.item;

import dev.realitytear.RealityTear;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class ModItems {

    public static final List<Item> ALL = new ArrayList<>();

    public static Item RIFT_SHARD;
    public static Item BOTTLED_STATIC;
    public static Item FRACTURE_DUST;
    public static Item RESONANT_SHARD;
    public static Item SEAM_LENS;
    public static Item TEAR_KEY;
    public static Item SEAM_CORE;
    public static Item SHARD_OF_THE_REAL;

    private ModItems() {
    }

    static Text gray(String s) {
        return Text.literal(s).styled(st -> st.withItalic(false).withColor(Formatting.GRAY));
    }

    static Text colored(String s, int rgb) {
        return Text.literal(s).styled(st -> st.withItalic(false).withColor(rgb));
    }

    static Text whisper(String s) {
        return Text.literal(s).styled(st -> st.withItalic(true).withColor(0xB98CFF));
    }

    private static Item register(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, RealityTear.id(name));
        Item item = factory.apply(settings.registryKey(key));
        Registry.register(Registries.ITEM, key, item);
        ALL.add(item);
        return item;
    }

    private static LoreComponent lore(Text... lines) {
        return new LoreComponent(List.of(lines));
    }

    private static final Text STUDY = colored("Right-click to study it.", 0xFFFFFF);

    public static void init() {
        RIFT_SHARD = register("rift_shard", s -> new StudyItem(s, "shard"), new Item.Settings().rarity(Rarity.UNCOMMON)
                .component(DataComponentTypes.LORE, lore(whisper("Residue from the tear. It hums."), STUDY)));
        BOTTLED_STATIC = register("bottled_static", s -> new StudyItem(s, "static"), new Item.Settings().rarity(Rarity.UNCOMMON).maxCount(16)
                .component(DataComponentTypes.LORE, lore(whisper("Collected from a Reality Scar. It crackles."), STUDY)));
        FRACTURE_DUST = register("fracture_dust", s -> new StudyItem(s, "dust"), new Item.Settings()
                .component(DataComponentTypes.LORE, lore(whisper("Ground-up reality. Every grain is a tiny cube."), STUDY)));
        RESONANT_SHARD = register("resonant_shard", s -> new StudyItem(s, "resonant"), new Item.Settings().rarity(Rarity.RARE)
                .component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)
                .component(DataComponentTypes.LORE, lore(whisper("A Rift Shard tuned to the seam's frequency."), STUDY)));
        SEAM_LENS = register("seam_lens", SeamLensItem::new, new Item.Settings().rarity(Rarity.RARE).maxCount(1)
                .component(DataComponentTypes.LORE, lore(whisper("Shows where reality is stitched together."),
                        gray("Right-click: points toward the seam."),
                        gray("Use it near a Reality Scar to see what happened."))));
        TEAR_KEY = register("tear_key", Item::new, new Item.Settings().rarity(Rarity.EPIC).maxCount(1).fireproof()
                .component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)
                .component(DataComponentTypes.LORE, lore(whisper("A key cut from the tear itself."),
                        gray("Use it on a Rift Anchor with 4 Seam Pylons"),
                        gray("around it, near a Reality Scar."))));
        SEAM_CORE = register("seam_core", Item::new, new Item.Settings().rarity(Rarity.EPIC).maxCount(4).fireproof()
                .component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)
                .component(DataComponentTypes.LORE, lore(whisper("One of the four stitches holding the Fracture together."),
                        gray("Bring all four to the Seam Heart."))));
        SHARD_OF_THE_REAL = register("shard_of_the_real", Item::new, new Item.Settings().rarity(Rarity.EPIC).maxCount(1).fireproof()
                .component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)
                .component(DataComponentTypes.LORE, lore(colored("Proof that you escaped.", 0xFFF2B0),
                        whisper("Probably."))));
    }

    /** After blocks are registered, so their items show up in the tab too. */
    public static void initGroup() {
        Registry.register(Registries.ITEM_GROUP, RealityTear.id("main"), FabricItemGroup.builder()
                .icon(() -> new ItemStack(RIFT_SHARD))
                .displayName(Text.literal("Reality Tear"))
                .entries((context, entries) -> {
                    for (Item item : ALL) entries.add(item);
                })
                .build());
    }

    public static ItemStack stack(Item item, int count) {
        return new ItemStack(item, count);
    }
}
