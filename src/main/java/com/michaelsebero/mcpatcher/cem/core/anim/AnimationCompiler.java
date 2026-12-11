package com.michaelsebero.mcpatcher.cem.core.anim;

import com.michaelsebero.mcpatcher.cem.core.ContentLog;
import com.michaelsebero.mcpatcher.cem.core.expr.Expression;
import com.michaelsebero.mcpatcher.cem.core.expr.ExpressionException;
import com.michaelsebero.mcpatcher.cem.core.expr.ExpressionParser;
import com.michaelsebero.mcpatcher.cem.core.expr.MutableFloatVariable;
import com.michaelsebero.mcpatcher.cem.core.expr.TimeSource;
import com.michaelsebero.mcpatcher.cem.core.jem.AssignmentSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Binds the animation assignments of one {@code .jem} file to bones (spec 6.2, 6.3). A failing
 * assignment is warned about and dropped; the others are kept.
 */
public final class AnimationCompiler {

    private final BoneResolver bones;
    private final EntityDataSource data;
    private final TimeSource time;
    private final boolean renderParameters;
    private final ContentLog log;
    private final String file;
    private boolean warnedVanillaScale;
    /** {@code var.*}, {@code varb.*} and {@code render.*} values, shared by all entries of the file. */
    private final VariableStore modelVariables;

    /**
     * @param renderParameters {@code true} for entity adapters; block-entity adapters have no
     *                         render parameters
     */
    public AnimationCompiler(BoneResolver bones, EntityDataSource data, TimeSource time,
                             boolean renderParameters, ContentLog log, String file) {
        this.bones = bones;
        this.data = data;
        this.time = time;
        this.renderParameters = renderParameters;
        this.log = log;
        this.file = file;
        this.modelVariables = new VariableStore(data::variableScope);
    }

    /**
     * @param thisBone the entry's top custom bone
     * @param partBone the vanilla part the entry is attached to
     * @return the program, or {@code null} if no assignment survived
     */
    public AnimationProgram compile(List<AssignmentSource> sources, BoneNode thisBone, BoneNode partBone) {
        if (sources.isEmpty()) {
            return null;
        }
        AnimationVariables variables = new AnimationVariables(bones, thisBone, partBone, data,
                renderParameters, modelVariables);
        ExpressionParser parser = new ExpressionParser(variables, time);
        List<Assignment> assignments = new ArrayList<>();
        for (AssignmentSource source : sources) {
            Assignment assignment = compileOne(source, parser, variables, thisBone, partBone);
            if (assignment != null) {
                assignments.add(assignment);
            }
        }
        return assignments.isEmpty() ? null : new AnimationProgram(assignments);
    }

    private Assignment compileOne(AssignmentSource source, ExpressionParser parser,
                                  AnimationVariables variables, BoneNode thisBone, BoneNode partBone) {
        String target = source.getTarget();
        MutableFloatVariable stored = variables.resolveStored(target);
        if (stored != null) {
            Expression expression = parse(source, parser);
            return expression == null ? null : new Assignment(stored, expression, traceName(source));
        }
        BoneVariableName name = BoneVariableName.parse(target);
        if (name == null) {
            warn(target, "Invalid animation target, expected <bone>.<tx|ty|tz|rx|ry|rz|ox|oy|oz|sx|sy|sz>, var.<name>, varb.<name>, global_var.<name>, global_varb.<name> or render.<name>");
            return null;
        }
        BoneNode bone = bones.resolve(name.getBoneReference(), thisBone, partBone);
        if (bone == null) {
            warn(target, "Bone not found: " + name.getBoneReference());
            return null;
        }
        if (name.getAttribute().isScale() && !bone.hasScale()) {
            if (!warnedVanillaScale) {
                warnedVanillaScale = true;
                warn(target, "Vanilla parts have no scale; scale assignments to them are ignored");
            }
            return null;
        }
        Expression expression = parse(source, parser);
        return expression == null ? null : new Assignment(bone.getVariable(name.getAttribute()), expression, traceName(source));
    }

    private static final boolean TRACE_SOURCES = Boolean.getBoolean("mcpatcher.cemTraceSources");

    private static String traceName(AssignmentSource source) {
        return TRACE_SOURCES ? source.getTarget() + "{" + source.getExpression() + "}" : source.getTarget();
    }

    private Expression parse(AssignmentSource source, ExpressionParser parser) {
        try {
            return parser.parse(source.getExpression());
        } catch (ExpressionException e) {
            warn(source.getTarget(), "Invalid expression '" + source.getExpression() + "': " + e.getMessage());
            return null;
        }
    }

    private void warn(String target, String message) {
        log.warn(file, "Animation '" + target + "': " + message);
    }
}
