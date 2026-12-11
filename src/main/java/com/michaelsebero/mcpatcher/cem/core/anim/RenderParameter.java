package com.michaelsebero.mcpatcher.cem.core.anim;

import java.util.HashMap;
import java.util.Map;

/** Per-frame render parameters of the entity being rendered (spec 7.4); entity adapters only. */
public enum RenderParameter {
    LIMB_SWING("limb_swing"),
    LIMB_SPEED("limb_speed"),
    AGE("age"),
    HEAD_YAW("head_yaw"),
    HEAD_PITCH("head_pitch"),
    SCALE("scale");

    private static final Map<String, RenderParameter> BY_NAME = new HashMap<>();

    static {
        for (RenderParameter parameter : values()) {
            BY_NAME.put(parameter.parameterName, parameter);
        }
    }

    private final String parameterName;

    RenderParameter(String parameterName) {
        this.parameterName = parameterName;
    }

    public String getParameterName() {
        return parameterName;
    }

    /** @return the parameter with this expression name, or {@code null} */
    public static RenderParameter byName(String name) {
        return BY_NAME.get(name);
    }
}
