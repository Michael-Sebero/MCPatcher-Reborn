package com.michaelsebero.mcpatcher.random;

import com.michaelsebero.mcpatcher.util.FieldRef;
import net.minecraft.client.Minecraft;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Villager profession and career. The career is not sent to clients, so it is read from the
 * integrated server in single player and reported as 0 (unknown) on multiplayer servers.
 */
public final class Villagers {

    static final String[] PROFESSIONS = {"farmer", "librarian", "priest", "smith", "butcher", "nitwit"};

    private static final FieldRef CAREER = new FieldRef(EntityVillager.class, "careerId", "field_175563_bv");

    private Villagers() {
    }

    static int profession(EntityVillager villager) {
        return villager.getProfession();
    }

    static int career(EntityVillager villager) {
        Minecraft mc = Minecraft.getMinecraft();
        IntegratedServer server = mc.getIntegratedServer();
        if (server == null || villager.world == null) {
            return 0;
        }
        WorldServer world = server.getWorld(villager.dimension);
        if (world == null) {
            return 0;
        }
        Entity serverEntity = world.getEntityFromUuid(villager.getUniqueID());
        if (!(serverEntity instanceof EntityVillager)) {
            return 0;
        }
        Object career = CAREER.get(serverEntity);
        return career instanceof Integer ? (Integer) career : 0;
    }

    /** @return the profession index of a name ({@code smith} and {@code blacksmith} are the same), or -1 */
    static int professionByName(String name) {
        String n = name.equals("blacksmith") ? "smith" : name;
        for (int i = 0; i < PROFESSIONS.length; i++) {
            if (PROFESSIONS[i].equals(n)) {
                return i;
            }
        }
        try {
            return Integer.parseInt(n);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    @Nullable
    public static int[][] parse(@Nullable String value) {
        String[] tokens = value == null ? new String[0] : value.trim().split("\\s+");
        if (tokens.length == 0 || tokens[0].isEmpty()) {
            return null;
        }
        int[][] out = new int[tokens.length][];
        for (int i = 0; i < tokens.length; i++) {
            String token = tokens[i].toLowerCase(Locale.ROOT);
            int colon = token.indexOf(':');
            String professionName = colon < 0 ? token : token.substring(0, colon);
            int profession = Villagers.professionByName(professionName);
            if (profession < 0) {
                MCPLog.warn("Unknown villager profession '{}'", professionName);
            }
            int[] careers = colon < 0 ? null : Parse.intList(token.substring(colon + 1).replace(',', ' '));
            int[] entry = new int[1 + (careers == null ? 0 : careers.length)];
            entry[0] = profession;
            if (careers != null) {
                System.arraycopy(careers, 0, entry, 1, careers.length);
            }
            out[i] = entry;
        }
        return out;
    }

    public static boolean matches(int[][] professions, @Nullable Entity living) {
        if (!(living instanceof EntityVillager)) {
            return false;
        }
        EntityVillager villager = (EntityVillager) living;
        int profession = Villagers.profession(villager);
        int career = -1;
        for (int[] entry : professions) {
            if (entry[0] != profession) {
                continue;
            }
            if (entry.length == 1) {
                return true;
            }
            if (career < 0) {
                career = Villagers.career(villager);
            }
            for (int i = 1; i < entry.length; i++) {
                if (entry[i] == career) {
                    return true;
                }
            }
        }
        return false;
    }

}
