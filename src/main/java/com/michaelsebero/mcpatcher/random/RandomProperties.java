package com.michaelsebero.mcpatcher.random;

import com.michaelsebero.mcpatcher.util.MCPLog;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/**
 * The parsed rules of one random-variant properties file. The first matching rule picks the
 * variant; with no match the default (variant 1) is used.
 */
public final class RandomProperties {

    public static final String[] TEXTURE_KEYS = {"textures", "skins"};
    public static final String[] SOUND_KEYS = {"sounds"};
    public static final String[] MODEL_KEYS = {"models"};

    private final List<RandomRule> rules;

    private RandomProperties(List<RandomRule> rules) {
        this.rules = rules;
    }

    /** @return the rules, or {@code null} if the file has none */
    @Nullable
    public static RandomProperties parse(Properties properties, String[] listKeys, String file) {
        List<Integer> indices = new ArrayList<>();
        for (String key : properties.stringPropertyNames()) {
            for (String listKey : listKeys) {
                if (key.startsWith(listKey + ".")) {
                    try {
                        indices.add(Integer.parseInt(key.substring(listKey.length() + 1)));
                    } catch (NumberFormatException e) {
                        MCPLog.warn("{}: invalid rule key '{}'", file, key);
                    }
                }
            }
        }
        Collections.sort(indices);
        List<RandomRule> rules = new ArrayList<>();
        int previous = Integer.MIN_VALUE;
        for (int index : indices) {
            if (index == previous) {
                continue;
            }
            previous = index;
            RandomRule rule = RandomRule.parse(properties, index, listKeys, file);
            if (rule != null) {
                rules.add(rule);
            }
        }
        if (rules.isEmpty()) {
            MCPLog.warn("{}: no valid rules", file);
            return null;
        }
        return new RandomProperties(rules);
    }

    public List<RandomRule> getRules() {
        return rules;
    }

    /** @return the matching rule, or {@code null} */
    @Nullable
    public RandomRule match(Subject subject) {
        for (RandomRule rule : rules) {
            if (rule.matches(subject)) {
                return rule;
            }
        }
        return null;
    }

    /** @return the selected variant number (1 = the default), never less than 1 */
    public int select(Subject subject) {
        RandomRule rule = match(subject);
        return rule == null ? 1 : Math.max(1, rule.select(subject));
    }
}
