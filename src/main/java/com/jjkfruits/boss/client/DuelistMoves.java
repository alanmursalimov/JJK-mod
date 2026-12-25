package com.jjkfruits.boss.client;

import static com.jjkfruits.boss.client.DuelistPose.Line.line;
import static com.jjkfruits.boss.client.DuelistPose.pose;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.boss.Move;
import com.jjkfruits.boss.Role;
import com.jjkfruits.boss.TalkingBoss;
import com.jjkfruits.boss.client.DuelistPose.Line;
import com.jjkfruits.curse.CurseBase;

/** How everybody stands, fights, staggers and dies. The ticks are those of {@link Move} and of Duelist. */
final class DuelistMoves {
    /** What is in the hands decides how a blow looks. ROPE is a blade that hangs. */
    enum Arms { FIST, BLADE, ROPE, POLE, TWIN }

    /** How it ends, over {@link TalkingBoss#DEATH_TICKS}. */
    enum End { KNEEL, STAND, SIT, MELT, SHRED, SINK, BREAK }

    private DuelistMoves() {
    }

    static Arms arms(Role role) {
        return switch (role) {
            case HARU, NAGI -> Arms.ROPE;
            case RAILMAN, SABLE, HOLLOW_KING, YUNO -> Arms.BLADE;
            case TETSU, ROKU, HUSK, MARROW -> Arms.POLE;
            case BENI, GLASS -> Arms.TWIN;
            default -> Arms.FIST;
        };
    }

    static End end(Role role) {
        return switch (role) {
            case RAILMAN -> End.STAND;
            case MARROW -> End.SIT;
            case HUSK, TALLOW, SILT, SQUALL -> End.MELT;
            case PAPER_EATER -> End.SHRED;
            case RIME -> End.SINK;
            case GLASS, HOLLOW_KING -> End.BREAK;
            default -> End.KNEEL;
        };
    }

    // --- Standing ----------------------------------------------------------------------------------------------------

    private static DuelistPose loose() {
        return pose().both(0, 0.07F, 0, -0.16F, 0.05F).stand().weapon(0.45F);
    }

    /** Left hand on the hip. */
    private static DuelistPose hip(DuelistPose p) {
        return p.left(0.25F, 0.72F, 0, -1.55F, 1.35F);
    }

    /** Both hands on an upright shaft beside the right foot. */
    private static DuelistPose shaft() {
        return pose().right(-0.35F, 0.14F, 0, -0.85F, 0).left(0, 0.08F, 0, -0.2F, 0.05F).stand().weapon(-0.37F);
    }

    /** While it only stands there. */
    static DuelistPose calm(Role role) {
        return switch (role) {
            // one foot already on the way
            case HARU -> loose().left(-0.35F, 0.12F, 0.1F, -1.15F, 0.5F).torso(0.05F, 0.08F, 0).legs(0.12F, 0.06F, 0.12F, -0.18F, 0.06F, 0.12F).head(0, 0, 0.05F);
            case TETSU -> hip(shaft()).torso(-0.05F, 0, 0).head(0.02F, 0, 0.08F).legs(0, 0.16F, 0.03F, 0, 0.16F, 0.03F);
            case BENI -> pose().right(-0.35F, 0.12F, 0.1F, -2.15F, 0.1F).left(0.25F, 0.65F, 0, -1.5F, 1.2F).weapon(0.35F).torso(-0.06F, 0, 0.04F).head(-0.04F, 0, 0.08F).legs(0.02F, 0.14F, 0.02F, -0.1F, 0.14F, 0.1F);
            case KOYOMI -> pose().both(0.4F, 0.12F, 0, -0.9F, 2.1F).stand().head(0.06F, 0, 0);
            case NAGI -> loose().left(0, 0.1F, 0, -0.25F, 0.1F).torso(0.02F, 0, -0.03F).head(0.03F, 0, -0.05F).legs(0.03F, 0.1F, 0.04F, -0.06F, 0.1F, 0.08F);
            // leans on his oar
            case ROKU -> pose().right(-0.95F, 0.05F, 0.1F, -0.75F, 0.25F).left(-1.1F, 0, 0.35F, -0.7F, 0.45F).weapon(0.12F).torso(0.2F, 0, 0.04F).head(-0.05F, 0, 0.06F).legs(0.1F, 0.1F, 0.12F, -0.2F, 0.1F, 0.2F);
            case SORA -> pose().right(0.1F, 0.2F, 0, -0.35F, 0.1F).left(-0.1F, 0.28F, 0, -0.35F, 0).legs(0.14F, 0.05F, 0.35F, -0.05F, 0.05F, 0.05F).torso(-0.04F, 0, -0.04F).head(-0.08F, 0, 0.06F);
            case YUNO -> pose().right(-0.75F, 0.08F, 0.12F, -0.6F, 0.1F).left(-0.3F, 0, 0.12F, -1.3F, 1.0F).weapon(1.2F).stand().head(-0.06F, 0, 0.06F);
            // hung up by the shoulders
            case HUSK -> pose().right(-0.2F, 0.95F, 0, -0.55F, 0).left(0.05F, 1.15F, 0, -0.75F, 0).weapon(0.5F).legs(0.05F, 0.02F, 0.12F, -0.05F, 0.02F, 0.2F).torso(0.12F, 0, 0.08F).head(0.42F, 0, 0.3F);
            case TALLOW -> pose().right(-0.35F, 0.35F, 0, -1.25F, 0.85F).left(-0.3F, 0.35F, 0, -1.15F, 0.9F).stand().torso(-0.05F, 0, 0).head(0.02F, 0, 0.05F);
            case SILT -> pose().both(-0.12F, 0.22F, 0, -0.3F, 0.15F).legs(-0.15F, 0.2F, 0.3F, -0.15F, 0.2F, 0.3F).torso(0.28F, 0, 0).head(0.1F, 0, 0.1F);
            case MOTH_MOTHER -> pose().both(-0.35F, 0.3F, 0, -0.95F, 0.75F).stand().torso(0.03F, 0, 0).head(0.08F, 0, 0.14F);
            case MARROW -> hip(shaft()).torso(0.1F, 0, 0).head(-0.02F, 0, -0.08F);
            // admires a hand
            case GLASS -> pose().right(-0.6F, 0.12F, 0.1F, -1.9F, 0.3F).left(0.1F, 0.3F, 0, -0.35F, 0.1F).weapon(0.9F).torso(-0.05F, 0.15F, 0.03F).head(0.04F, 0, 0.12F).legs(0.03F, 0.02F, 0.02F, -0.08F, 0, 0.08F);
            case RAILMAN -> pose().right(-0.05F, 0.1F, 0, -0.25F, 0).left(-0.45F, 0.05F, 0.1F, -1.6F, 0.55F).weapon(1.2F).stand().torso(-0.04F, 0, 0).head(0.05F, 0, 0);
            case RIME -> pose().both(0.12F, 0.4F, 0, -0.25F, 0.15F).legs(0.18F, 0.04F, 0.2F, -0.1F, 0.02F, 0.05F).torso(-0.02F, 0, 0.03F).head(-0.05F, 0, -0.06F);
            case SQUALL -> pose().right(-0.2F, 0.55F, 0, -0.6F, 0).left(0.05F, 0.5F, 0, -0.8F, 0.1F).stand().torso(0.06F, 0, 0).head(0, 0, 0.1F);
            case SABLE -> loose().left(0.2F, 0.25F, 0, -0.8F, 0.9F).torso(-0.03F, 0.2F, 0).head(0.05F, 0, -0.04F).legs(0.1F, 0.14F, 0.05F, -0.14F, 0.12F, 0.1F);
            case PAPER_EATER -> pose().both(-0.45F, 0.12F, 0.1F, -1.5F, 0.55F).stand().torso(0.3F, 0, 0).head(-0.02F, 0, 0.1F);
            // both hands on the pommel, the point in the ground
            case HOLLOW_KING -> pose().right(-0.95F, 0, 0.45F, -0.55F, 0.25F).left(-0.95F, 0, 0.45F, -0.55F, 0.25F).weapon(3.0F).legs(0, 0.2F, 0.03F, 0, 0.2F, 0.03F).torso(-0.04F, 0, 0).head(0.08F, 0, 0);
        };
    }

    /** What some do now and then while they wait; null for the others. */
    static @Nullable DuelistPose fidget(Role role) {
        DuelistPose p = calm(role).copy();
        return switch (role) {
            case HARU -> p.left(-0.75F, 0.02F, 0.2F, -1.75F, 0.55F).head(0.32F, 0.25F, 0); // what time is it?
            case TETSU -> p.left(-1.0F, 0.05F, 0.3F, -1.9F, 0.2F).head(0.1F, 0, 0.1F);
            case BENI -> p.right(-0.55F, 0.15F, 0.1F, -1.35F, 0.4F).left(-0.55F, 0.15F, 0.1F, -1.35F, 0.4F).weapon(0.9F).head(0.15F, 0, 0);
            case KOYOMI -> p.right(-1.0F, 0.02F, 0.35F, -2.0F, 0.3F).head(0.1F, 0, 0); // the glasses
            case NAGI, SABLE -> p.head(-0.02F, 0.45F, 0);
            case ROKU -> p.left(-0.75F, 0.02F, 0.3F, -1.95F, 0.4F).head(0, 0, -0.1F); // strokes the beard
            case SORA -> p.legs(-0.6F, 0.06F, 1.3F, 0, 0.05F, 0.02F).both(-0.1F, 1.0F, 0, -0.2F, 0).head(-0.3F, 0, 0).move(0, 1.5F, 0);
            case YUNO -> p.right(-1.6F, 0.05F, 0.1F, -0.35F, 0.1F).head(-0.25F, 0, -0.08F);
            case HUSK -> p.head(-0.25F, 0.5F, -0.55F);
            case TALLOW -> p.right(-1.0F, 0.1F, 0.4F, -1.8F, 0.3F).torso(0.12F, 0, 0).head(0.15F, 0, -0.1F);
            case SILT -> p.right(-0.6F, 0.15F, 0.1F, -1.1F, 0.3F).head(0.35F, 0.35F, 0);
            case MOTH_MOTHER -> p.both(-0.9F, 0.45F, 0, -0.9F, -0.1F).head(0, -0.2F, -0.25F);
            case MARROW -> p.left(-1.0F, 0.1F, 0.3F, -1.9F, 0.35F).head(-0.1F, 0.3F, 0.1F);
            case GLASS -> p.right(-1.35F, 0.02F, 0.2F, -1.75F, 0.4F).head(0.02F, -0.35F, -0.1F);
            case RAILMAN -> p.left(-0.8F, 0, 0.2F, -1.55F, 0.45F).head(0.38F, 0.2F, 0); // the watch
            case RIME -> p.both(-0.3F, 1.2F, 0, -0.2F, 0).legs(0.75F, 0.05F, 0.3F, -0.05F, 0.02F, 0.08F).torso(0.3F, 0, 0).head(-0.15F, 0, 0);
            case SQUALL -> p.both(-0.6F, 1.0F, 0, -0.9F, -0.2F).torso(-0.15F, 0, 0).head(-0.2F, 0.3F, -0.15F);
            case PAPER_EATER -> p.right(-1.0F, 0.02F, 0.3F, -1.7F, 0.4F).head(0.2F, 0.2F, -0.15F);
            case HOLLOW_KING -> p.head(-0.05F, 0.45F, 0.05F);
        };
    }

    /** Between the attacks. */
    static DuelistPose fight(Role role) {
        return switch (role) {
            case HARU, NAGI -> pose().right(-0.35F, 0.45F, 0, -1.2F, 0).left(-0.8F, 0.1F, 0.15F, -1.0F, 0.3F).weapon(1.0F).ready().torso(0.12F, 0.3F, 0);
            case TETSU, ROKU, HUSK, MARROW -> pose().right(-0.2F, 0.3F, 0, -1.15F, 0.55F).left(-0.75F, 0.05F, 0.35F, -0.7F, 0.35F).weapon(1.2F, 0.35F, 0).ready().torso(0.16F, 0.4F, 0);
            case BENI, GLASS -> pose().both(-0.6F, 0.35F, 0, -1.25F, 0.15F).weapon(0.6F).ready().torso(0.1F, 0.15F, 0);
            case SORA -> pose().right(-0.7F, 0.3F, 0, -0.95F, 0).left(-0.25F, 0.45F, 0, -0.6F, 0).legs(0.35F, 0.08F, 0.75F, -0.25F, 0.08F, 0.35F).torso(0.05F, 0.2F, 0);
            case TALLOW -> pose().both(-0.75F, 0.5F, 0, -1.0F, 0.1F).wide().torso(0.1F, 0, 0);
            case SILT -> pose().both(-0.65F, 0.4F, 0, -0.5F, 0.2F).legs(-0.4F, 0.25F, 0.7F, -0.4F, 0.25F, 0.7F).torso(0.42F, 0, 0);
            case RIME -> pose().right(-0.45F, 0.7F, 0, -0.3F, 0).left(0.35F, 0.6F, 0, -0.25F, 0).legs(0.55F, 0.08F, 0.5F, -0.35F, 0.06F, 0.55F).torso(0.24F, 0.15F, 0);
            case RAILMAN, SABLE -> pose().right(0.05F, 0.3F, 0, -0.45F, 0).left(-0.45F, 0.12F, 0.1F, -0.9F, 0.3F).weapon(0.55F).ready().torso(0.12F, 0.3F, 0);
            case HOLLOW_KING -> pose().right(-0.35F, 0.25F, 0, -1.0F, 0.25F).left(-0.75F, 0, 0.45F, -0.95F, 0.45F).weapon(1.0F, 0.3F, 0).wide().torso(0.12F, 0.35F, 0);
            case SQUALL -> pose().both(-0.5F, 0.75F, 0, -0.7F, 0).ready().torso(0.16F, 0, 0);
            case PAPER_EATER -> pose().both(-0.8F, 0.45F, 0, -1.0F, 0).ready().torso(0.42F, 0.1F, 0);
            // the ones who fight from a distance keep one hand open
            default -> pose().right(-0.8F, 0.2F, 0, -0.85F, 0).left(-0.2F, 0.18F, 0, -0.75F, 0.25F).ready().torso(0.06F, -0.12F, 0);
        };
    }

    /** One hand goes along with the words; the free one, if there is a weapon. */
    static DuelistPose talk(Role role) {
        DuelistPose p = calm(role).copy();
        return switch (role) {
            case HUSK, SILT -> p.head(-0.1F, 0, 0.1F);
            case YUNO -> p.head(-0.12F, 0, -0.06F);
            case TALLOW, BENI, SQUALL, PAPER_EATER, MOTH_MOTHER -> p.both(-0.5F, 0.4F, 0, -1.25F, -0.2F).weapon(0.4F);
            case KOYOMI, SORA, RIME -> p.right(-0.62F, 0.2F, 0, -1.35F, -0.05F);
            case HOLLOW_KING -> p.left(-0.7F, 0.35F, 0, -1.1F, -0.1F);
            default -> p.left(-0.62F, 0.2F, 0, -1.35F, -0.05F);
        };
    }

    // --- What every boss has -----------------------------------------------------------------------------------------

    static Line common(Role role, int action) {
        return switch (action) {
            case CurseBase.DODGE -> line()
                .to(2, pose().both(-0.5F, 0.6F, 0, -0.9F, 0.1F).weapon(0.8F).crouch().torso(0.45F, 0.35F, -0.3F).move(0, 1, 0))
                .to(6, pose().both(-0.3F, 0.7F, 0, -0.7F, 0).weapon(0.8F).legs(-0.6F, 0.3F, 1.1F, 0.4F, 0.3F, 0.8F).torso(0.3F, 0.3F, -0.35F).move(0, 2, 0))
                .rest(10);
            case TalkingBoss.GUARD -> {
                DuelistPose p = switch (arms(role)) {
                    case FIST -> pose().right(-1.35F, 0, 0.35F, -1.75F, 0.45F).left(-1.55F, 0, 0.35F, -1.5F, 0.5F);
                    case BLADE, ROPE -> pose().right(-1.5F, 0, 0.35F, -0.7F, 0.5F).left(-1.35F, 0, 0.35F, -1.5F, 0.2F).weapon(0.35F, 1.2F, 0);
                    case POLE -> pose().both(-1.35F, 0, 0.1F, -0.7F, 0.1F).weapon(0.4F, 1.45F, 0);
                    case TWIN -> pose().both(-1.5F, 0, 0.4F, -0.6F, 0.5F).weapon(0.3F, 0.7F, 0);
                };
                p.legs(0.35F, 0.15F, 0.6F, -0.7F, 0.12F, 0.95F).torso(0.25F, 0.12F, 0).head(0.15F, 0, 0);
                yield line().to(3, p).to(14, p).rest(19);
            }
            case TalkingBoss.STAGGER -> {
                DuelistPose p = pose().right(-0.3F, 0.15F, 0, -0.25F, 0).left(-1.0F, 0.05F, 0.3F, -1.0F, 0.6F).weapon(0.35F).kneel().torso(0.5F, 0, 0.06F).head(0.6F, 0, 0.12F);
                yield line().to(4, pose().both(-0.5F, 0.7F, 0, -0.4F, 0).weapon(0.6F).legs(0.4F, 0.1F, 0.4F, -0.3F, 0.1F, 0.1F).torso(-0.35F, -0.2F, 0.1F).head(-0.35F, 0, 0))
                    .to(12, p).to(48, p.copy().torso(0.42F, 0, -0.05F).head(0.5F, 0, -0.08F)).rest(TalkingBoss.STAGGER_TICKS);
            }
            default -> phase();
        };
    }

    /** Something gives way; at tick 24 it opens. */
    private static Line phase() {
        DuelistPose hurt = pose().right(-0.9F, 0, 0.4F, -1.5F, 0.6F).left(-0.7F, 0, 0.35F, -1.5F, 0.7F).weapon(0.8F).crouch().torso(0.6F, 0, 0).head(0.45F, 0, 0);
        DuelistPose open = pose().both(-0.55F, 1.15F, 0, -0.5F, -0.2F).weapon(0.4F).wide().torso(-0.3F, 0, 0).head(-0.4F, 0, 0);
        return line().to(10, hurt).to(20, hurt.copy().torso(0.72F, 0, 0)).hit(24, open).to(35, open.copy().torso(-0.2F, 0, 0)).rest(46);
    }

    static Line death(Role role) {
        DuelistPose reel = pose().both(-0.4F, 0.6F, 0, -0.5F, 0).weapon(0.6F).legs(0.45F, 0.12F, 0.4F, -0.25F, 0.12F, 0.1F).torso(-0.3F, -0.15F, 0.08F).head(-0.3F, 0, 0);
        DuelistPose knee = pose().right(-0.3F, 0.12F, 0, -0.2F, 0).left(-0.95F, 0.03F, 0.35F, -1.2F, 0.65F).weapon(0.45F).kneel().torso(0.4F, 0, 0).head(0.35F, 0, 0);
        DuelistPose knees = pose().both(0.02F, 0.1F, 0, -0.15F, 0).weapon(0.3F).knees().torso(0.22F, 0, 0.03F).head(-0.1F, 0, 0);
        return switch (end(role)) {
            case STAND -> {
                DuelistPose up = pose().both(0.02F, 0.12F, 0, -0.12F, 0).weapon(0.6F).legs(0.12F, 0.2F, 0.05F, -0.16F, 0.18F, 0.08F).torso(-0.04F, 0, 0).head(-0.2F, 0, 0);
                yield line().to(5, reel).to(26, up).to(52, up.copy().head(-0.28F, 0, 0.05F)).to(78, up.copy().torso(0.14F, 0, 0.02F).head(0.7F, 0, 0.1F));
            }
            case SIT -> {
                DuelistPose sit = pose().right(-0.95F, 0.12F, 0, -0.5F, 0.1F).left(0.35F, 0.35F, 0, -0.15F, 0).weapon(1.0F)
                    .legs(-1.75F, 0.15F, 1.6F, -1.5F, 0.25F, 0.1F).torso(-0.22F, 0, 0.05F).head(-0.12F, 0, 0.1F);
                yield line().to(5, reel).to(20, knee).to(40, sit).to(62, sit.copy().right(-1.3F, 0.15F, 0, -0.9F, -0.1F)).to(88, sit.copy().right(-0.85F, 0.12F, 0, -0.4F, 0).head(0.55F, 0, 0.25F));
            }
            case SINK -> line().to(6, reel).to(30, pose().both(-0.2F, 0.9F, 0, -0.2F, 0).stand().torso(-0.05F, 0, 0).head(-0.2F, 0, 0))
                .to(60, pose().both(-2.6F, 0.35F, 0, -0.3F, 0).stand().torso(-0.05F, 0, 0).head(-0.5F, 0, 0));
            case SHRED -> line().to(6, reel).to(28, knee).to(58, pose().both(-0.4F, 1.2F, 0, -0.2F, 0).stand().torso(-0.28F, 0, 0).head(-0.55F, 0, 0));
            default -> line().to(5, reel).to(22, knee).to(44, knees).to(60, knees).to(84, knees.copy().both(-0.15F, 0.08F, 0, -0.1F, 0).torso(0.5F, 0, 0.07F).head(0.85F, 0, 0.12F));
        };
    }

    // --- Attacks -----------------------------------------------------------------------------------------------------

    static Line attack(Role role, Move move) {
        Arms arms = arms(role);
        return switch (move) {
            case COMBO -> switch (arms) {
                case FIST -> claws();
                case TWIN -> twin();
                default -> cuts(arms == Arms.POLE);
            };
            case HEAVY -> heavy(role, arms);
            case DASH -> dash(role, arms);
            case BOLT -> bolt(arms);
            case VOLLEY -> {
                DuelistPose open = pose().both(-1.15F, 0.75F, 0, -0.45F, -0.35F).weapon(0.2F).wide().torso(-0.1F, 0, 0);
                yield line().to(8, pose().both(-0.7F, 0.05F, 0.3F, -1.5F, 0.6F).weapon(0.4F).ready().torso(0.25F, 0, 0)).hit(14, open).to(38, open).rest(48);
            }
            case BEAM -> beam();
            case SPIKES -> {
                DuelistPose up = pose().right(-2.7F, 0.3F, 0, -0.6F, 0).left(-0.5F, 0.3F, 0, -0.8F, 0).weapon(0.4F).ready().torso(-0.2F, 0.3F, 0);
                DuelistPose down = pose().right(-0.55F, 0.05F, 0.1F, -0.05F, 0).left(-0.3F, 0.5F, 0, -0.6F, 0).weapon(1.3F).legs(0.25F, 0.12F, 1.65F, -1.75F, 0.2F, 1.75F).torso(0.95F, -0.35F, 0).head(-0.1F, 0, 0);
                yield line().to(9, up).hit(16, down).to(31, down).rest(44);
            }
            case RAIN -> {
                DuelistPose up = pose().right(-3.0F, 0.12F, 0, -0.1F, 0).left(-0.25F, 0.35F, 0, -0.6F, 0).weapon(1.35F).legs(0.1F, 0.14F, 0.1F, -0.2F, 0.14F, 0.2F).torso(-0.12F, 0.1F, 0).head(-0.2F, 0, 0);
                DuelistPose load = up.copy().right(-2.3F, 0.2F, 0, -1.3F, 0.1F).torso(0.1F, 0.1F, 0);
                yield line().to(6, load).hit(12, up).to(24, up).to(27, load).hit(30, up).to(42, up).to(45, load).hit(48, up).to(58, up).rest(70);
            }
            case NOVA -> role == Role.TETSU || role == Role.BENI ? drum() : nova();
            case BLINK -> blink(arms);
            case PULL -> pull();
            case SUMMON -> {
                DuelistPose sign = pose().both(-1.0F, 0, 0.3F, -1.0F, 0.6F).weapon(0.2F).ready().torso(0.14F, 0, 0).head(0.1F, 0, 0);
                DuelistPose call = pose().right(-1.4F, 0.1F, -0.5F, -0.1F, 0).left(-1.0F, 0.1F, -0.7F, -0.4F, 0).weapon(1.0F).ready().torso(-0.1F, 0, 0).head(-0.08F, 0, 0);
                yield line().to(8, sign).to(16, sign.copy().torso(0.24F, 0, 0)).hit(20, call).to(28, call).rest(36);
            }
            case SLASHES -> {
                if (role == Role.RIME) {
                    yield spins();
                }
                // two fingers drawn once across and once down
                DuelistPose a = pose().right(-1.45F, 0, 0.75F, -1.5F, 0.4F).left(-0.1F, 0.25F, 0, -0.5F, 0.1F).weapon(0.6F).ready().torso(0.08F, -0.35F, 0);
                DuelistPose b = pose().right(-1.5F, 0.1F, -0.65F, -0.05F, 0).left(0.05F, 0.3F, 0, -0.4F, 0.1F).weapon(1.4F).ready().torso(-0.05F, 0.4F, 0).head(-0.08F, 0, 0.08F);
                DuelistPose c = pose().right(-2.75F, 0.2F, 0, -0.7F, 0.1F).left(0.05F, 0.3F, 0, -0.4F, 0.1F).weapon(0.6F).ready().torso(-0.18F, 0.3F, 0);
                DuelistPose e = pose().right(-0.75F, 0, 0.45F, -0.05F, 0).left(0.25F, 0.35F, 0, -0.4F, 0).weapon(0.95F).lungeRight().torso(0.35F, -0.35F, 0).head(-0.05F, 0, 0);
                yield line().to(14, a).to(19, a).hit(22, b).to(30, b).to(40, c).to(43, c).hit(46, e).to(52, e).rest(60);
            }
        };
    }

    /** Rime: two turns on one skate, the other cuts. */
    private static Line spins() {
        Line l = line();
        for (int hit : new int[] {22, 46}) {
            DuelistPose coil = pose().right(-1.2F, 0, 0.7F, -0.9F, 0.4F).left(0.3F, 0.5F, 0, -0.4F, 0).legs(0.2F, 0.05F, 0.5F, -0.5F, 0.05F, 0.9F).torso(0.25F, -0.6F, 0).rig(0, -0.5F, 0);
            DuelistPose cut = pose().both(-0.5F, 1.3F, 0, -0.1F, 0).legs(-1.35F, 0.15F, 0.1F, 0.05F, 0.03F, 0.12F).torso(-0.3F, 0, 0).rig(0, 5.6F, 0).move(0, 1, 0);
            DuelistPose out = pose().both(-0.3F, 1.0F, 0, -0.2F, 0).legs(-0.5F, 0.1F, 0.3F, 0.1F, 0.05F, 0.15F).torso(0.05F, 0, 0);
            l.to(hit - 8, coil).hit(hit, cut).to(hit + 4, out.copy().rig(0, 6.2832F, 0)).to(hit + 4.01F, out); // a full turn is no turn
        }
        return l.rest(60);
    }

    /** Both arms high, and down on whatever answers: ground or air. */
    private static Line drum() {
        DuelistPose up = pose().both(-2.95F, 0.2F, 0, -0.7F, 0.1F).weapon(0.3F).stand().torso(-0.3F, 0, 0).head(-0.2F, 0, 0);
        DuelistPose tap = pose().both(-1.1F, 0.1F, 0.1F, -0.6F, 0.1F).weapon(1.0F).legs(-0.4F, 0.2F, 0.7F, -0.4F, 0.2F, 0.7F).torso(0.25F, 0, 0);
        DuelistPose down = pose().both(-0.75F, 0.1F, 0.1F, -0.15F, 0.1F).weapon(0.75F).crouch().torso(0.6F, 0, 0);
        return line().to(5, up).hit(9, tap).to(20, up).to(23, up.copy().torso(-0.4F, 0, 0).move(0, 2, 0)).hit(Move.NOVA.hit, down).to(33, down).rest(Move.NOVA.end);
    }

    /** Wide swipes of long arms, the last with both. */
    private static Line claws() {
        return line()
            .to(5, pose().right(-1.6F, 0.2F, -1.4F, -0.7F, 0).left(-0.3F, 0.4F, 0, -0.8F, 0).ready().torso(0.2F, 0.8F, 0))
            .hit(8, pose().right(-1.35F, 0, 0.35F, -0.1F, 0).left(0.1F, 0.5F, 0, -0.6F, 0).lungeLeft().torso(0.4F, -0.5F, 0))
            .to(12, pose().right(-1.0F, 0, 0.9F, -0.4F, 0).left(-1.6F, 0.2F, -1.4F, -0.7F, 0).ready().torso(0.25F, -0.85F, 0))
            .hit(16, pose().right(0.1F, 0.5F, 0, -0.6F, 0).left(-1.35F, 0, 0.35F, -0.1F, 0).lungeRight().torso(0.4F, 0.5F, 0))
            .to(22, pose().both(-2.85F, 0.45F, 0, -0.6F, 0).ready().torso(-0.3F, 0, 0).head(-0.2F, 0, 0).move(0, 2, 0))
            .hit(26, pose().both(-0.75F, 0.1F, 0.15F, -0.1F, 0).lungeLeft().torso(0.75F, 0, 0).head(-0.1F, 0, 0))
            .to(29, pose().both(-0.65F, 0.1F, 0.15F, -0.1F, 0).lungeLeft().torso(0.78F, 0, 0))
            .rest(36);
    }

    private static Line cuts(boolean pole) {
        DuelistPose[] p = {
            pose().right(-1.5F, 0.1F, -1.25F, -0.7F, 0).weapon(1.0F).ready().torso(0.1F, 0.7F, 0),
            pose().right(-1.4F, 0, 0.3F, -0.05F, 0).weapon(1.4F).lungeRight().torso(0.25F, -0.35F, 0),
            pose().right(-1.25F, 0, 1.05F, -0.6F, 0.3F).weapon(1.3F).ready().torso(0.18F, -0.8F, 0),
            pose().right(-1.45F, 0.1F, -0.25F, -0.05F, 0).weapon(1.45F).lungeLeft().torso(0.2F, 0.25F, 0),
            pose().right(-2.9F, 0.1F, 0.1F, -0.9F, 0).weapon(0.3F).ready().torso(-0.28F, 0.2F, 0).head(-0.05F, 0, 0).move(0, 2, 0),
            pose().right(-0.95F, 0, 0.2F, -0.05F, 0).weapon(1.1F).lungeRight().torso(0.55F, -0.2F, 0).head(-0.05F, 0, 0)};
        // a shaft wants the other hand as well; a blade is balanced by the free arm
        float[][] other = pole
            ? new float[][] {{-1.3F, 0, 0.6F, -0.7F, 0.3F}, {-1.2F, 0, 0.3F, -0.8F, 0.4F}, {-1.0F, 0, 0, -1.0F, 0.3F}, {-1.3F, 0, 0.7F, -0.4F, 0.3F}, {-2.7F, 0, 0.3F, -1.0F, 0.2F}, {-0.8F, 0, 0.4F, -0.5F, 0.3F}}
            : new float[][] {{-0.7F, 0.1F, 0.2F, -1.1F, 0.3F}, {0.3F, 0.4F, 0, -0.6F, 0}, {-0.5F, 0.2F, 0, -1.1F, 0.4F}, {0.2F, 0.6F, 0, -0.5F, 0}, {-2.6F, 0, 0.35F, -1.2F, 0.3F}, {0.45F, 0.45F, 0, -0.4F, 0}};
        for (int i = 0; i < p.length; i++) {
            p[i].left(other[i][0], other[i][1], other[i][2], other[i][3], other[i][4]);
        }
        return line().to(5, p[0]).hit(8, p[1]).to(12, p[2]).hit(16, p[3]).to(22, p[4]).hit(26, p[5]).to(29, p[5]).rest(36);
    }

    private static Line twin() {
        return line()
            .to(5, pose().right(-1.5F, 0.1F, -1.25F, -0.7F, 0).left(-0.6F, 0.3F, 0, -0.9F, 0).weapon(1.0F).ready().torso(0.35F, 0.7F, 0))
            .hit(8, pose().right(-1.4F, 0, 0.3F, -0.05F, 0).left(-1.5F, 0.2F, -1.0F, -0.8F, 0).weapon(1.4F).lungeRight().torso(0.45F, -0.4F, 0))
            .to(12, pose().right(-1.0F, 0, 0.8F, -0.8F, 0.2F).left(-1.5F, 0.1F, -1.25F, -0.7F, 0).weapon(1.0F).ready().torso(0.4F, -0.75F, 0))
            .hit(16, pose().right(-0.6F, 0.4F, 0, -0.9F, 0).left(-1.4F, 0, 0.3F, -0.05F, 0).weapon(1.4F).lungeLeft().torso(0.45F, 0.4F, 0))
            .to(22, pose().both(-2.8F, 0.35F, 0, -0.8F, 0).weapon(0.3F).crouch().torso(-0.05F, 0, 0).move(0, 3, 0))
            .hit(26, pose().both(-1.0F, 0, 0.45F, -0.05F, 0).weapon(1.2F).lungeRight().torso(0.75F, 0, 0).head(-0.1F, 0, 0))
            .to(29, pose().both(-0.8F, 0, 0.6F, -0.05F, 0).weapon(1.2F).lungeRight().torso(0.8F, 0, 0))
            .rest(36);
    }

    private static Line heavy(Role role, Arms arms) {
        DuelistPose load = pose().both(-2.9F, 0.12F, 0.1F, -1.0F, 0.2F).weapon(0.2F).crouch().torso(-0.05F, 0, 0);
        DuelistPose top = pose().both(-3.0F, 0.05F, 0.15F, -0.7F, 0.2F).weapon(0.1F).legs(0.3F, 0.15F, 1.2F, -0.4F, 0.15F, 1.4F).torso(-0.4F, 0, 0).head(0.1F, 0, 0).move(0, 9, 0);
        // long weapons come down flat, not into the ground
        DuelistPose down = pose().both(-0.7F, 0, 0.2F, -0.1F, 0.1F).weapon(0.35F).legs(0.1F, 0.18F, 1.45F, -1.4F, 0.18F, 1.45F).torso(0.85F, 0, 0).head(-0.1F, 0, 0);
        if (arms == Arms.ROPE) { // swung with one arm
            top.right(-2.9F, 0.2F, 0, -1.3F, 0).left(-1.3F, 0.2F, 0, -0.5F, 0).torso(-0.3F, 0.6F, 0);
            down.right(-0.6F, 0, 0.1F, -0.02F, 0).left(0.6F, 0.5F, 0, -0.5F, 0).torso(0.95F, -0.4F, 0).weapon(0.05F);
        }
        return line().to(7, load).to(14, top).hit(Move.HEAVY.hit, down).to(24, down).rest(Move.HEAVY.end);
    }

    private static Line dash(Role role, Arms arms) {
        DuelistPose coil = pose().right(0.6F, 0.2F, 0, -1.3F, 0.1F).left(-0.9F, 0.05F, 0.3F, -1.2F, 0.4F).weapon(arms == Arms.POLE ? 0.35F : 0.9F).legs(0.35F, 0.15F, 1.3F, -1.35F, 0.12F, 1.75F).torso(0.7F, 0.3F, 0).head(-0.05F, 0, 0);
        DuelistPose rush = switch (arms) {
            case FIST -> role == Role.RIME || role == Role.SORA
                ? pose().both(0.95F, 0.35F, 0, -0.1F, 0) // glides, arms behind
                : pose().right(-1.5F, 0, 0.3F, -0.1F, 0).left(0.75F, 0.3F, 0, -0.5F, 0);
            case BLADE, ROPE -> pose().right(-1.35F, 0, 0.6F, -0.6F, 0.3F).left(0.8F, 0.35F, 0, -0.3F, 0).weapon(1.5F, 0.6F, 0);
            case POLE -> pose().right(-0.7F, 0.1F, 0, -0.7F, 0.1F).left(-1.2F, 0, 0.45F, -0.2F, 0.1F).weapon(1.05F);
            case TWIN -> pose().both(-1.35F, 0, 0.5F, -0.5F, 0.4F).weapon(1.4F);
        };
        rush.lungeLeft().torso(0.75F, arms == Arms.FIST && role != Role.RIME && role != Role.SORA ? -0.4F : 0, 0).head(-0.05F, 0, 0).move(0, 0.5F, 0);
        DuelistPose brake = pose().both(-0.5F, 0.5F, 0, -0.5F, 0).weapon(0.9F).legs(0.7F, 0.15F, 0.9F, -1.0F, 0.15F, 0.7F).torso(0.1F, 0.4F, 0);
        return line().to(7, coil).to(12, coil).hit(14, rush).to(26, rush).to(30, brake).rest(36);
    }

    private static Line bolt(Arms arms) {
        DuelistPose out = pose().right(-1.52F, 0, 0.1F, -0.02F, 0).left(0.2F, 0.3F, 0, -0.7F, 0).weapon(arms == Arms.POLE ? 1.5F : 1.3F).lungeRight().torso(0.16F, -0.45F, 0);
        return line().to(10, pose().right(-0.4F, 0.3F, 0, -2.1F, 0.2F).left(-1.1F, 0.05F, 0.2F, -0.5F, 0.1F).weapon(1.4F).ready().torso(-0.05F, 0.6F, 0)).hit(16, out).to(21, out).rest(28);
    }

    private static Line beam() {
        int go = Move.BEAM.hit;
        DuelistPose gather = pose().right(-0.35F, 0.1F, 0.1F, -1.45F, 0.55F).left(-0.75F, 0, 0.5F, -1.1F, 0.7F).weapon(0.5F).legs(0.4F, 0.2F, 0.6F, -0.65F, 0.18F, 0.85F).torso(0.22F, 0.7F, 0);
        DuelistPose fire = pose().both(-1.5F, 0, 0.18F, -0.15F, 0.05F).weapon(1.3F).legs(0.75F, 0.15F, 0.45F, -0.85F, 0.15F, 1.0F).torso(0.16F, 0, 0);
        return line().to(14, gather).to(go - 4, gather.copy().torso(0.3F, 0.85F, 0)).hit(go, fire).to(go + 20, fire).rest(Move.BEAM.end);
    }

    private static Line nova() {
        DuelistPose curl = pose().both(-0.95F, 0, 0.55F, -1.7F, 0.9F).weapon(0.6F).legs(-1.25F, 0.12F, 2.0F, -1.25F, 0.12F, 2.0F).torso(0.75F, 0, 0).head(0.5F, 0, 0);
        DuelistPose burst = pose().both(-0.9F, 1.45F, 0, -0.15F, -0.2F).weapon(0.9F).legs(-0.35F, 0.45F, 0.5F, -0.35F, 0.45F, 0.5F).torso(-0.38F, 0, 0).head(-0.45F, 0, 0).move(0, 4, 0);
        return line().to(14, curl).to(23, curl.copy().torso(0.88F, 0, 0)).hit(Move.NOVA.hit, burst).to(33, burst.copy().move(0, 0, 0).torso(-0.25F, 0, 0)).rest(Move.NOVA.end);
    }

    private static Line blink(Arms arms) {
        int hit = Move.BLINK.hit;
        DuelistPose wind = pose().right(-1.9F, 0.2F, -1.1F, -0.9F, 0).left(-0.7F, 0.1F, 0.2F, -1.0F, 0.2F).weapon(0.8F).ready().torso(0.05F, 0.75F, 0);
        DuelistPose strike = arms == Arms.FIST
            ? pose().right(-1.4F, 0, 0.35F, -0.05F, 0).left(0.4F, 0.3F, 0, -1.2F, 0.1F).lungeRight().torso(0.3F, -0.65F, 0)
            : pose().right(-1.2F, 0, 0.45F, -0.05F, 0).left(0.4F, 0.4F, 0, -0.5F, 0).weapon(1.35F).lungeRight().torso(0.4F, -0.55F, 0);
        return line().to(7, pose().both(-0.4F, 0.2F, 0, -1.2F, 0.3F).weapon(0.8F).crouch().torso(0.35F, 0, 0)).to(11, wind).hit(hit, strike).to(hit + 5, strike).rest(Move.BLINK.end);
    }

    private static Line pull() {
        DuelistPose reach = pose().right(-1.5F, 0.05F, 0.05F, -0.05F, 0).left(0.1F, 0.3F, 0, -0.7F, 0.1F).weapon(0.6F).lungeRight().torso(0.2F, -0.35F, 0);
        DuelistPose drag = pose().right(-0.55F, 0.3F, 0, -1.9F, 0.1F).left(0.1F, 0.3F, 0, -0.8F, 0.1F).weapon(0.6F).ready().torso(-0.14F, 0.55F, 0);
        // whoever was dragged in is met by the other fist in the ground
        DuelistPose slam = pose().right(0.4F, 0.4F, 0, -0.8F, 0).left(-0.75F, 0, 0.15F, -0.05F, 0).weapon(0.6F).legs(0.1F, 0.18F, 1.35F, -1.3F, 0.18F, 1.35F).torso(0.75F, 0.35F, 0);
        return line().to(6, pose().right(-0.6F, 0.2F, 0, -1.7F, 0.2F).left(-0.3F, 0.2F, 0, -0.8F, 0).weapon(0.6F).ready().torso(0, 0.4F, 0))
            .hit(Move.PULL.hit, reach).to(21, drag).to(23, drag.copy().left(-2.6F, 0.2F, 0, -0.8F, 0)).hit(27, slam).rest(Move.PULL.end);
    }
}
