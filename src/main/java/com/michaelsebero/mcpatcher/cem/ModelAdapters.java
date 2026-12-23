package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.util.FieldRef;
import com.michaelsebero.mcpatcher.util.Reflect;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.tileentity.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLeashKnot;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.item.*;
import net.minecraft.entity.monster.*;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.projectile.EntityEvokerFangs;
import net.minecraft.entity.projectile.EntityShulkerBullet;
import net.minecraft.entity.projectile.EntityWitherSkull;
import net.minecraft.tileentity.*;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** The adapter table of spec 9, in registration order (entities first, then block entities). */
public final class ModelAdapters {

    private static final Map<String, ModelAdapter> ADAPTERS = new LinkedHashMap<>();

    static {
        registerEntities();
        registerPlayers();
        // after the main models, whose renderers the armor models go into
        registerArmor();
        registerBlockEntities();
    }

    private ModelAdapters() {
    }

    /** @return all adapters in registration order */
    public static Collection<ModelAdapter> all() {
        return Collections.unmodifiableCollection(ADAPTERS.values());
    }

    /** @return the adapter with this name, or {@code null} */
    public static ModelAdapter get(String name) {
        return ADAPTERS.get(name);
    }

    private static void register(ModelAdapter adapter) {
        if (ADAPTERS.put(adapter.getName(), adapter) != null) {
            CemLog.LOG.warn("Duplicate model adapter name '{}'; the last registration wins", adapter.getName());
        }
    }

    // ------------------------------------------------------------------ entities

    private static void registerEntities() {
        entity("armor_stand", EntityArmorStand.class, 0.0F, ModelArmorStand.class, ModelArmorStand::new)
                .with(ModelAdapters::biped)
                .part("right", m -> m.standRightSide)
                .part("left", m -> m.standLeftSide)
                .part("waist", m -> m.standWaist)
                .part("base", m -> m.standBase)
                .renderer(entityRenderer(RenderArmorStand::new), Installers.MAIN);
        entity("bat", EntityBat.class, 0.25F, ModelBat.class, ModelBat::new)
                .field("head", "batHead", "field_82895_a")
                .field("body", "batBody", "field_82893_b")
                .field("right_wing", "batRightWing", "field_82894_c")
                .field("left_wing", "batLeftWing", "field_82891_d")
                .field("outer_right_wing", "batOuterRightWing", "field_82892_e")
                .field("outer_left_wing", "batOuterLeftWing", "field_82890_f")
                .virtual("right_ear", "head")
                .virtual("left_ear", "head")
                .virtual("feet", "body")
                .renderer(entityRenderer(RenderBat::new), Installers.MAIN);
        entity("blaze", EntityBlaze.class, 0.5F, ModelBlaze.class, ModelBlaze::new)
                .field("head", "blazeHead", "field_78105_b")
                .indexedField("stick", "blazeSticks", "field_78106_a")
                .renderer(entityRenderer(RenderBlaze::new), Installers.MAIN);
        entity("boat", EntityBoat.class, 0.5F, ModelBoat.class, ModelBoat::new)
                .arrayElement("bottom", "boatSides", "field_78103_a", 0)
                .arrayElement("back", "boatSides", "field_78103_a", 1)
                .arrayElement("front", "boatSides", "field_78103_a", 2)
                .arrayElement("right", "boatSides", "field_78103_a", 3)
                .arrayElement("left", "boatSides", "field_78103_a", 4)
                .arrayElement("paddle_left", "paddles", "field_187057_b", 0)
                .arrayElement("paddle_right", "paddles", "field_187057_b", 1)
                .field("bottom_no_water", "noWater", "field_187058_c")
                .renderer(entityRenderer(RenderBoat::new),
                        Installers.field(RenderBoat.class, "modelBoat", "field_76998_a"));
        entity("cave_spider", EntityCaveSpider.class, 0.7F, ModelSpider.class, ModelSpider::new)
                .with(ModelAdapters::spider)
                .renderer(entityRenderer(RenderCaveSpider::new), Installers.MAIN);
        entity("chicken", EntityChicken.class, 0.3F, ModelChicken.class, ModelChicken::new)
                .part("head", m -> m.head)
                .part("body", m -> m.body)
                .part("right_leg", m -> m.rightLeg)
                .part("left_leg", m -> m.leftLeg)
                .part("right_wing", m -> m.rightWing)
                .part("left_wing", m -> m.leftWing)
                .part("bill", m -> m.bill)
                .part("chin", m -> m.chin)
                .renderer(entityRenderer(RenderChicken::new), Installers.MAIN);
        entity("cow", EntityCow.class, 0.7F, ModelCow.class, ModelCow::new)
                .with(ModelAdapters::quadruped)
                .renderer(entityRenderer(RenderCow::new), Installers.MAIN);
        entity("creeper", EntityCreeper.class, 0.5F, ModelCreeper.class, ModelCreeper::new)
                .part("head", m -> m.head)
                .part("armor", m -> m.creeperArmor)
                .part("body", m -> m.body)
                .part("leg1", m -> m.leg1)
                .part("leg2", m -> m.leg2)
                .part("leg3", m -> m.leg3)
                .part("leg4", m -> m.leg4)
                .renderer(entityRenderer(RenderCreeper::new), Installers.MAIN);
        entity("creeper_charge", EntityCreeper.class, 0.5F, ModelCreeper.class, () -> new ModelCreeper(2.0F))
                .part("head", m -> m.head)
                .part("armor", m -> m.creeperArmor)
                .part("body", m -> m.body)
                .part("leg1", m -> m.leg1)
                .part("leg2", m -> m.leg2)
                .part("leg3", m -> m.leg3)
                .part("leg4", m -> m.leg4)
                .renderer(entityRenderer(RenderCreeper::new), Installers.layer(
                        net.minecraft.client.renderer.entity.layers.LayerCreeperCharge.class,
                        "creeperModel", "field_177171_c"));
        entity("dragon", EntityDragon.class, 0.5F, ModelDragon.class, () -> new ModelDragon(0.0F))
                .field("head", "head", "field_78221_a")
                .field("spine", "spine", "field_78219_b")
                .field("jaw", "jaw", "field_78220_c")
                .field("body", "body", "field_78217_d")
                .field("rear_leg", "rearLeg", "field_78218_e")
                .field("front_leg", "frontLeg", "field_78215_f")
                .field("rear_leg_tip", "rearLegTip", "field_78216_g")
                .field("front_leg_tip", "frontLegTip", "field_78226_h")
                .field("rear_foot", "rearFoot", "field_78227_i")
                .field("front_foot", "frontFoot", "field_78224_j")
                .field("wing", "wing", "field_78225_k")
                .field("wing_tip", "wingTip", "field_78222_l")
                .renderer(entityRenderer(RenderDragon::new), Installers.MAIN);
        entity("donkey", EntityDonkey.class, 0.75F, ModelHorse.class, ModelHorse::new)
                .with(b -> horse(b, true))
                .renderer(entityRenderer(RenderAbstractHorse::new), Installers.MAIN);
        entity("end_crystal", EntityEnderCrystal.class, 0.5F, ModelEnderCrystal.class,
                () -> new ModelEnderCrystal(0.0F, true))
                .with(ModelAdapters::enderCrystal)
                .renderer(entityRenderer(RenderEnderCrystal::new),
                        Installers.field(RenderEnderCrystal.class, "modelEnderCrystal", "field_76995_b"));
        entity("end_crystal_no_base", EntityEnderCrystal.class, 0.5F, ModelEnderCrystal.class,
                () -> new ModelEnderCrystal(0.0F, false))
                .with(ModelAdapters::enderCrystal)
                .renderer(entityRenderer(RenderEnderCrystal::new),
                        Installers.field(RenderEnderCrystal.class, "modelEnderCrystalNoBase", "field_188316_g"));
        entity("enderman", EntityEnderman.class, 0.5F, ModelEnderman.class, () -> new ModelEnderman(0.0F))
                .with(ModelAdapters::biped)
                .renderer(entityRenderer(RenderEnderman::new), Installers.MAIN);
        entity("endermite", EntityEndermite.class, 0.3F, ModelEnderMite.class, ModelEnderMite::new)
                .indexedField("body", "bodyParts", "field_178713_d")
                .renderer(entityRenderer(RenderEndermite::new), Installers.MAIN);
        entity("evocation_illager", EntityEvoker.class, 0.5F, ModelIllager.class,
                () -> new ModelIllager(0.0F, 0.0F, 64, 64))
                .with(ModelAdapters::illager)
                .alias("evoker")
                .renderer(entityRenderer(RenderEvoker::new), Installers.MAIN);
        entity("evocation_fangs", EntityEvokerFangs.class, 0.0F, ModelEvokerFangs.class, ModelEvokerFangs::new)
                .field("base", "base", "field_191213_a")
                .field("upper_jaw", "upperJaw", "field_191214_b")
                .field("lower_jaw", "lowerJaw", "field_191215_c")
                .renderer(entityRenderer(RenderEvokerFangs::new),
                        Installers.field(RenderEvokerFangs.class, "model", "field_191330_f"));
        entity("ghast", EntityGhast.class, 0.5F, ModelGhast.class, ModelGhast::new)
                .field("body", "body", "field_78128_a")
                .indexedField("tentacle", "tentacles", "field_78127_b")
                .renderer(entityRenderer(RenderGhast::new), Installers.MAIN);
        entity("elder_guardian", EntityElderGuardian.class, 0.5F, ModelGuardian.class, ModelGuardian::new)
                .field("body", "guardianBody", "field_178710_a")
                .field("eye", "guardianEye", "field_178708_b")
                .indexedField("spine", "guardianSpines", "field_178709_c")
                .indexedField("tail", "guardianTail", "field_178707_d")
                .renderer(entityRenderer(RenderElderGuardian::new), Installers.MAIN);
        entity("giant", EntityGiantZombie.class, 3.0F, ModelZombie.class, ModelZombie::new)
                .with(ModelAdapters::biped)
                .renderer(entityRenderer(rm -> new RenderGiantZombie(rm, 6.0F)), Installers.MAIN);
        entity("guardian", EntityGuardian.class, 0.5F, ModelGuardian.class, ModelGuardian::new)
                .field("body", "guardianBody", "field_178710_a")
                .field("eye", "guardianEye", "field_178708_b")
                .indexedField("spine", "guardianSpines", "field_178709_c")
                .indexedField("tail", "guardianTail", "field_178707_d")
                .renderer(entityRenderer(RenderGuardian::new), Installers.MAIN);
        entity("horse", EntityHorse.class, 0.75F, ModelHorse.class, ModelHorse::new)
                .with(b -> horse(b, false))
                .renderer(entityRenderer(RenderHorse::new), Installers.MAIN);
        entity("husk", EntityHusk.class, 0.5F, ModelZombie.class, ModelZombie::new)
                .with(ModelAdapters::biped)
                .renderer(entityRenderer(RenderHusk::new), Installers.MAIN);
        entity("iron_golem", EntityIronGolem.class, 0.5F, ModelIronGolem.class, ModelIronGolem::new)
                .part("head", m -> m.ironGolemHead)
                .part("body", m -> m.ironGolemBody)
                .part("left_arm", m -> m.ironGolemLeftArm)
                .part("right_arm", m -> m.ironGolemRightArm)
                .part("left_leg", m -> m.ironGolemLeftLeg)
                .part("right_leg", m -> m.ironGolemRightLeg)
                .renderer(entityRenderer(RenderIronGolem::new), Installers.MAIN);
        entity("lead_knot", EntityLeashKnot.class, 0.0F, ModelLeashKnot.class, ModelLeashKnot::new)
                .part("knot", m -> m.knotRenderer)
                .renderer(entityRenderer(RenderLeashKnot::new),
                        Installers.field(RenderLeashKnot.class, "leashKnotModel", "field_110801_f"));
        entity("llama", EntityLlama.class, 0.7F, ModelLlama.class, () -> new ModelLlama(0.0F))
                .with(ModelAdapters::llama)
                .renderer(entityRenderer(RenderLlama::new), Installers.MAIN);
        entity("llama_decor", EntityLlama.class, 0.7F, ModelLlama.class, () -> new ModelLlama(0.5F))
                .with(ModelAdapters::llama)
                .renderer(entityRenderer(RenderLlama::new), Installers.layer(
                        net.minecraft.client.renderer.entity.layers.LayerLlamaDecor.class, "model", "field_191366_c"));
        entity("magma_cube", EntityMagmaCube.class, 0.5F, ModelMagmaCube.class, ModelMagmaCube::new)
                .field("core", "core", "field_78108_b")
                .indexedField("segment", "segments", "field_78109_a")
                .renderer(entityRenderer(RenderMagmaCube::new), Installers.MAIN);
        minecart("minecart", EntityMinecart.class, entityRenderer(RenderMinecart::new));
        minecart("tnt_minecart", EntityMinecartTNT.class, entityRenderer(RenderTntMinecart::new));
        minecart("spawner_minecart", EntityMinecartMobSpawner.class, entityRenderer(RenderMinecartMobSpawner::new));
        entity("mooshroom", EntityMooshroom.class, 0.7F, ModelCow.class, ModelCow::new)
                .with(ModelAdapters::quadruped)
                .renderer(entityRenderer(RenderMooshroom::new), Installers.MAIN);
        entity("mule", EntityMule.class, 0.75F, ModelHorse.class, ModelHorse::new)
                .with(b -> horse(b, true))
                .renderer(entityRenderer(RenderAbstractHorse::new), Installers.MAIN);
        entity("ocelot", EntityOcelot.class, 0.4F, ModelOcelot.class, ModelOcelot::new)
                .field("back_left_leg", "ocelotBackLeftLeg", "field_78161_a")
                .field("back_right_leg", "ocelotBackRightLeg", "field_78159_b")
                .field("front_left_leg", "ocelotFrontLeftLeg", "field_78160_c")
                .field("front_right_leg", "ocelotFrontRightLeg", "field_78157_d")
                .field("tail", "ocelotTail", "field_78158_e")
                .field("tail2", "ocelotTail2", "field_78155_f")
                .field("head", "ocelotHead", "field_78156_g")
                .field("body", "ocelotBody", "field_78162_h")
                .renderer(entityRenderer(RenderOcelot::new), Installers.MAIN);
        entity("parrot", EntityParrot.class, 0.3F, ModelParrot.class, ModelParrot::new)
                .field("body", "body", "field_192764_a")
                .field("tail", "tail", "field_192765_b")
                .field("left_wing", "wingLeft", "field_192766_c")
                .field("right_wing", "wingRight", "field_192767_d")
                .field("head", "head", "field_192768_e")
                .field("left_leg", "legLeft", "field_192773_j")
                .field("right_leg", "legRight", "field_192774_k")
                .renderer(entityRenderer(RenderParrot::new), Installers.MAIN);
        entity("pig_saddle", EntityPig.class, 0.7F, ModelPig.class, () -> new ModelPig(0.5F))
                .with(ModelAdapters::quadruped)
                .renderer(entityRenderer(RenderPig::new), Installers.layer(
                        net.minecraft.client.renderer.entity.layers.LayerSaddle.class, "pigModel", "field_177157_c"));
        entity("pig", EntityPig.class, 0.7F, ModelPig.class, ModelPig::new)
                .with(ModelAdapters::quadruped)
                .renderer(entityRenderer(RenderPig::new), Installers.MAIN);
        entity("zombie_pigman", EntityPigZombie.class, 0.5F, ModelZombie.class, ModelZombie::new)
                .with(ModelAdapters::biped)
                .alias("zombified_piglin", "textures/entity/piglin/zombified_piglin.png")
                .virtual("left_ear", "head")
                .virtual("right_ear", "head")
                .virtual("jacket", "body")
                .virtual("left_sleeve", "left_arm")
                .virtual("right_sleeve", "right_arm")
                .virtual("left_pants", "left_leg")
                .virtual("right_pants", "right_leg")
                .renderer(entityRenderer(RenderPigZombie::new), Installers.MAIN);
        entity("polar_bear", EntityPolarBear.class, 0.7F, ModelPolarBear.class, ModelPolarBear::new)
                .with(ModelAdapters::quadruped)
                .renderer(entityRenderer(RenderPolarBear::new), Installers.MAIN);
        entity("rabbit", EntityRabbit.class, 0.3F, ModelRabbit.class, ModelRabbit::new)
                .field("left_foot", "rabbitLeftFoot", "field_178698_a")
                .field("right_foot", "rabbitRightFoot", "field_178696_b")
                .field("left_thigh", "rabbitLeftThigh", "field_178697_c")
                .field("right_thigh", "rabbitRightThigh", "field_178694_d")
                .field("body", "rabbitBody", "field_178695_e")
                .field("left_arm", "rabbitLeftArm", "field_178692_f")
                .field("right_arm", "rabbitRightArm", "field_178693_g")
                .field("head", "rabbitHead", "field_178704_h")
                .field("right_ear", "rabbitRightEar", "field_178705_i")
                .field("left_ear", "rabbitLeftEar", "field_178702_j")
                .field("tail", "rabbitTail", "field_178703_k")
                .field("nose", "rabbitNose", "field_178700_l")
                .renderer(entityRenderer(RenderRabbit::new), Installers.MAIN);
        entity("sheep", EntitySheep.class, 0.7F, ModelSheep2.class, ModelSheep2::new)
                .with(ModelAdapters::quadruped)
                .renderer(entityRenderer(RenderSheep::new), Installers.MAIN);
        entity("sheep_wool", EntitySheep.class, 0.7F, ModelSheep1.class, ModelSheep1::new)
                .with(ModelAdapters::quadruped)
                .renderer(entityRenderer(RenderSheep::new), Installers.SHEEP_WOOL);
        entity("shulker", EntityShulker.class, 0.0F, ModelShulker.class, ModelShulker::new)
                .with(ModelAdapters::shulker)
                .renderer(entityRenderer(RenderShulker::new), Installers.MAIN);
        entity("shulker_bullet", EntityShulkerBullet.class, 0.0F, ModelShulkerBullet.class, ModelShulkerBullet::new)
                .part("bullet", m -> m.renderer)
                .renderer(entityRenderer(RenderShulkerBullet::new),
                        Installers.field(RenderShulkerBullet.class, "model", "field_188349_b"));
        entity("silverfish", EntitySilverfish.class, 0.3F, ModelSilverfish.class, ModelSilverfish::new)
                .indexedField("body", "silverfishBodyParts", "field_78171_a")
                .indexedField("wing", "silverfishWings", "field_78169_b")
                .renderer(entityRenderer(RenderSilverfish::new), Installers.MAIN);
        entity("skeleton", EntitySkeleton.class, 0.7F, ModelSkeleton.class, ModelSkeleton::new)
                .with(ModelAdapters::biped)
                .renderer(entityRenderer(RenderSkeleton::new), Installers.MAIN);
        entity("skeleton_horse", EntitySkeletonHorse.class, 0.75F, ModelHorse.class, ModelHorse::new)
                .with(b -> horse(b, false))
                .renderer(entityRenderer(RenderAbstractHorse::new), Installers.MAIN);
        // left/right eye crossover is intentional: resource packs depend on it.
        entity("slime", EntitySlime.class, 0.25F, ModelSlime.class, () -> new ModelSlime(16))
                .field("body", "slimeBodies", "field_78200_a")
                .field("left_eye", "slimeRightEye", "field_78198_b")
                .field("right_eye", "slimeLeftEye", "field_78199_c")
                .field("mouth", "slimeMouth", "field_78197_d")
                .renderer(entityRenderer(RenderSlime::new), Installers.MAIN);
        entity("slime_outer", EntitySlime.class, 0.25F, ModelSlime.class, () -> new ModelSlime(0))
                .field("body", "slimeBodies", "field_78200_a")
                .renderer(entityRenderer(RenderSlime::new), Installers.layer(
                        net.minecraft.client.renderer.entity.layers.LayerSlimeGel.class, "slimeModel", "field_177160_b"));
        entity("snow_golem", EntitySnowman.class, 0.5F, ModelSnowMan.class, ModelSnowMan::new)
                .part("body", m -> m.body)
                .part("body_bottom", m -> m.bottomBody)
                .part("head", m -> m.head)
                .part("left_hand", m -> m.leftHand)
                .part("right_hand", m -> m.rightHand)
                .renderer(entityRenderer(RenderSnowMan::new), Installers.MAIN);
        entity("spider", EntitySpider.class, 1.0F, ModelSpider.class, ModelSpider::new)
                .with(ModelAdapters::spider)
                .renderer(entityRenderer(RenderSpider::new), Installers.MAIN);
        entity("squid", EntitySquid.class, 0.7F, ModelSquid.class, ModelSquid::new)
                .field("body", "squidBody", "field_78202_a")
                .indexedField("tentacle", "squidTentacles", "field_78201_b")
                .renderer(entityRenderer(RenderSquid::new), Installers.MAIN);
        entity("stray", EntityStray.class, 0.7F, ModelSkeleton.class, ModelSkeleton::new)
                .with(ModelAdapters::biped)
                .renderer(entityRenderer(RenderStray::new), Installers.MAIN);
        entity("stray_outer", EntityStray.class, 0.7F, ModelSkeleton.class, () -> new ModelSkeleton(0.25F, true))
                .with(ModelAdapters::biped)
                .renderer(entityRenderer(RenderStray::new), Installers.layer(
                        net.minecraft.client.renderer.entity.layers.LayerStrayClothing.class,
                        "layerModel", "field_190094_c"));
        entity("vex", EntityVex.class, 0.3F, ModelVex.class, ModelVex::new)
                .with(ModelAdapters::biped)
                .field("left_wing", "leftWing", "field_191229_a")
                .field("right_wing", "rightWing", "field_191230_b")
                .renderer(entityRenderer(RenderVex::new), Installers.MAIN);
        entity("villager", EntityVillager.class, 0.5F, ModelVillager.class, () -> new ModelVillager(0.0F))
                .with(ModelAdapters::villager)
                .renderer(entityRenderer(RenderVillager::new), Installers.MAIN);
        entity("vindication_illager", EntityVindicator.class, 0.5F, ModelIllager.class,
                () -> new ModelIllager(0.0F, 0.0F, 64, 64))
                .with(ModelAdapters::illager)
                .alias("vindicator")
                .renderer(entityRenderer(RenderVindicator::new), Installers.MAIN);
        entity("illusioner", EntityIllusionIllager.class, 0.5F, ModelIllager.class,
                () -> new ModelIllager(0.0F, 0.0F, 64, 64))
                .with(ModelAdapters::illager)
                .textureHint("illusioner", "textures/entity/illager/illusioner.png")
                .renderer(entityRenderer(RenderIllusionIllager::new), Installers.MAIN);
        entity("witch", EntityWitch.class, 0.5F, ModelWitch.class, () -> new ModelWitch(0.0F))
                .with(ModelAdapters::villagerParts)
                .field("mole", "mole", "field_82901_h")
                .field("hat", "witchHat", "field_82902_i")
                // 1.17+ names: the witch hat is the villager hat
                .field("headwear", "witchHat", "field_82902_i")
                .virtual("headwear2", "headwear", (float) -Math.PI / 2.0F, 0.0F, 0.0F)
                .virtual("bodywear", "body")
                .renderer(entityRenderer(RenderWitch::new), Installers.MAIN);
        entity("wither", EntityWither.class, 0.5F, ModelWither.class, () -> new ModelWither(0.0F))
                .indexedField("body", "upperBodyParts", "field_82905_a")
                .indexedField("head", "heads", "field_82904_b")
                .renderer(entityRenderer(RenderWither::new), Installers.MAIN);
        entity("wither_skeleton", EntityWitherSkeleton.class, 0.7F, ModelSkeleton.class, ModelSkeleton::new)
                .with(ModelAdapters::biped)
                .renderer(entityRenderer(RenderWitherSkeleton::new), Installers.MAIN);
        entity("wither_skull", EntityWitherSkull.class, 0.0F, ModelSkeletonHead.class, ModelSkeletonHead::new)
                .part("head", m -> m.skeletonHead)
                .renderer(entityRenderer(RenderWitherSkull::new),
                        Installers.field(RenderWitherSkull.class, "skeletonHeadModel", "field_82401_a"));
        entity("wolf", EntityWolf.class, 0.5F, ModelWolf.class, ModelWolf::new)
                .part("head", m -> m.wolfHeadMain)
                .part("body", m -> m.wolfBody)
                .part("leg1", m -> m.wolfLeg1)
                .part("leg2", m -> m.wolfLeg2)
                .part("leg3", m -> m.wolfLeg3)
                .part("leg4", m -> m.wolfLeg4)
                .field("tail", "wolfTail", "field_78180_g")
                .field("mane", "wolfMane", "field_78186_h")
                .renderer(entityRenderer(RenderWolf::new), Installers.MAIN);
        entity("zombie", EntityZombie.class, 0.5F, ModelZombie.class, ModelZombie::new)
                .with(ModelAdapters::biped)
                .renderer(entityRenderer(RenderZombie::new), Installers.MAIN);
        entity("zombie_horse", EntityZombieHorse.class, 0.75F, ModelHorse.class, ModelHorse::new)
                .with(b -> horse(b, false))
                .renderer(entityRenderer(RenderAbstractHorse::new), Installers.MAIN);
        entity("zombie_villager", EntityZombieVillager.class, 0.5F, ModelZombieVillager.class, ModelZombieVillager::new)
                .with(ModelAdapters::biped)
                .renderer(entityRenderer(RenderZombieVillager::new), Installers.MAIN);
    }

    private static void minecart(String name, Class<? extends EntityMinecart> entityClass,
                                 ModelAdapter.RendererFactory renderer) {
        entity(name, entityClass, 0.5F, ModelMinecart.class, ModelMinecart::new)
                .part("bottom", m -> element(m.sideModels, 0))
                .part("back", m -> element(m.sideModels, 1))
                .part("front", m -> element(m.sideModels, 2))
                .part("right", m -> element(m.sideModels, 3))
                .part("left", m -> element(m.sideModels, 4))
                .part("dirt", m -> element(m.sideModels, 5))
                .renderer(renderer, Installers.field(RenderMinecart.class, "modelMinecart", "field_77013_a"));
    }

    private static void registerPlayers() {
        player("player", "default", false).renderer(null, Installers.MAIN);
        player("player_slim", "slim", true).alias("player").renderer(null, Installers.MAIN);
    }

    private static Builder<ModelPlayer> player(String name, String skinType, boolean slim) {
        return new Builder<>(name, ModelAdapter.Kind.PLAYER, AbstractClientPlayer.class, 0.5F, ModelPlayer.class,
                () -> new ModelPlayer(0.0F, slim))
                .skin(skinType)
                .with(ModelAdapters::biped)
                .part("left_sleeve", m -> m.bipedLeftArmwear)
                .part("right_sleeve", m -> m.bipedRightArmwear)
                .part("left_pants", m -> m.bipedLeftLegwear)
                .part("right_pants", m -> m.bipedRightLegwear)
                .part("jacket", m -> m.bipedBodyWear)
                .field("cloak", "bipedCape", "field_178729_w")
                .field("ear", "bipedDeadmau5Head", "field_178736_x");
    }

    private static void registerArmor() {
        armor("armor_stand", EntityArmorStand.class, null, ModelArmorStandArmor.class, ModelArmorStandArmor::new);
        armor("giant", EntityGiantZombie.class, null, ModelZombie.class, size -> new ModelZombie(size, true));
        armor("husk", EntityHusk.class, null, ModelZombie.class, size -> new ModelZombie(size, true));
        armor("zombie_pigman", EntityPigZombie.class, null, ModelZombie.class, size -> new ModelZombie(size, true),
                "zombified_piglin");
        armor("skeleton", EntitySkeleton.class, null, ModelSkeleton.class, size -> new ModelSkeleton(size, true));
        armor("stray", EntityStray.class, null, ModelSkeleton.class, size -> new ModelSkeleton(size, true));
        armor("wither_skeleton", EntityWitherSkeleton.class, null, ModelSkeleton.class,
                size -> new ModelSkeleton(size, true));
        armor("zombie", EntityZombie.class, null, ModelZombie.class, size -> new ModelZombie(size, true));
        armor("zombie_villager", EntityZombieVillager.class, null, ModelZombieVillager.class,
                size -> new ModelZombieVillager(size, 0.0F, true));
        armor("player", AbstractClientPlayer.class, "default", ModelBiped.class, ModelBiped::new);
        armor("player_slim", AbstractClientPlayer.class, "slim", ModelBiped.class, ModelBiped::new, "player");
    }

    /**
     * {@code <name>_inner_armor} and {@code <name>_outer_armor}, the names Entity Model Features
     * uses. Without such a file the {@code fallbacks} are tried, then {@code inner_armor} and
     * {@code outer_armor}.
     */
    private static <M extends ModelBiped> void armor(String name, Class<? extends Entity> entityClass,
                                                     @Nullable String skinType, Class<M> modelClass,
                                                     Function<Float, M> factory, String... fallbacks) {
        armorModel(name, "inner_armor", entityClass, skinType, modelClass, () -> factory.apply(0.5F),
                Installers.INNER_ARMOR, fallbacks);
        armorModel(name, "outer_armor", entityClass, skinType, modelClass, () -> factory.apply(1.0F),
                Installers.OUTER_ARMOR, fallbacks);
    }

    private static <M extends ModelBiped> void armorModel(String name, String model,
                                                          Class<? extends Entity> entityClass,
                                                          @Nullable String skinType, Class<M> modelClass,
                                                          Supplier<M> factory, ModelAdapter.ModelInstaller installer,
                                                          String... fallbacks) {
        Builder<M> builder = new Builder<>(name + "_" + model, ModelAdapter.Kind.ARMOR, entityClass, 0.0F,
                modelClass, factory);
        builder.skin(skinType).with(ModelAdapters::biped);
        for (String fallback : fallbacks) {
            builder.alias(fallback + "_" + model);
        }
        builder.alias(model).renderer(null, installer);
    }

    // ------------------------------------------------------------------ block entities

    private static void registerBlockEntities() {
        block("banner", TileEntityBanner.class, ModelBanner.class, ModelBanner::new)
                .part("slate", m -> m.bannerSlate)
                .part("stand", m -> m.bannerStand)
                .part("top", m -> m.bannerTop)
                .renderer(blockRenderer(TileEntityBannerRenderer::new),
                        Installers.field(TileEntityBannerRenderer.class, "bannerModel", "field_178465_e"));
        block("bed", TileEntityBed.class, ModelBed.class, ModelBed::new)
                .part("head", m -> m.headPiece)
                .part("foot", m -> m.footPiece)
                .part("leg1", m -> m.legs[0])
                .part("leg2", m -> m.legs[1])
                .part("leg3", m -> m.legs[2])
                .part("leg4", m -> m.legs[3])
                .renderer(blockRenderer(TileEntityBedRenderer::new),
                        Installers.field(TileEntityBedRenderer.class, "model", "field_193849_d"));
        block("book", TileEntityEnchantmentTable.class, ModelBook.class, ModelBook::new)
                .part("cover_right", m -> m.coverRight)
                .part("cover_left", m -> m.coverLeft)
                .part("pages_right", m -> m.pagesRight)
                .part("pages_left", m -> m.pagesLeft)
                .part("flipping_page_right", m -> m.flippingPageRight)
                .part("flipping_page_left", m -> m.flippingPageLeft)
                .part("book_spine", m -> m.bookSpine)
                .renderer(blockRenderer(TileEntityEnchantmentTableRenderer::new),
                        Installers.field(TileEntityEnchantmentTableRenderer.class, "modelBook", "field_147541_c"));
        block("chest", TileEntityChest.class, ModelChest.class, ModelChest::new)
                .with(ModelAdapters::chest)
                .renderer(blockRenderer(TileEntityChestRenderer::new),
                        Installers.field(TileEntityChestRenderer.class, "simpleChest", "field_147510_h"));
        block("chest_large", TileEntityChest.class, ModelLargeChest.class, ModelLargeChest::new)
                .with(ModelAdapters::chest)
                .renderer(blockRenderer(TileEntityChestRenderer::new),
                        Installers.field(TileEntityChestRenderer.class, "largeChest", "field_147511_i"));
        block("ender_chest", TileEntityEnderChest.class, ModelChest.class, ModelChest::new)
                .with(ModelAdapters::chest)
                .renderer(blockRenderer(TileEntityEnderChestRenderer::new),
                        Installers.field(TileEntityEnderChestRenderer.class, "modelChest", "field_147521_c"));
        block("head_dragon", TileEntitySkull.class, ModelDragonHead.class, () -> new ModelDragonHead(0.0F))
                .field("head", "head", "field_187070_a")
                .field("jaw", "jaw", "field_187071_b")
                .renderer(blockRenderer(TileEntitySkullRenderer::new),
                        Installers.field(TileEntitySkullRenderer.class, "dragonHead", "field_188192_i"));
        block("head_humanoid", TileEntitySkull.class, ModelHumanoidHead.class, ModelHumanoidHead::new)
                .part("head", m -> m.skeletonHead)
                .field("head2", "head", "field_178717_b")
                .renderer(blockRenderer(TileEntitySkullRenderer::new),
                        Installers.field(TileEntitySkullRenderer.class, "humanoidHead", "field_178468_i"));
        block("head_skeleton", TileEntitySkull.class, ModelSkeletonHead.class,
                () -> new ModelSkeletonHead(0, 0, 64, 32))
                .part("head", m -> m.skeletonHead)
                .renderer(blockRenderer(TileEntitySkullRenderer::new),
                        Installers.field(TileEntitySkullRenderer.class, "skeletonHead", "field_178467_h"));
        block("shulker_box", TileEntityShulkerBox.class, ModelShulker.class, ModelShulker::new)
                .with(ModelAdapters::shulker)
                .renderer((renderManager, model) -> new TileEntityShulkerBoxRenderer((ModelShulker) model),
                        Installers.field(TileEntityShulkerBoxRenderer.class, "model", "field_191285_a"));
        block("sign", TileEntitySign.class, ModelSign.class, ModelSign::new)
                .part("board", m -> m.signBoard)
                .part("stick", m -> m.signStick)
                .renderer(blockRenderer(TileEntitySignRenderer::new),
                        Installers.field(TileEntitySignRenderer.class, "model", "field_147514_c"));
    }

    // ------------------------------------------------------------------ shared part sets

    private static <M extends ModelBiped> void biped(Builder<M> b) {
        b.part("head", m -> m.bipedHead)
                .part("headwear", m -> m.bipedHeadwear)
                .part("body", m -> m.bipedBody)
                .part("left_arm", m -> m.bipedLeftArm)
                .part("right_arm", m -> m.bipedRightArm)
                .part("left_leg", m -> m.bipedLeftLeg)
                .part("right_leg", m -> m.bipedRightLeg);
    }

    private static <M extends ModelQuadruped> void quadruped(Builder<M> b) {
        b.part("head", m -> m.head)
                .part("body", m -> m.body)
                .part("leg1", m -> m.leg1)
                .part("leg2", m -> m.leg2)
                .part("leg3", m -> m.leg3)
                .part("leg4", m -> m.leg4);
    }

    private static void illager(Builder<ModelIllager> b) {
        b.field("head", "head", "field_191217_a")
                .field("body", "body", "field_191218_b")
                .field("arms", "arms", "field_191219_c")
                .field("right_leg", "leg0", "field_191220_d")
                .field("left_leg", "leg1", "field_191221_e")
                .field("nose", "nose", "field_191222_f")
                .field("hat", "hat", "field_193775_b")
                .field("right_arm", "rightArm", "field_191223_g")
                .field("left_arm", "leftArm", "field_191224_h");
    }

    /** Villager parts with the 1.17+ hat and jacket ({@code headwear}, {@code headwear2}, {@code bodywear}). */
    private static <M extends ModelVillager> void villager(Builder<M> b) {
        b.with(ModelAdapters::villagerParts)
                .virtual("headwear", "head")
                .virtual("headwear2", "headwear", (float) -Math.PI / 2.0F, 0.0F, 0.0F)
                .virtual("bodywear", "body");
    }

    private static <M extends ModelVillager> void villagerParts(Builder<M> b) {
        b.part("head", m -> m.villagerHead)
                .part("body", m -> m.villagerBody)
                .part("arms", m -> m.villagerArms)
                .part("left_leg", m -> m.leftVillagerLeg)
                .part("right_leg", m -> m.rightVillagerLeg)
                .part("nose", m -> m.villagerNose);
    }

    private static void spider(Builder<ModelSpider> b) {
        b.part("head", m -> m.spiderHead)
                .part("neck", m -> m.spiderNeck)
                .part("body", m -> m.spiderBody)
                .part("leg1", m -> m.spiderLeg1)
                .part("leg2", m -> m.spiderLeg2)
                .part("leg3", m -> m.spiderLeg3)
                .part("leg4", m -> m.spiderLeg4)
                .part("leg5", m -> m.spiderLeg5)
                .part("leg6", m -> m.spiderLeg6)
                .part("leg7", m -> m.spiderLeg7)
                .part("leg8", m -> m.spiderLeg8);
    }

    private static <M extends ModelChest> void chest(Builder<M> b) {
        b.part("lid", m -> m.chestLid)
                .part("base", m -> m.chestBelow)
                .part("knob", m -> m.chestKnob);
    }

    private static void enderCrystal(Builder<ModelEnderCrystal> b) {
        b.field("cube", "cube", "field_78230_a")
                .field("glass", "glass", "field_78228_b")
                .field("base", "base", "field_78229_c");
    }

    private static void shulker(Builder<ModelShulker> b) {
        b.field("head", "head", "field_187066_a")
                .field("base", "base", "field_187067_b")
                .field("lid", "lid", "field_187068_c");
    }

    private static void llama(Builder<ModelLlama> b) {
        quadruped(b);
        b.field("chest_right", "chest1", "field_191226_i")
                .field("chest_left", "chest2", "field_191227_j")
                .showWhen(ModelAdapters::hasChest, "chest_right", "chest_left");
    }

    private static boolean hasChest(Entity entity) {
        return entity instanceof AbstractChestHorse && !((AbstractChestHorse) entity).isChild()
                && ((AbstractChestHorse) entity).hasChest();
    }

    private static boolean isSaddled(Entity entity) {
        return entity instanceof AbstractHorse && ((AbstractHorse) entity).isHorseSaddled();
    }

    /**
     * The 1.12 parts under their own names (OptiFine 1.12) and under the 1.17+ names. 1.17+
     * splits the horse differently, so a 1.17+ part stands for several 1.12 parts: the first is
     * addressed, the others lose their geometry with it (see {@link PartTable#addLinked}).
     */
    private static void horse(Builder<ModelHorse> b, boolean muleEars) {
        horseParts(b);
        String ear = muleEars ? "mule" : "horse";
        String otherEar = muleEars ? "horse" : "mule";
        b.rename("mouth", "upper_mouth", "lower_mouth")
                .rename("left_ear", ear + "_left_ear", otherEar + "_left_ear")
                .rename("right_ear", ear + "_right_ear", otherEar + "_right_ear")
                .rename("tail", "tail_base", "tail_middle", "tail_tip")
                .link("back_left_leg", "back_left_shin", "back_left_hoof")
                .link("back_right_leg", "back_right_shin", "back_right_hoof")
                .link("front_left_leg", "front_left_shin", "front_left_hoof")
                .link("front_right_leg", "front_right_shin", "front_right_hoof")
                .rename("saddle", "horse_saddle_bottom", "horse_saddle_front", "horse_saddle_back",
                        "horse_left_saddle_rope", "horse_left_saddle_metal",
                        "horse_right_saddle_rope", "horse_right_saddle_metal")
                .rename("headpiece", "horse_face_ropes")
                .rename("left_bit", "horse_left_face_metal")
                .rename("right_bit", "horse_right_face_metal")
                .rename("left_rein", "horse_left_rein")
                .rename("right_rein", "horse_right_rein")
                .rename("left_chest", "mule_left_chest")
                .rename("right_chest", "mule_right_chest")
                .virtual("noseband", "head")
                .virtual("child_back_left_leg", "body")
                .virtual("child_back_right_leg", "body")
                .virtual("child_front_left_leg", "body")
                .virtual("child_front_right_leg", "body")
                // 1.12 skips drawing these instead of hiding them; 1.17+ animations read .visible
                .showWhen(ModelAdapters::isSaddled, "horse_saddle_bottom", "horse_saddle_front",
                        "horse_saddle_back", "horse_left_saddle_rope", "horse_left_saddle_metal",
                        "horse_right_saddle_rope", "horse_right_saddle_metal", "horse_face_ropes",
                        "horse_left_face_metal", "horse_right_face_metal", "noseband")
                .showWhen(e -> isSaddled(e) && e.isBeingRidden(), "horse_left_rein", "horse_right_rein")
                .showWhen(ModelAdapters::hasChest, "mule_left_chest", "mule_right_chest");
    }

    private static void horseParts(Builder<ModelHorse> b) {
        b.field("head", "head", "field_110709_a")
                .field("upper_mouth", "upperMouth", "field_178711_b")
                .field("lower_mouth", "lowerMouth", "field_178712_c")
                .field("horse_left_ear", "horseLeftEar", "field_110705_d")
                .field("horse_right_ear", "horseRightEar", "field_110706_e")
                .field("mule_left_ear", "muleLeftEar", "field_110703_f")
                .field("mule_right_ear", "muleRightEar", "field_110704_g")
                .field("neck", "neck", "field_110716_h")
                .field("horse_face_ropes", "horseFaceRopes", "field_110717_i")
                .field("mane", "mane", "field_110714_j")
                .field("body", "body", "field_110715_k")
                .field("tail_base", "tailBase", "field_110712_l")
                .field("tail_middle", "tailMiddle", "field_110713_m")
                .field("tail_tip", "tailTip", "field_110710_n")
                .field("back_left_leg", "backLeftLeg", "field_110711_o")
                .field("back_left_shin", "backLeftShin", "field_110719_v")
                .field("back_left_hoof", "backLeftHoof", "field_110718_w")
                .field("back_right_leg", "backRightLeg", "field_110722_x")
                .field("back_right_shin", "backRightShin", "field_110721_y")
                .field("back_right_hoof", "backRightHoof", "field_110720_z")
                .field("front_left_leg", "frontLeftLeg", "field_110688_A")
                .field("front_left_shin", "frontLeftShin", "field_110689_B")
                .field("front_left_hoof", "frontLeftHoof", "field_110690_C")
                .field("front_right_leg", "frontRightLeg", "field_110684_D")
                .field("front_right_shin", "frontRightShin", "field_110685_E")
                .field("front_right_hoof", "frontRightHoof", "field_110686_F")
                .field("mule_left_chest", "muleLeftChest", "field_110687_G")
                .field("mule_right_chest", "muleRightChest", "field_110695_H")
                .field("horse_saddle_bottom", "horseSaddleBottom", "field_110696_I")
                .field("horse_saddle_front", "horseSaddleFront", "field_110697_J")
                .field("horse_saddle_back", "horseSaddleBack", "field_110698_K")
                .field("horse_left_saddle_rope", "horseLeftSaddleRope", "field_110691_L")
                .field("horse_left_saddle_metal", "horseLeftSaddleMetal", "field_110692_M")
                .field("horse_right_saddle_rope", "horseRightSaddleRope", "field_110693_N")
                .field("horse_right_saddle_metal", "horseRightSaddleMetal", "field_110694_O")
                .field("horse_left_face_metal", "horseLeftFaceMetal", "field_110700_P")
                .field("horse_right_face_metal", "horseRightFaceMetal", "field_110699_Q")
                .field("horse_left_rein", "horseLeftRein", "field_110702_R")
                .field("horse_right_rein", "horseRightRein", "field_110701_S");
    }

    // ------------------------------------------------------------------ builder plumbing

    private static <M extends ModelBase> Builder<M> entity(String name, Class<? extends Entity> entityClass,
                                                           float shadowSize, Class<M> modelClass, Supplier<M> factory) {
        return new Builder<>(name, ModelAdapter.Kind.ENTITY, entityClass, shadowSize, modelClass, factory);
    }

    private static <M extends ModelBase> Builder<M> block(String name, Class<? extends TileEntity> tileEntityClass,
                                                          Class<M> modelClass, Supplier<M> factory) {
        return new Builder<>(name, ModelAdapter.Kind.BLOCK_ENTITY, tileEntityClass, 0.0F, modelClass, factory);
    }

    private static ModelAdapter.RendererFactory entityRenderer(Function<RenderManager, ? extends Render<?>> constructor) {
        return (renderManager, model) -> constructor.apply(renderManager);
    }

    private static ModelAdapter.RendererFactory blockRenderer(
            Supplier<? extends TileEntitySpecialRenderer<?>> constructor) {
        return (renderManager, model) -> constructor.get();
    }

    private static ModelRenderer element(ModelRenderer[] array, int index) {
        return array != null && index < array.length ? array[index] : null;
    }

    /** Collects the parts of one adapter, then registers it. */
    private static final class Builder<M extends ModelBase> {
        private final String name;
        private final ModelAdapter.Kind kind;
        private final Class<?> targetClass;
        private final float shadowSize;
        private final Class<M> modelClass;
        private final Supplier<M> factory;
        private final PartTable parts = new PartTable();
        private final List<String> aliases = new ArrayList<>();
        private final Map<String, String> textureHints = new LinkedHashMap<>();
        private BiConsumer<ModelBase, Entity> poseHook;
        private String skinType;

        Builder(String name, ModelAdapter.Kind kind, Class<?> targetClass, float shadowSize,
                Class<M> modelClass, Supplier<M> factory) {
            this.name = name;
            this.kind = kind;
            this.targetClass = targetClass;
            this.shadowSize = shadowSize;
            this.modelClass = modelClass;
            this.factory = factory;
        }

        /** Another {@code .jem} name for the same entity, used when the main name has no file. */
        Builder<M> alias(String fileName) {
            aliases.add(fileName);
            return this;
        }

        /** An alias whose files default to {@code texture} (a path under {@code minecraft:}) if it exists. */
        Builder<M> alias(String fileName, String texture) {
            textureHint(fileName, texture);
            return alias(fileName);
        }

        /**
         * Files loaded under {@code fileName} default to {@code texture} (a path under
         * {@code minecraft:}) if it exists, for entities whose texture moved after 1.12.
         */
        Builder<M> textureHint(String fileName, String texture) {
            textureHints.put(fileName, texture);
            return this;
        }

        /** See {@link ModelAdapter#getSkinType}. */
        Builder<M> skin(@Nullable String type) {
            skinType = type;
            return this;
        }

        /** The 1.17+ name {@code partName} for the existing part {@code target}. */
        Builder<M> rename(String partName, String target, String... linked) {
            parts.addAlias(partName, target);
            if (linked.length > 0) {
                parts.addLinked(partName, linked);
            }
            return this;
        }

        /** See {@link PartTable#addLinked}. */
        Builder<M> link(String partName, String... linked) {
            parts.addLinked(partName, linked);
            return this;
        }

        /** See {@link ModelAdapter#getPoseHook}. */
        Builder<M> pose(BiConsumer<M, Entity> hook) {
            BiConsumer<ModelBase, Entity> previous = poseHook;
            BiConsumer<ModelBase, Entity> next = (model, entity) -> hook.accept(modelClass.cast(model), entity);
            poseHook = previous == null ? next : previous.andThen(next);
            return this;
        }

        /** Each named part is shown only while {@code condition} holds for the drawn entity. */
        Builder<M> showWhen(java.util.function.Predicate<Entity> condition, String... partNames) {
            return pose((model, entity) -> {
                boolean show = condition.test(entity);
                for (String partName : partNames) {
                    ModelRenderer part = parts.find(model, partName);
                    if (part != null) {
                        part.showModel = show;
                    }
                }
            });
        }

        /** A part read from a public field. */
        Builder<M> part(String partName, Function<M, ModelRenderer> getter) {
            parts.add(partName, model -> getter.apply(modelClass.cast(model)));
            return this;
        }

        /**
         * A part that the 1.17+ model has and 1.12 lacks, created empty under {@code parent} with
         * the 1.17+ rotation in radians.
         */
        Builder<M> virtual(String partName, String parent, float rx, float ry, float rz) {
            parts.addVirtual(partName, parent, rx, ry, rz);
            return this;
        }

        Builder<M> virtual(String partName, String parent) {
            return virtual(partName, parent, 0.0F, 0.0F, 0.0F);
        }

        /** A part read from a non-public field (reflection, MCP then SRG name). */
        Builder<M> field(String partName, String mcpName, String srgName) {
            FieldRef field = new FieldRef(modelClass, mcpName, srgName);
            parts.add(partName, model -> asPart(field.get(model)));
            return this;
        }

        /** One element of a (possibly non-public) array field. */
        Builder<M> arrayElement(String partName, String mcpName, String srgName, int index) {
            FieldRef field = new FieldRef(modelClass, mcpName, srgName);
            parts.add(partName, model -> element(asParts(field.get(model)), index));
            return this;
        }

        /** Indexed parts {@code prefixN} over a (possibly non-public) array field. */
        Builder<M> indexedField(String prefix, String mcpName, String srgName) {
            FieldRef field = new FieldRef(modelClass, mcpName, srgName);
            parts.addIndexed(prefix, model -> asParts(field.get(model)));
            return this;
        }

        Builder<M> with(Consumer<Builder<M>> partSet) {
            partSet.accept(this);
            return this;
        }

        /** @param rendererFactory {@code null} for models that go into an existing renderer */
        void renderer(@Nullable ModelAdapter.RendererFactory rendererFactory, ModelAdapter.ModelInstaller installer) {
            register(new ModelAdapter(name, kind, targetClass, shadowSize, factory, parts,
                    rendererFactory, installer, aliases, textureHints, poseHook, skinType));
        }

        private static ModelRenderer asPart(Object value) {
            return value instanceof ModelRenderer ? (ModelRenderer) value : null;
        }

        private static ModelRenderer[] asParts(Object value) {
            return value instanceof ModelRenderer[] ? (ModelRenderer[]) value : null;
        }
    }
}
