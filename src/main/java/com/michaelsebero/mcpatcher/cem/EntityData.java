package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.cem.core.anim.EntityDataSource;
import com.michaelsebero.mcpatcher.cem.core.anim.EntityVariable;
import com.michaelsebero.mcpatcher.cem.core.anim.RenderParameter;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;

import net.minecraft.entity.monster.AbstractSkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityVex;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/** Reads entity state variables and render parameters from the {@link RenderContext} (spec 7.4). */
public final class EntityData implements EntityDataSource {

    public static final EntityData INSTANCE = new EntityData();

    private static final float MODEL_SCALE = 0.0625F;

    private EntityData() {
    }

    /** {@code var.*} values are kept per entity. */
    @Override
    public Object variableScope() {
        return RenderContext.getEntity();
    }

    @Override
    public float getEntityVariable(EntityVariable variable) {
        Float global = getGlobalVariable(variable);
        if (global != null) {
            return global;
        }
        EntityLivingBase e = RenderContext.getEntity();
        if (e == null) {
            return 0.0F;
        }
        float pt = RenderContext.getPartialTicks();
        switch (variable) {
            case IS_ON_GROUND:
                return bool(e.onGround);
            case IS_IN_WATER:
                return bool(e.isInWater());
            case IS_IN_LAVA:
                return bool(e.isInLava());
            case IS_CHILD:
                return bool(e.isChild());
            case IS_SNEAKING:
                return bool(e.isSneaking());
            case IS_SPRINTING:
                return bool(e.isSprinting());
            case IS_RIDING:
                return bool(e.isRiding());
            case IS_RIDDEN:
                return bool(e.isBeingRidden());
            case IS_BURNING:
                return bool(e.isBurning());
            case IS_ALIVE:
                return bool(e.isEntityAlive());
            case IS_GLOWING:
                return bool(e.isGlowing());
            case IS_INVISIBLE:
                return bool(e.isInvisible());
            case IS_ON_LADDER:
                return bool(e.isOnLadder());
            case IS_FLYING:
                return bool(e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.isFlying);
            case IS_HURT:
                return bool(e.hurtTime > 0);
            case HURT_TIME:
                return e.hurtTime;
            case HURT_PROGRESS:
                return e.hurtTime > 0 && e.maxHurtTime > 0 ? (float) e.hurtTime / e.maxHurtTime : 0.0F;
            case SWING_PROGRESS:
                return e.getSwingProgress(RenderContext.getPartialTicks());
            case MOVE_FORWARD:
                return e.moveForward;
            case MOVE_STRAFING:
                return e.moveStrafing;
            case HEALTH:
                return e.getHealth();
            case MAX_HEALTH:
                return e.getMaxHealth();
            case POS_X:
                return (float) e.posX;
            case POS_Y:
                return (float) e.posY;
            case POS_Z:
                return (float) e.posZ;
            case DIMENSION:
                return e.dimension;
            case ID:
                return Math.abs(e.getUniqueID().hashCode()) % 10000;
            case DEATH_TIME:
                return e.deathTime;
            case ROT_X:
                return (float) Math.toRadians(e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt);
            case ROT_Y:
                return (float) Math.toRadians(interpolateAngle(e.prevRenderYawOffset, e.renderYawOffset, pt));
            case DISTANCE: {
                Entity view = Minecraft.getMinecraft().getRenderViewEntity();
                return view == null ? 0.0F : e.getDistance(view);
            }
            case HEIGHT_ABOVE_GROUND:
                return heightAboveGround(e);
            case FLUID_DEPTH:
                return fluidDepth(e, -1) + fluidDepth(e, 1);
            case FLUID_DEPTH_DOWN:
                return fluidDepth(e, -1);
            case FLUID_DEPTH_UP:
                return fluidDepth(e, 1);
            case IS_AGGRESSIVE:
                return bool(isAggressive(e));
            case IS_TAMED:
                return bool(e instanceof EntityTameable ? ((EntityTameable) e).isTamed()
                        : e instanceof AbstractHorse && ((AbstractHorse) e).isTame());
            case IS_SITTING:
                return bool(e instanceof EntityTameable && ((EntityTameable) e).isSitting());
            case IS_WET:
                return bool(e.isWet());
            case IS_CLIMBING:
                return bool(e.isOnLadder() || e instanceof EntitySpider && ((EntitySpider) e).isBesideClimbableBlock());
            case IS_BLOCKING:
                return bool(e.isActiveItemStackBlocking());
            case IS_JUMPING:
                return bool(!e.onGround && !e.isInWater() && !e.isInLava() && e.posY > e.prevPosY);
            case IS_RIGHT_HANDED:
                return bool(e.getPrimaryHand() == EnumHandSide.RIGHT);
            case IS_SWINGING_RIGHT_ARM:
                return bool(e.isSwingInProgress && handSide(e, e.swingingHand) == EnumHandSide.RIGHT);
            case IS_SWINGING_LEFT_ARM:
                return bool(e.isSwingInProgress && handSide(e, e.swingingHand) == EnumHandSide.LEFT);
            case IS_USING_ITEM:
                return bool(e.isHandActive());
            case IS_HOLDING_ITEM_RIGHT:
                return bool(!e.getHeldItem(hand(e, EnumHandSide.RIGHT)).isEmpty());
            case IS_HOLDING_ITEM_LEFT:
                return bool(!e.getHeldItem(hand(e, EnumHandSide.LEFT)).isEmpty());
            case IS_FIRST_PERSON_HAND:
                return bool(RenderContext.isFirstPersonHand());
            case IS_HOVERED:
                return bool(Minecraft.getMinecraft().pointedEntity == e);
            default:
                // is_in_hand, is_in_gui, is_on_shoulder and the other states 1.12 has no equivalent for
                return 0.0F;
        }
    }

    /** Values that do not depend on the entity; {@code null} for entity values. */
    private static Float getGlobalVariable(EntityVariable variable) {
        Minecraft mc = Minecraft.getMinecraft();
        float pt = mc.getRenderPartialTicks();
        EntityPlayer player = mc.player;
        World world = mc.world;
        switch (variable) {
            case FRAME_TIME:
                return mc.isGamePaused() ? 1.0E-9F : RenderContext.getFrameTime();
            case FRAME_COUNTER:
                return (float) RenderContext.getFrameCounter();
            case DAY_TIME:
                return world == null ? 0.0F : (world.getWorldTime() % 24000L) + pt;
            case DAY_COUNT:
                return world == null ? 0.0F : (float) (world.getWorldTime() / 24000L);
            case PLAYER_POS_X:
                return player == null ? 0.0F : (float) (player.prevPosX + (player.posX - player.prevPosX) * pt);
            case PLAYER_POS_Y:
                return player == null ? 0.0F : (float) (player.prevPosY + (player.posY - player.prevPosY) * pt);
            case PLAYER_POS_Z:
                return player == null ? 0.0F : (float) (player.prevPosZ + (player.posZ - player.prevPosZ) * pt);
            case PLAYER_ROT_X:
                return player == null ? 0.0F
                        : (float) Math.toRadians(player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * pt);
            case PLAYER_ROT_Y:
                return player == null ? 0.0F
                        : (float) Math.toRadians(interpolateAngle(player.prevRotationYaw, player.rotationYaw, pt));
            case RULE_INDEX:
                return (float) ModelAnimator.currentRuleIndex();
            case IS_PAUSED:
                return bool(mc.isGamePaused());
            case IS_PLAYER_FIRST_PERSON:
                return bool(mc.gameSettings.thirdPersonView == 0);
            case IS_PLAYER_THIRD_PERSON:
                return bool(mc.gameSettings.thirdPersonView == 1);
            case IS_PLAYER_THIRD_PERSON_REVERSED:
                return bool(mc.gameSettings.thirdPersonView == 2);
            default:
                return null;
        }
    }

    private static boolean isAggressive(EntityLivingBase e) {
        if (e instanceof EntityWolf && ((EntityWolf) e).isAngry()) {
            return true;
        }
        if (e instanceof EntityZombie && ((EntityZombie) e).isArmsRaised()) {
            return true;
        }
        if (e instanceof AbstractSkeleton && ((AbstractSkeleton) e).isSwingingArms()) {
            return true;
        }
        if (e instanceof EntityVex && ((EntityVex) e).isCharging()) {
            return true;
        }
        return e instanceof EntityLiving && ((EntityLiving) e).getAttackTarget() != null;
    }

    private static EnumHandSide handSide(EntityLivingBase e, EnumHand hand) {
        EnumHandSide primary = e.getPrimaryHand();
        return hand == EnumHand.OFF_HAND ? primary.opposite() : primary;
    }

    private static EnumHand hand(EntityLivingBase e, EnumHandSide side) {
        return e.getPrimaryHand() == side ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
    }

    /** Distance from the entity's feet down to the top of the first solid block below. */
    private static float heightAboveGround(EntityLivingBase e) {
        World world = e.world;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(MathHelper.floor(e.posX),
                MathHelper.floor(e.posY), MathHelper.floor(e.posZ));
        for (int y = pos.getY(); y >= 0 && pos.getY() - y < 256; y--) {
            pos.setY(y);
            IBlockState state = world.getBlockState(pos);
            AxisAlignedBB box = state.getCollisionBoundingBox(world, pos);
            if (box != null && box != net.minecraft.block.Block.NULL_AABB) {
                double top = y + box.maxY;
                if (top <= e.posY + 1.0E-3) {
                    return (float) Math.max(0.0, e.posY - top);
                }
            }
        }
        return (float) e.posY;
    }

    /** Liquid blocks counted from the entity's position downward ({@code -1}) or upward ({@code 1}). */
    private static float fluidDepth(EntityLivingBase e, int direction) {
        if (!e.isInWater() && !e.isInLava()) {
            return 0.0F;
        }
        World world = e.world;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(MathHelper.floor(e.posX),
                MathHelper.floor(e.posY), MathHelper.floor(e.posZ));
        int depth = 0;
        for (int step = 1; step <= 64; step++) {
            pos.setY(MathHelper.floor(e.posY) + step * direction);
            if (pos.getY() < 0 || pos.getY() > 255) {
                break;
            }
            Material material = world.getBlockState(pos).getMaterial();
            if (!material.isLiquid()) {
                break;
            }
            depth++;
        }
        return depth;
    }

    /** The same values {@code RenderLivingBase} passes to {@code setRotationAngles} in 1.12. */
    @Override
    public float getRenderParameter(RenderParameter parameter) {
        if (parameter == RenderParameter.SCALE) {
            return MODEL_SCALE;
        }
        EntityLivingBase e = RenderContext.getEntity();
        // vanilla poses the first-person arm with all parameters 0
        if (e == null || RenderContext.isFirstPersonHand()) {
            return 0.0F;
        }
        float pt = RenderContext.getPartialTicks();
        switch (parameter) {
            case LIMB_SWING: {
                float swing = e.limbSwing - e.limbSwingAmount * (1.0F - pt);
                return e.isChild() ? swing * 3.0F : swing;
            }
            case LIMB_SPEED:
                return Math.min(1.0F, e.prevLimbSwingAmount + (e.limbSwingAmount - e.prevLimbSwingAmount) * pt);
            case AGE:
                return e.ticksExisted + pt;
            case HEAD_YAW: {
                float head = interpolateAngle(e.prevRotationYawHead, e.rotationYawHead, pt);
                float body = interpolateAngle(e.prevRenderYawOffset, e.renderYawOffset, pt);
                return wrapDegrees(head - body);
            }
            case HEAD_PITCH:
                return e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt;
            default:
                return 0.0F;
        }
    }

    private static float bool(boolean value) {
        return value ? 1.0F : 0.0F;
    }

    /** Interpolates along the shortest arc, like {@code RenderLivingBase.interpolateRotation}. */
    private static float interpolateAngle(float previous, float current, float partialTicks) {
        return previous + wrapDegrees(current - previous) * partialTicks;
    }

    /** Wraps an angle in degrees to [-180, 180). */
    private static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0F;
        if (wrapped >= 180.0F) {
            wrapped -= 360.0F;
        }
        if (wrapped < -180.0F) {
            wrapped += 360.0F;
        }
        return wrapped;
    }
}
