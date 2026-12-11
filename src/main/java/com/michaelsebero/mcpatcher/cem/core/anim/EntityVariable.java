package com.michaelsebero.mcpatcher.cem.core.anim;

import java.util.HashMap;
import java.util.Map;

/**
 * Entity state variables (spec 7.4), plus the frame, world and camera values Entity Model Features
 * adds. Entity values read 0 when no living entity is being rendered.
 */
public enum EntityVariable {
    IS_ON_GROUND("is_on_ground"),
    IS_IN_WATER("is_in_water"),
    IS_IN_LAVA("is_in_lava"),
    IS_CHILD("is_child"),
    IS_SNEAKING("is_sneaking"),
    IS_SPRINTING("is_sprinting"),
    IS_RIDING("is_riding"),
    IS_RIDDEN("is_ridden"),
    IS_BURNING("is_burning"),
    IS_ALIVE("is_alive"),
    IS_GLOWING("is_glowing"),
    IS_INVISIBLE("is_invisible"),
    IS_ON_LADDER("is_on_ladder"),
    IS_FLYING("is_flying"),
    IS_HURT("is_hurt"),
    HURT_TIME("hurt_time"),
    HURT_PROGRESS("hurt_progress"),
    SWING_PROGRESS("swing_progress"),
    MOVE_FORWARD("move_forward"),
    MOVE_STRAFING("move_strafing"),
    HEALTH("health"),
    MAX_HEALTH("max_health"),
    POS_X("pos_x"),
    POS_Y("pos_y"),
    POS_Z("pos_z"),
    DIMENSION("dimension"),
    // added by Entity Model Features and OptiFine 1.17+
    ID("id"),
    DEATH_TIME("death_time"),
    ANGER_TIME("anger_time"),
    ANGER_TIME_START("anger_time_start"),
    ROT_X("rot_x"),
    ROT_Y("rot_y"),
    DISTANCE("distance"),
    HEIGHT_ABOVE_GROUND("height_above_ground"),
    FLUID_DEPTH("fluid_depth"),
    FLUID_DEPTH_DOWN("fluid_depth_down"),
    FLUID_DEPTH_UP("fluid_depth_up"),
    IS_AGGRESSIVE("is_aggressive"),
    IS_TAMED("is_tamed"),
    IS_SITTING("is_sitting"),
    IS_WET("is_wet"),
    IS_IN_HAND("is_in_hand"),
    IS_IN_ITEM_FRAME("is_in_item_frame"),
    IS_IN_GUI("is_in_gui"),
    IS_IN_GROUND("is_in_ground"),
    IS_ON_HEAD("is_on_head"),
    IS_ON_SHOULDER("is_on_shoulder"),
    IS_CLIMBING("is_climbing"),
    IS_BLOCKING("is_blocking"),
    IS_CRAWLING("is_crawling"),
    IS_JUMPING("is_jumping"),
    IS_SWIMMING("is_swimming"),
    IS_RIGHT_HANDED("is_right_handed"),
    IS_SWINGING_RIGHT_ARM("is_swinging_right_arm"),
    IS_SWINGING_LEFT_ARM("is_swinging_left_arm"),
    IS_FIRST_PERSON_HAND("is_first_person_hand"),
    IS_USING_ITEM("is_using_item"),
    IS_HOLDING_ITEM_RIGHT("is_holding_item_right"),
    IS_HOLDING_ITEM_LEFT("is_holding_item_left"),
    IS_HOVERED("is_hovered"),
    FRAME_TIME("frame_time"),
    FRAME_COUNTER("frame_counter"),
    DAY_TIME("day_time"),
    DAY_COUNT("day_count"),
    PLAYER_POS_X("player_pos_x"),
    PLAYER_POS_Y("player_pos_y"),
    PLAYER_POS_Z("player_pos_z"),
    PLAYER_ROT_X("player_rot_x"),
    PLAYER_ROT_Y("player_rot_y"),
    RULE_INDEX("rule_index"),
    IS_PAUSED("is_paused"),
    IS_PLAYER_FIRST_PERSON("is_player_first_person"),
    IS_PLAYER_THIRD_PERSON("is_player_third_person"),
    IS_PLAYER_THIRD_PERSON_REVERSED("is_player_third_person_reversed");

    private static final Map<String, EntityVariable> BY_NAME = new HashMap<>();

    static {
        for (EntityVariable variable : values()) {
            BY_NAME.put(variable.variableName, variable);
        }
    }

    private final String variableName;

    EntityVariable(String variableName) {
        this.variableName = variableName;
    }

    public String getVariableName() {
        return variableName;
    }

    /** @return the variable with this expression name, or {@code null} */
    public static EntityVariable byName(String name) {
        return BY_NAME.get(name);
    }
}
