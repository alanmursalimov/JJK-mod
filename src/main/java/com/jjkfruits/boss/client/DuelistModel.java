package com.jjkfruits.boss.client;

import static com.jjkfruits.boss.client.BossAnim.hold;
import static com.jjkfruits.boss.client.BossAnim.ramp;
import static com.jjkfruits.boss.client.BossAnim.snap;
import static com.jjkfruits.boss.client.DuelistPose.ARMS;
import static com.jjkfruits.boss.client.DuelistPose.HEAD;
import static com.jjkfruits.boss.client.DuelistPose.LEGS;
import static com.jjkfruits.boss.client.DuelistPose.MOVE;
import static com.jjkfruits.boss.client.DuelistPose.RIG;
import static com.jjkfruits.boss.client.DuelistPose.TORSO;
import static com.jjkfruits.boss.client.DuelistPose.WEAPON;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.boss.Move;
import com.jjkfruits.boss.Role;
import com.jjkfruits.boss.TalkingBoss;
import com.jjkfruits.curse.CurseBase;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Body of one {@link Role}: a stance, steps, a time line of postures for every action, then hair, cloth and extra limbs. */
public class DuelistModel extends EntityModel<DuelistRenderState> {
    private static final int BLEND = 5;
    /** Hair, bands and whatever else hangs, and how freely it swings. */
    private static final Map<String, Float> HANGING = Map.of("hair_back", 1.0F, "ponytail", 1.4F, "braid", 0.5F, "braid_end", 0.7F, "knot_tail", 1.2F, "cape_back", 1.0F, "beard", 0.4F,
        "roots", 0.4F, "bookmark", 1.3F);

    private final Role role;
    private final ModelPart rig;
    private final ModelPart hips;
    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart[] arms = new ModelPart[2];
    private final ModelPart[] fores = new ModelPart[2];
    private final ModelPart[] legs = new ModelPart[2];
    private final ModelPart[] shins = new ModelPart[2];
    private final ModelPart[] shoes = new ModelPart[2];
    private final @Nullable ModelPart[] weapons = new ModelPart[2];
    private final @Nullable ModelPart[] fronts = new ModelPart[2];
    private final @Nullable ModelPart[] tails = new ModelPart[2];
    private final @Nullable ModelPart[] flanks = new ModelPart[2];
    private final Map<ModelPart, Float> hanging = new LinkedHashMap<>();
    private final Function<String, @Nullable ModelPart> find;

    private final float[] calm;
    private final float @Nullable [] fidget;
    private final float[] fight;
    private final float[] talk;
    /** By action number, made when first needed. */
    private final DuelistPose.@Nullable Line[] lines = new DuelistPose.Line[Move.FIRST + Move.values().length];
    private DuelistPose.@Nullable Line death;
    private final float[] stance = new float[DuelistPose.SIZE];
    private final float[] now = new float[DuelistPose.SIZE];
    private final float[] before = new float[DuelistPose.SIZE];

    public DuelistModel(ModelPart root, Role role) {
        super(root);
        this.role = role;
        Function<String, @Nullable ModelPart> find = this.find = root.createPartLookup();
        this.rig = find.apply("rig");
        this.hips = find.apply("hips");
        this.torso = find.apply("torso");
        this.head = find.apply("head");
        for (int i = 0; i < 2; i++) {
            String side = i == 0 ? "right_" : "left_";
            this.arms[i] = find.apply(side + "arm");
            this.fores[i] = find.apply(side + "fore");
            this.legs[i] = find.apply(side + "leg");
            this.shins[i] = find.apply(side + "shin");
            this.shoes[i] = find.apply(side + "shoe");
            this.weapons[i] = find.apply(side + "weapon");
            this.fronts[i] = find.apply(side + "front");
            this.tails[i] = find.apply(side + "tail");
            this.flanks[i] = find.apply(side + "flank");
        }
        HANGING.forEach((name, free) -> {
            ModelPart p = find.apply(name);
            if (p != null) {
                this.hanging.put(p, free);
            }
        });
        this.calm = DuelistMoves.calm(role).v;
        DuelistPose f = DuelistMoves.fidget(role);
        this.fidget = f == null ? null : f.v;
        this.fight = DuelistMoves.fight(role).v;
        this.talk = DuelistMoves.talk(role).v;
    }

    private void act(int action, float t, float[] out) {
        if (action <= CurseBase.IDLE || action >= this.lines.length) {
            System.arraycopy(this.stance, 0, out, 0, out.length);
            return;
        }
        DuelistPose.Line l = this.lines[action];
        if (l == null) {
            Move move = Move.of(action);
            l = this.lines[action] = move == null ? DuelistMoves.common(this.role, action) : DuelistMoves.attack(this.role, move);
        }
        l.at(t, this.stance, out);
    }

    @Override
    public void setupAnim(DuelistRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks + s.seed * 7.0F;
        float walk = Math.min(1.0F, s.walkAnimationSpeed * 1.5F);
        float step = s.walkAnimationPos * 0.6662F;
        float t = s.actionTicks;
        boolean dying = s.deathTime > 0;
        boolean idle = s.action == CurseBase.IDLE;
        this.stand(s, age, walk, step);
        if (dying) {
            if (this.death == null) {
                this.death = DuelistMoves.death(this.role);
            }
            this.death.at(s.deathTime, this.stance, this.now);
        } else {
            act(s.action, t, this.now);
            if (t < BLEND && s.previous != s.action) {
                act(s.previous, s.previousTicks, this.before);
                DuelistPose.mix(this.now, this.before, 1.0F - ramp(t, 0, BLEND));
            }
            this.alive(s, age);
        }
        this.apply(s, dying ? 1.0F - ramp(s.deathTime, 0, 10) : idle || Move.of(s.action) != null ? 1.0F : 0.35F, idle ? walk : 0.0F);
        this.hang(age, walk, step, dying ? 0.0F : 0.35F * walk + (s.action == Move.DASH.action() ? hold(t, 12, 15, 26, 32) : 0.0F));
        this.extras(s, age, dying);
        if (dying) {
            this.vanish(s.deathTime, age);
        } else if (s.action == Move.BLINK.action()) {
            // thin as a line, gone, and back behind somebody
            float gone = hold(t, 7, 9.5F, 10, 12.5F);
            this.rig.xScale = this.rig.zScale = 1.0F - 0.96F * gone;
            this.rig.yScale = 1.0F + 0.25F * gone;
        }
    }

    /** Stance, breath, talk and steps. */
    private void stand(DuelistRenderState s, float age, float walk, float step) {
        float[] v = this.stance;
        System.arraycopy(this.calm, 0, v, 0, v.length);
        if (this.fidget != null) {
            DuelistPose.mix(v, this.fidget, hold(age % 290.0F, 180, 194, 226, 242) * (1.0F - s.talking));
        }
        DuelistPose.mix(v, this.talk, s.talking * (0.85F + 0.15F * Mth.sin(age * 0.21F)));
        DuelistPose.mix(v, this.fight, ramp(s.fighting, 0, 1));

        float breath = Mth.sin(age * 0.085F);
        v[TORSO] += 0.018F * breath;
        v[TORSO + 2] += 0.012F * Mth.sin(age * 0.031F);
        v[HEAD] += s.talking * (0.05F * Mth.sin(age * 0.47F) + 0.035F * Mth.sin(age * 0.19F));
        v[HEAD + 2] += 0.025F * Mth.sin(age * 0.037F);
        v[ARMS] += 0.03F * breath + s.talking * 0.1F * Mth.sin(age * 0.23F);
        v[ARMS + 1] += 0.02F * breath;
        v[ARMS + 5] -= 0.02F * breath;
        v[ARMS + 6] += 0.02F * breath;
        v[ARMS + 8] += s.talking * 0.12F * Mth.sin(age * 0.29F + 1.0F);
        float bob = s.fighting * (1.0F - walk) * 0.06F * Mth.sin(age * 0.24F); // light on their feet
        for (int i = 0; i < 2; i++) {
            v[LEGS + i * 3] -= bob;
            v[LEGS + i * 3 + 2] += bob * 2.0F;
        }
        if (this.role == Role.HUSK || this.role == Role.PAPER_EATER) { // never quite still
            float twitch = Mth.sin(age * 0.05F) > 0.8F ? Mth.sin(age * 2.3F) : 0.0F;
            v[HEAD + 1] += 0.08F * twitch;
            v[HEAD + 2] += 0.12F * twitch;
        }
        if (walk <= 0.01F) {
            return;
        }

        float run = ramp(s.walkAnimationSpeed, 0.55F, 1.0F);
        float free = this.freeArms() * walk;
        for (int i = 0; i < 2; i++) {
            float phase = step + i * Mth.PI;
            int leg = LEGS + i * 3;
            v[leg] = Mth.lerp(walk, v[leg], Mth.cos(phase) * (0.65F + 0.3F * run) - 0.12F * run + v[leg] * 0.25F);
            v[leg + 1] *= 1.0F - 0.6F * walk;
            v[leg + 2] = Mth.lerp(walk, v[leg + 2], 0.1F + Math.max(0.0F, Mth.sin(phase)) * (0.9F + 0.6F * run) + v[leg + 2] * 0.3F);
            int arm = ARMS + i * 5;
            v[arm] = Mth.lerp(free, v[arm], -Mth.cos(phase) * (0.55F + 0.35F * run));
            v[arm + 1] = Mth.lerp(free, v[arm + 1], 0.1F);
            v[arm + 2] *= 1.0F - free;
            v[arm + 3] = Mth.lerp(free, v[arm + 3], -0.35F - 0.95F * run);
            v[arm + 4] = Mth.lerp(free, v[arm + 4], 0.12F);
            if (this.role == Role.RIME) { // she does not run, she glides
                v[leg + 2] *= 0.5F;
                v[arm] = Mth.lerp(run, v[arm], 0.6F);
                v[arm + 1] = Mth.lerp(run, v[arm + 1], 0.45F);
                v[arm + 3] = Mth.lerp(run, v[arm + 3], -0.1F);
            }
        }
        v[TORSO] += (0.05F + 0.2F * run) * walk;
        v[TORSO + 1] = v[TORSO + 1] * (1.0F - 0.7F * walk) + 0.1F * walk * Mth.cos(step);
        v[MOVE + 1] += 1.1F * run * walk * Math.abs(Mth.sin(step));
    }

    /** How much the arms swing with the steps. */
    private float freeArms() {
        return switch (this.role) {
            case KOYOMI, MOTH_MOTHER, TALLOW, GLASS, RAILMAN, PAPER_EATER, YUNO -> 0.15F;
            case TETSU, ROKU, HUSK, MARROW, HOLLOW_KING, SILT -> 0.35F;
            default -> 0.75F;
        };
    }

    /** Small movement on top of the postures: strain, shots, heavy breath. */
    private void alive(DuelistRenderState s, float age) {
        float[] v = this.now;
        float t = s.actionTicks;
        float shake = 0;
        Move move = Move.of(s.action);
        if (move == Move.BEAM) {
            shake = t < move.hit ? 0.35F * ramp(t, 8, move.hit) : 1.0F - ramp(t, move.hit + 18, move.hit + 22);
        } else if (move == Move.NOVA) {
            shake = 0.7F * hold(t, 8, 22, move.hit - 1, move.hit);
        } else if (s.action == TalkingBoss.PHASE) {
            shake = hold(t, 6, 20, 23, 24);
        } else if (s.action == TalkingBoss.STAGGER) {
            float heave = Mth.sin(t * 0.26F) * hold(t, 6, 14, 46, 58);
            v[TORSO] += 0.07F * heave;
            v[HEAD] += 0.06F * heave;
        } else if (move == Move.VOLLEY && t >= move.hit && t < move.hit + 24) {
            // each shot leaves one hand, in turn
            float shot = t - move.hit;
            int hand = (int) (shot / 3) % 2;
            float kick = 1.0F - shot % 3 / 3;
            v[ARMS + hand * 5] -= 0.4F * kick;
            v[ARMS + hand * 5 + 3] += 0.3F * kick;
            v[TORSO + 1] += (hand == 0 ? -0.12F : 0.12F) * kick;
        }
        if (shake > 0) {
            v[TORSO + 2] += 0.022F * shake * Mth.sin(age * 2.9F);
            v[ARMS] += 0.03F * shake * Mth.sin(age * 3.7F);
            v[ARMS + 5] += 0.03F * shake * Mth.sin(age * 3.3F + 1);
        }
    }

    /** Posture to parts. {@code look}: how far the eyes follow the target. */
    private void apply(DuelistRenderState s, float look, float walk) {
        float[] v = this.now;
        float lookY = Mth.clamp(s.yRot, -70.0F, 70.0F) * Mth.DEG_TO_RAD * look;
        float lookX = Mth.clamp(s.xRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD * look;
        this.rig.x += v[MOVE];
        this.rig.y -= v[MOVE + 1];
        this.rig.z += v[MOVE + 2];
        this.rig.xRot = v[RIG];
        this.rig.yRot = v[RIG + 1];
        this.rig.zRot = v[RIG + 2];

        float reach = 1.5F; // lower than this it sits
        for (int i = 0; i < 2; i++) {
            float thigh = v[LEGS + i * 3];
            float out = v[LEGS + i * 3 + 1];
            float shin = thigh + v[LEGS + i * 3 + 2];
            this.legs[i].xRot = thigh;
            this.legs[i].zRot = i == 0 ? out : -out;
            this.shins[i].xRot = v[LEGS + i * 3 + 2];
            // flat on the ground, but on its toes when the shin lies down
            this.shoes[i].xRot = -shin * (1.0F - 0.55F * walk) * (1.0F - ramp(shin, 0.9F, 1.5F)) + 0.35F * ramp(shin, 1.0F, 1.5F);
            this.shoes[i].zRot = -this.legs[i].zRot;
            float knee = 6.0F * Mth.cos(thigh);
            reach = Math.max(reach, Mth.cos(out) * Math.max(knee + 6.0F * Mth.cos(shin), knee + 1.7F * ramp(shin, 0.6F, 1.4F)));
        }
        this.hips.y += (12.0F - reach) * Mth.cos(v[RIG]);

        this.torso.xRot = v[TORSO];
        this.torso.yRot = v[TORSO + 1];
        this.torso.zRot = v[TORSO + 2];
        this.head.xRot = v[HEAD] + lookX - v[TORSO] * 0.8F;
        this.head.yRot = v[HEAD + 1] + lookY - v[TORSO + 1] * 0.9F;
        this.head.zRot = v[HEAD + 2] - v[TORSO + 2];
        for (int i = 0; i < 2; i++) {
            int a = ARMS + i * 5;
            float side = i == 0 ? 1.0F : -1.0F;
            this.arms[i].xRot = v[a];
            this.arms[i].zRot = v[a + 1] * side;
            this.arms[i].yRot = -v[a + 2] * side;
            this.fores[i].xRot = v[a + 3];
            this.fores[i].yRot = -v[a + 4] * side;
            ModelPart w = this.weapons[i];
            if (w != null) {
                w.xRot = v[i == 0 ? WEAPON : WEAPON + 3];
                w.yRot = -v[WEAPON + 1] * side;
                w.zRot = v[WEAPON + 2] * side;
            }
        }
    }

    /** Everything that hangs lags behind and never quite stops. */
    private void hang(float age, float walk, float step, float rush) {
        float wind = Mth.sin(age * 0.09F) * 0.03F;
        float lean = Mth.clamp(this.torso.xRot, -0.4F, 0.6F);
        this.hanging.forEach((p, free) -> {
            // upright while the body leans, streaming back in a rush
            p.xRot += free * (wind + 0.12F * walk * Mth.sin(step * 2.0F - 0.8F)) + Math.min(1.0F, free) * 0.9F * rush - 0.7F * lean;
            p.zRot += free * (wind * 0.8F + 0.09F * walk * Mth.cos(step - 0.5F));
        });
        for (int i = 0; i < 2; i++) {
            float out = i == 0 ? 1.0F : -1.0F;
            float thigh = this.legs[i].xRot;
            ModelPart front = this.fronts[i];
            if (front != null) {
                front.xRot = Math.min(thigh, 0.0F) - 0.05F + wind * 0.6F;
                front.zRot = this.legs[i].zRot * 0.8F;
            }
            ModelPart tail = this.tails[i];
            if (tail != null) {
                // a foot far behind pushes the cloth as well
                tail.xRot = Math.max(Math.max(thigh, thigh + this.shins[i].xRot * 0.45F), 0.0F) + 0.06F + wind * out + 0.7F * rush;
                tail.zRot = this.legs[i].zRot * 0.8F;
            }
            ModelPart flank = this.flanks[i];
            if (flank != null) {
                flank.xRot = thigh * 0.5F + 0.35F * rush;
                flank.zRot = out * (Math.abs(this.legs[i].zRot) + 0.05F + wind);
            }
        }
        ModelPart tutu = get("tutu");
        if (tutu != null) {
            tutu.xRot += 0.08F * walk * Mth.sin(step * 2.0F) - 0.6F * this.torso.xRot * 0.3F;
            tutu.zRot += 0.07F * walk * Mth.cos(step);
        }
    }

    private @Nullable ModelPart get(String name) {
        return this.find.apply(name);
    }

    /** What only one of them has. */
    private void extras(DuelistRenderState s, float age, boolean dying) {
        float t = s.actionTicks;
        Move move = dying ? null : Move.of(s.action);
        float end = dying ? s.deathTime : 0.0F;
        switch (this.role) {
            case HARU, NAGI -> this.rope(s, age, move);
            case YUNO -> this.plumb(get("lantern"), 0.1F * Mth.sin(age * 0.11F));
            case SORA -> {
                for (int i = 0; i < 2; i++) {
                    ModelPart first = get("stream_" + i + 0);
                    first.xRot -= this.torso.xRot * 0.9F;
                    for (int k = 0; k < 4; k++) {
                        ModelPart p = get("stream_" + i + k);
                        p.xRot += 0.2F * Mth.sin(age * 0.2F - k * 1.1F + i * 2);
                        p.yRot += 0.16F * Mth.sin(age * 0.13F - k * 0.9F + i);
                    }
                }
            }
            case TALLOW -> {
                ModelPart flame = get("flame");
                flame.xRot = -this.torso.xRot - this.head.xRot + 0.06F * Mth.sin(age * 0.31F);
                flame.zRot = -this.torso.zRot - this.head.zRot + 0.08F * Mth.sin(age * 0.23F);
                float size = (1.0F + 0.1F * Mth.sin(age * 0.9F) + (s.phase2 ? 0.35F : 0.0F) + (move == null ? 0.0F : 0.4F * hold(t, 0, move.hit, move.hit + 6, move.end))) * (1.0F - ramp(end, 20, 60));
                flame.xScale = flame.zScale = 0.35F + 0.65F * size;
                flame.yScale = Math.max(size * (1.0F + 0.08F * Mth.sin(age * 1.3F)), 0.01F);
                get("flame_tip").xRot = 0.2F * Mth.sin(age * 0.57F);
            }
            case SILT -> {
                for (int i = 0; i < 5; i++) {
                    get("weed_" + i).xRot -= 0.5F * this.torso.xRot - 0.04F * Mth.sin(age * 0.07F + i);
                }
            }
            case MOTH_MOTHER -> {
                // folded like curtains until there is a reason
                float open = 0.2F + 0.35F * s.fighting + 0.45F * (move == null ? s.action == TalkingBoss.PHASE ? hold(t, 20, 25, 40, 46) : 0.0F : hold(t, 0, move.hit, move.hit + 10, move.end)) - 0.2F * ramp(end, 0, 40);
                float beat = Mth.sin(age * (s.fighting > 0.5F ? 0.55F : 0.12F)) * (0.06F + 0.12F * open);
                for (int i = 0; i < 2; i++) {
                    float side = i == 0 ? 1.0F : -1.0F;
                    String name = i == 0 ? "right_" : "left_";
                    ModelPart wing = get(name + "wing");
                    wing.yRot += side * (1.15F * (1.0F - open) + beat);
                    wing.zRot += side * (0.3F * open - 0.2F);
                    wing.xRot += 0.08F - this.torso.xRot * 0.5F;
                    ModelPart low = get(name + "wing_low");
                    low.yRot += side * (1.3F * (1.0F - open) + beat * 0.7F);
                    low.zRot += side * -0.12F * open;
                    low.xRot += 0.05F - this.torso.xRot * 0.5F;
                    ModelPart feeler = get(name + "feeler");
                    feeler.xRot += 0.1F * Mth.sin(age * 0.17F + i * 1.3F);
                    feeler.zRot += 0.08F * Mth.sin(age * 0.11F + i * 2.0F);
                }
            }
            case RIME -> this.rig.y -= 2.0F * this.rig.yScale; // on her blades
            case SQUALL -> {
                // nobody inside: the coat blows up and falls flat
                float gust = 1.0F + 0.07F * Mth.sin(age * 0.37F) + (move == null ? 0.0F : 0.12F * hold(t, 0, move.hit, move.hit + 4, move.end));
                this.torso.xScale = this.torso.zScale = gust;
                get("whirl").yRot = age * 0.35F;
            }
            case PAPER_EATER -> {
                ModelPart jaw = get("jaw");
                jaw.xRot += 0.3F * s.talking * Math.abs(Mth.sin(age * 0.45F)) + 0.04F * Mth.sin(age * 0.09F)
                    + (move == null ? 0.0F : 0.55F * hold(t, 0, move.hit, move.hit + 5, move.end)) + 0.5F * ramp(end, 6, 30);
                for (int i = 0; i < 5; i++) {
                    ModelPart strip = get("strip_" + i);
                    strip.xRot += 0.06F * Mth.sin(age * 0.12F + i * 1.7F) - this.torso.xRot * (i < 3 ? 0.5F : 0.95F);
                    strip.zRot += 0.05F * Mth.sin(age * 0.09F + i * 2.3F);
                }
            }
            default -> {
            }
        }
    }

    /** Turns a part of the right weapon so that it hangs straight down. */
    private void plumb(ModelPart p, float swing) {
        ModelPart w = this.weapons[0];
        p.xRot = swing - (this.torso.xRot + this.arms[0].xRot + this.fores[0].xRot + w.xRot);
    }

    /** Chain and hook line: a stiff line in a blow, hanging and swinging otherwise. The hook flies out and back. */
    private void rope(DuelistRenderState s, float age, @Nullable Move move) {
        ModelPart w = this.weapons[0];
        float t = s.actionTicks;
        float taut = 0.0F;
        if (move != null) {
            taut = move == Move.COMBO ? ramp(t, 4, 8) * (1.0F - ramp(t, 29, 35)) : hold(t, move.hit - 5, move.hit, move.hit + 12, move.end);
        }
        float hang = Mth.HALF_PI - (this.torso.xRot + this.arms[0].xRot + this.fores[0].xRot) + 0.12F * Mth.sin(age * 0.1F);
        w.xRot = Mth.lerp(taut, hang, w.xRot);
        w.yRot *= taut;
        for (int i = 0; i < 4; i++) {
            ModelPart p = get("rope_" + i);
            // what is too long for his arm lies on the ground; in a blow the end comes last
            float low = 13.0F - 5.0F * i < 5.0F ? -0.75F : 0.0F;
            p.xRot = Mth.lerp(taut, low + 0.06F * Mth.sin(age * 0.1F - i * 0.7F), 0.12F * Mth.sin(age * 1.1F - i));
            p.yRot = move == Move.COMBO ? -0.22F * taut * Mth.cos((t - 8) * Mth.PI / 8) : 0.0F;
        }
        if (this.role == Role.NAGI) {
            float far = move == Move.PULL ? hold(t, move.hit - 3, move.hit, move.hit + 4, move.hit + 12) : move == Move.HEAVY ? hold(t, 8, 18, 24, 32) * 0.4F : 0.0F;
            for (int i = 0; i < 4; i++) {
                get("rope_" + i).zScale = 1.0F + 0.45F * far; // each one stretches those behind it as well
            }
            get("hook").zScale = 1.0F / (float) Math.pow(1.0F + 0.45F * far, 4);
        }
    }

    /** The end of the ones that leave no body. */
    private void vanish(float t, float age) {
        switch (DuelistMoves.end(this.role)) {
            case MELT -> {
                float sink = ramp(t, 56, 98);
                this.rig.yScale = 1.0F - 0.86F * sink;
                this.rig.xScale = this.rig.zScale = 1.0F + 0.4F * sink;
                // scaled around the middle of the body, which has to come down with it
                this.rig.y = 24.0F - (24.0F - this.rig.y) * this.rig.yScale;
                this.rig.zRot += 0.05F * Mth.sin(age * 0.5F) * hold(t, 40, 60, 80, 96);
            }
            case SHRED -> {
                float thin = ramp(t, 74, 97);
                this.rig.xScale = this.rig.zScale = 1.0F - 0.95F * thin;
                this.rig.yScale = 1.0F + 0.3F * thin;
                this.torso.zRot += 0.04F * Mth.sin(age * 3.1F) * hold(t, 30, 50, 80, 90);
            }
            case SINK -> this.rig.y += 40.0F * ramp(t, 50, 99); // the ice opens and closes again
            case BREAK -> {
                // piece by piece: arms, head, and then nothing holds the rest up
                float fold = snap(t, 76, 88);
                for (int i = 0; i < 2; i++) {
                    float drop = snap(t, 44 + i * 9, 54 + i * 9);
                    float side = i == 0 ? 1.0F : -1.0F;
                    this.arms[i].x -= side * 3.0F * drop;
                    this.arms[i].y = Mth.lerp(drop, this.arms[i].y, 5.0F);
                    this.arms[i].xRot = Mth.lerp(drop, this.arms[i].xRot, 0.2F);
                    this.arms[i].zRot = Mth.lerp(drop, this.arms[i].zRot, side * 1.45F);
                    this.fores[i].xRot *= 1.0F - drop;
                }
                float off = snap(t, 62, 75);
                this.head.z -= 9.0F * off;
                this.head.y = Mth.lerp(off, this.head.y, 3.5F);
                this.head.zRot = Mth.lerp(off, this.head.zRot, 1.3F);
                this.head.xRot = Mth.lerp(off, this.head.xRot, 0.2F);
                this.torso.xRot += 0.9F * fold;
                this.torso.yScale = 1.0F - 0.55F * fold;
            }
            default -> {
            }
        }
    }

    /** Lamps, eyes and lightning: 0 to 1. */
    static float glow(DuelistRenderState s) {
        if (s.deathTime > 0) {
            return 0.8F * (1.0F - ramp(s.deathTime, 25, 80));
        }
        Move move = Move.of(s.action);
        float work = move == null ? 0.0F : hold(s.actionTicks, 0, move.hit - 2, move.hit + 4, move.end);
        float dim = s.action == TalkingBoss.STAGGER ? 0.4F * hold(s.actionTicks, 0, 8, 50, 62) : 0.0F;
        return 0.55F + (s.phase2 ? 0.25F : 0.0F) + 0.3F * work - dim + 0.05F * Mth.sin((s.ageInTicks + s.seed) * 0.12F);
    }
}
