package com.michaelsebero.mcpatcher.cit;

import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.RangeList;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/** One {@code optifine/cit/**.properties} file. */
final class CitProperties {

    enum Type {
        ITEM, ENCHANTMENT, ARMOR, ELYTRA
    }

    final ResourceLocation file;
    final Type type;
    final Set<Item> items;
    /** Main texture file, or {@code null}. */
    final ResourceLocation texture;
    /** {@code texture.<name>} replacements by the original texture's base name. */
    final Map<String, ResourceLocation> textures;
    final RangeList damage;
    final boolean damagePercent;
    final int damageMask;
    final RangeList stackSize;
    final Set<Enchantment> enchantments;
    final RangeList enchantmentLevels;
    final List<NbtRule> nbt;
    final int weight;

    private CitProperties(ResourceLocation file, Type type, Set<Item> items, ResourceLocation texture,
                          Map<String, ResourceLocation> textures, Properties p) {
        this.file = file;
        this.type = type;
        this.items = items;
        this.texture = texture;
        this.textures = textures;
        String damageValue = p.getProperty("damage");
        this.damagePercent = damageValue != null && damageValue.contains("%");
        this.damage = RangeList.parse(damageValue == null ? null : damageValue.replace("%", ""));
        this.damageMask = Parse.integer(p.getProperty("damageMask"), 0);
        this.stackSize = RangeList.parse(p.getProperty("stackSize"));
        this.enchantments = parseEnchantments(p.getProperty("enchantmentIDs"), file);
        this.enchantmentLevels = RangeList.parse(p.getProperty("enchantmentLevels"));
        List<NbtRule> rules = new ArrayList<>();
        for (String key : p.stringPropertyNames()) {
            if (key.startsWith("nbt.")) {
                NbtRule rule = NbtRule.parse(key.substring(4), p.getProperty(key));
                if (rule != null) {
                    rules.add(rule);
                }
            }
        }
        this.nbt = rules;
        this.weight = Parse.integer(p.getProperty("weight"), 0);
        if (p.getProperty("model") != null) {
            MCPLog.warn("{}: 'model' is not supported yet; only textures are applied", file);
        }
    }

    @Nullable
    static CitProperties parse(ResourceLocation file, Properties p) {
        String typeValue = p.getProperty("type", "item").trim().toUpperCase(Locale.ROOT);
        Type type;
        try {
            type = Type.valueOf(typeValue);
        } catch (IllegalArgumentException e) {
            MCPLog.warn("{}: unknown type '{}'", file, typeValue);
            return null;
        }
        Set<Item> items = parseItems(p.getProperty("items", p.getProperty("matchItems")), file);
        if (type == Type.ELYTRA && items.isEmpty()) {
            Item elytra = Item.REGISTRY.getObject(new ResourceLocation("elytra"));
            if (elytra != null) {
                items.add(elytra);
            }
        }
        if (items.isEmpty() && type != Type.ENCHANTMENT) {
            MCPLog.warn("{}: no items", file);
            return null;
        }
        String name = Resources.baseName(file.getPath());
        ResourceLocation texture = null;
        String textureValue = p.getProperty("texture", p.getProperty("tile"));
        if (textureValue != null) {
            texture = textureFile(textureValue, file);
        } else if (Resources.exists(Resources.resolve(name, file, ".png"))) {
            texture = Resources.resolve(name, file, ".png");
        }
        Map<String, ResourceLocation> textures = new HashMap<>();
        for (String key : p.stringPropertyNames()) {
            if (key.startsWith("texture.")) {
                String original = key.substring(8);
                original = original.substring(original.lastIndexOf('/') + 1);
                if (original.endsWith(".png")) {
                    original = original.substring(0, original.length() - 4);
                }
                textures.put(original, textureFile(p.getProperty(key), file));
            }
        }
        if (texture == null && textures.isEmpty()) {
            MCPLog.warn("{}: no texture", file);
            return null;
        }
        return new CitProperties(file, type, items, texture, textures, p);
    }

    private static ResourceLocation textureFile(String value, ResourceLocation file) {
        String v = value.trim();
        if (v.indexOf(':') < 0 && v.indexOf('/') > 0 && !v.startsWith("textures/") && !v.startsWith("optifine/")
                && !v.startsWith("mcpatcher/") && !v.startsWith("./") && !v.startsWith("~/")) {
            v = "textures/" + v;
        }
        return Resources.resolve(v, file, ".png");
    }

    private static Set<Item> parseItems(@Nullable String value, ResourceLocation file) {
        Set<Item> items = new HashSet<>();
        for (String token : Parse.tokens(value)) {
            Item item = null;
            if (token.matches("[0-9]+")) {
                item = Item.getItemById(Integer.parseInt(token));
            } else {
                ResourceLocation id = new ResourceLocation(token);
                if (Item.REGISTRY.containsKey(id)) {
                    item = Item.REGISTRY.getObject(id);
                }
            }
            if (item == null) {
                MCPLog.warn("{}: unknown item '{}'", file, token);
            } else {
                items.add(item);
            }
        }
        return items;
    }

    @Nullable
    private static Set<Enchantment> parseEnchantments(@Nullable String value, ResourceLocation file) {
        String[] tokens = Parse.tokens(value);
        if (tokens.length == 0) {
            return null;
        }
        Set<Enchantment> out = new HashSet<>();
        for (String token : tokens) {
            Enchantment enchantment = token.matches("[0-9]+")
                    ? Enchantment.getEnchantmentByID(Integer.parseInt(token))
                    : Enchantment.getEnchantmentByLocation(token.indexOf(':') < 0 ? "minecraft:" + token : token);
            if (enchantment == null) {
                MCPLog.warn("{}: unknown enchantment '{}'", file, token);
            } else {
                out.add(enchantment);
            }
        }
        return out;
    }

    boolean matches(ItemStack stack) {
        if (!items.isEmpty() && !items.contains(stack.getItem())) {
            return false;
        }
        if (damage != null) {
            int value = stack.getItemDamage();
            if (damageMask != 0) {
                value &= damageMask;
            }
            if (damagePercent) {
                int max = stack.getMaxDamage();
                if (max <= 0) {
                    return false;
                }
                value = value * 100 / max;
            }
            if (!damage.contains(value)) {
                return false;
            }
        }
        if (stackSize != null && !stackSize.contains(stack.getCount())) {
            return false;
        }
        if (enchantments != null || enchantmentLevels != null) {
            Map<Enchantment, Integer> present = EnchantmentHelper.getEnchantments(stack);
            boolean found = false;
            for (Map.Entry<Enchantment, Integer> entry : present.entrySet()) {
                if (enchantments != null && !enchantments.contains(entry.getKey())) {
                    continue;
                }
                if (enchantmentLevels != null && !enchantmentLevels.contains(entry.getValue())) {
                    continue;
                }
                found = true;
                break;
            }
            if (!found) {
                return false;
            }
        }
        for (NbtRule rule : nbt) {
            if (!rule.matches(stack.getTagCompound())) {
                return false;
            }
        }
        return true;
    }

    /** @return the replacement for a texture with this base name, or the main texture */
    @Nullable
    ResourceLocation textureFor(String originalBaseName) {
        ResourceLocation specific = textures.get(originalBaseName);
        return specific != null ? specific : texture;
    }
}
