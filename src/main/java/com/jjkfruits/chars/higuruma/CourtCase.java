package com.jjkfruits.chars.higuruma;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;

/**
 * The case file of one trial in Deadly Sentencing: the evidence against the defendant (from what it really did) and
 * the weight of the arguments typed in court. Guilt is a number from 0 to 1: the evidence sets the base, the defense
 * and the prosecution move it (keyword scoring, a little for effort and shouting), the Judgeman adds a pinch of
 * chance, and 0.5 or more is guilty. Each side's strongest argument is remembered so the Judgeman can react to it
 * and give a reason for the verdict.
 */
final class CourtCase {
    /** What an argument mostly was (drives the Judgeman's reaction and the reason for the verdict). */
    enum Tag {
        NONE, SILENT, APOLOGY, SELF_DEFENSE, ALIBI, DENIAL, TRUTH, LIE, NEED, CONFESSION, CONTEMPT,
        EVIDENCE, FIGURES, BASELESS, STRONG, WEAK
    }

    /** One side's arguments, summed. */
    static final class Side {
        double score;
        Tag tag = Tag.SILENT;
        private double tagWeight;
        int statements;

        void add(double delta, Tag t) {
            this.score += delta;
            if (t != Tag.NONE && Math.abs(delta) > this.tagWeight) {
                this.tagWeight = Math.abs(delta);
                this.tag = t;
            }
        }

        /** Arguments are capped: no single side can decide the case on its own. */
        double capped() {
            return Math.max(-0.35, Math.min(0.35, this.score));
        }
    }

    final boolean player;
    final int playerKills;
    final int mobKills;
    /** Hit points of damage dealt (the stat counts tenths). */
    final int damage;
    final int blocks;
    final int bred;
    /** Mob defendants: hit a player lately. */
    final boolean attackedPlayer;
    final double base;
    /** Lang key of the main charge. */
    final String chargeKey;
    final Side defense = new Side();
    final Side prosecution = new Side();
    double luck;
    double guilt;

    private CourtCase(LivingEntity e) {
        if (e instanceof ServerPlayer p) {
            this.player = true;
            ServerStatsCounter st = p.getStats();
            this.playerKills = st.getValue(Stats.CUSTOM, Stats.PLAYER_KILLS);
            this.mobKills = st.getValue(Stats.CUSTOM, Stats.MOB_KILLS);
            this.damage = st.getValue(Stats.CUSTOM, Stats.DAMAGE_DEALT) / 10;
            int mined = 0;
            for (Block b : BuiltInRegistries.BLOCK) {
                mined += st.getValue(Stats.BLOCK_MINED, b);
            }
            this.blocks = mined;
            this.bred = st.getValue(Stats.CUSTOM, Stats.ANIMALS_BRED);
            this.attackedPlayer = false;
            this.base = 0.15
                + Math.min(0.45, 0.2 * this.playerKills)
                + Math.min(0.3, 0.006 * this.mobKills)
                + Math.min(0.1, this.damage / 5000.0)
                + Math.min(0.1, this.blocks / 20000.0)
                - Math.min(0.1, this.bred * 0.005);
            if (this.playerKills > 0) {
                this.chargeKey = "message.jjkfruits.higuruma_crime_murder";
            } else if (this.mobKills > 0) {
                this.chargeKey = "message.jjkfruits.higuruma_crime_slaughter";
            } else if (this.damage > 0) {
                this.chargeKey = "message.jjkfruits.higuruma_crime_assault";
            } else if (this.blocks > 0) {
                this.chargeKey = "message.jjkfruits.higuruma_crime_property";
            } else {
                this.chargeKey = "message.jjkfruits.higuruma_crime_loitering";
            }
        } else {
            this.player = false;
            this.playerKills = 0;
            this.mobKills = 0;
            this.damage = 0;
            this.blocks = 0;
            this.bred = 0;
            this.attackedPlayer = e.getLastHurtMob() instanceof Player && e.tickCount - e.getLastHurtMobTimestamp() < 20 * 60 * 5;
            double b;
            if (e instanceof Enemy) {
                b = 0.6;
                this.chargeKey = "message.jjkfruits.higuruma_crime_menace";
            } else if (e instanceof NeutralMob) {
                b = 0.35;
                this.chargeKey = "message.jjkfruits.higuruma_crime_peace";
            } else {
                b = 0.15;
                this.chargeKey = "message.jjkfruits.higuruma_crime_trespass";
            }
            this.base = b + (this.attackedPlayer ? 0.15 : 0.0);
        }
    }

    static CourtCase open(LivingEntity defendant) {
        return new CourtCase(defendant);
    }

    boolean hasKilled() {
        return this.playerKills + this.mobKills > 0;
    }

    // ---- keyword scoring -----------------------------------------------------------------------------------

    private static boolean any(String t, String... words) {
        for (String w : words) {
            if (t.contains(w)) {
                return true;
            }
        }
        return false;
    }

    private static int count(String t, String... words) {
        int n = 0;
        for (String w : words) {
            if (t.contains(w)) {
                n++;
            }
        }
        return n;
    }

    /** More than 60 % of the letters upper case (at least 6 letters): shouting. */
    private static boolean shouting(String raw) {
        int letters = 0;
        int upper = 0;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isLetter(c)) {
                letters++;
                if (Character.isUpperCase(c)) {
                    upper++;
                }
            }
        }
        return letters >= 6 && upper > letters * 0.6;
    }

    private static final String[] KILL_WORDS = {"kill", "murder", "slaughter", "slay", "slain", "hurt", "attack"};

    /** The defendant's statement (players only). */
    void hearDefense(String raw) {
        String t = " " + raw.toLowerCase(Locale.ROOT) + " ";
        Side s = this.defense;
        s.statements++;
        if (any(t, "i did it", "i killed", "i murdered", "i'm guilty", "im guilty", "i am guilty", "i confess", "worth it", "do it again",
                "deserved it", "they deserved")) {
            s.add(0.22, Tag.CONFESSION);
        }
        if (any(t, "sorry", "apolog", "forgive", "regret", "my bad", "won't happen again", "wont happen again")) {
            s.add(-0.12, Tag.APOLOGY);
        }
        if (any(t, "self defense", "self-defense", "self defence", "self-defence", "defend myself", "defending myself", "attacked me",
                "attacked first", "they started", "it started", "he started", "she started")) {
            s.add(-0.15, Tag.SELF_DEFENSE);
        }
        if (any(t, "alibi", "i was at ", "i was in ", "i was home", "wasn't there", "wasnt there", "was not there", "somewhere else",
                "ask anyone", "witness")) {
            s.add(-0.1, Tag.ALIBI);
        }
        if (any(t, "didn't", "didnt", "did not", "never", "innocent", "not me", "wasn't me", "wasnt me", "framed", "i swear")) {
            if (any(t, "kill", "murder", "slaughter", "slay", "slain")) {
                // a denial about killing is checked against the record
                if (this.hasKilled()) {
                    s.add(0.1, Tag.LIE);
                } else {
                    s.add(-0.14, Tag.TRUTH);
                }
            } else {
                s.add(-0.07, Tag.DENIAL);
            }
        }
        if (any(t, "hungry", "food", "survive", "survival", "had to", "protect", "no choice", "for my family", "accident")) {
            s.add(-0.08, Tag.NEED);
        }
        if (any(t, "stupid", "dumb", "idiot", "shut up", "trash", "loser", "clown", "kangaroo", "rigged", "fake court")) {
            s.add(0.1, Tag.CONTEMPT);
        }
        effort(s, raw, -1);
    }

    /** Higuruma's accusations. */
    void hearProsecution(String raw, String defendantName) {
        String t = " " + raw.toLowerCase(Locale.ROOT) + " ";
        Side s = this.prosecution;
        s.statements++;
        int evidenceWords = count(t, "evidence", "proof", "proven", "witness", "saw ", "seen", "caught", "record", "stats", "admit",
            "red-handed", "red handed", "fingerprint");
        if (evidenceWords > 0) {
            s.add(Math.min(0.15, evidenceWords * 0.06), Tag.EVIDENCE);
        }
        int crimeWords = count(t, "kill", "murder", "slaughter", "destroy", "stole", "steal", "griefed", "grief", "burned", "attacked",
            "hurt", "mined", "broke");
        if (crimeWords > 0) {
            boolean killClaim = any(t, KILL_WORDS);
            if (killClaim && this.player && !this.hasKilled() && this.damage == 0) {
                s.add(-0.12, Tag.BASELESS); // accusing a defendant with a clean record
            } else {
                s.add(Math.min(0.12, crimeWords * 0.05), Tag.STRONG);
            }
        }
        if (this.player && figuresMatch(t)) {
            s.add(0.1, Tag.FIGURES);
        }
        if (any(t, "guilty", "execute", "death", "monster", "criminal", "menace", "dangerous", "no mercy")) {
            s.add(0.05, Tag.STRONG);
        }
        if (!defendantName.isEmpty() && t.contains(defendantName.toLowerCase(Locale.ROOT))) {
            s.add(0.03, Tag.STRONG);
        }
        if (any(t, "maybe", "i think", "probably", "not sure", "i guess", "kinda", "might have")) {
            s.add(-0.06, Tag.WEAK);
        }
        effort(s, raw, 1);
    }

    /** A number in the accusation that matches the defendant's record (kills, damage, blocks), within 10 %. */
    private boolean figuresMatch(String t) {
        Matcher m = Pattern.compile("\\d+").matcher(t);
        while (m.find()) {
            long n;
            try {
                n = Long.parseLong(m.group());
            } catch (NumberFormatException ex) {
                continue;
            }
            for (int real : new int[] {this.playerKills, this.mobKills, this.damage, this.blocks}) {
                if (real > 0 && Math.abs(n - real) <= Math.max(1, real * 0.1)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A little for effort (a long, considered argument helps its side) and shouting (a little, and it shows). */
    private static void effort(Side s, String raw, int side) {
        int len = raw.strip().length();
        if (len >= 100) {
            s.add(0.07 * side, Tag.NONE);
        } else if (len >= 40) {
            s.add(0.04 * side, Tag.NONE);
        } else if (len < 8) {
            s.add(-0.02 * side, Tag.NONE); // a mumble weakens your own side
        }
        if (shouting(raw)) {
            // the defense shouting at the court hurts it; the prosecution banging the table helps a bit
            s.add(side < 0 ? 0.04 : 0.02, side < 0 ? Tag.CONTEMPT : Tag.STRONG);
        }
    }

    /** A mob in the dock "speaks": one of the mob defense lines, with its weight. Returns the line's lang key. */
    String mobDefense(RandomSource r) {
        int i = r.nextInt(MOB_LINES.length);
        this.defense.statements++;
        this.defense.add(MOB_WEIGHTS[i], MOB_WEIGHTS[i] < 0 ? Tag.APOLOGY : MOB_WEIGHTS[i] > 0 ? Tag.CONTEMPT : Tag.NONE);
        return MOB_LINES[i];
    }

    private static final String[] MOB_LINES = {
        "message.jjkfruits.higuruma_mob_defense_0", "message.jjkfruits.higuruma_mob_defense_1", "message.jjkfruits.higuruma_mob_defense_2",
        "message.jjkfruits.higuruma_mob_defense_3", "message.jjkfruits.higuruma_mob_defense_4", "message.jjkfruits.higuruma_mob_defense_5"
    };
    private static final double[] MOB_WEIGHTS = {0.0, 0.06, -0.1, 0.04, -0.06, 0.03};

    // ---- the verdict ---------------------------------------------------------------------------------------

    /** Weigh everything. Silent sides count a little against themselves. Returns true for guilty. */
    boolean decide(RandomSource r) {
        if (this.defense.statements == 0) {
            this.defense.add(0.05, Tag.SILENT);
        }
        if (this.prosecution.statements == 0) {
            this.prosecution.add(-0.05, Tag.SILENT);
        }
        this.luck = (r.nextDouble() - 0.5) * 0.14;
        this.guilt = Math.max(0.01, Math.min(0.99, this.base + this.defense.capped() + this.prosecution.capped() + this.luck));
        return this.guilt >= 0.5;
    }

    /** Lang key of the Judgeman's reason for the verdict. */
    String reasonKey(boolean guilty) {
        String p = "message.jjkfruits.higuruma_reason_";
        Tag d = this.defense.tag;
        Tag pr = this.prosecution.tag;
        double def = this.defense.capped();
        double pro = this.prosecution.capped();
        if (guilty) {
            if (d == Tag.CONFESSION) {
                return p + "confession";
            }
            if (d == Tag.LIE) {
                return p + "lie";
            }
            if (d == Tag.CONTEMPT && def > 0) {
                return p + "contempt";
            }
            if (pr == Tag.FIGURES && pro > 0) {
                return p + "figures";
            }
            if (pro >= 0.1 && pro >= this.base - 0.4) {
                return p + "prosecution";
            }
            if (this.base >= 0.5) {
                return p + "evidence";
            }
            return p + "close_guilty";
        }
        if (pr == Tag.BASELESS) {
            return p + "baseless";
        }
        if (def <= -0.1) {
            return switch (d) {
                case SELF_DEFENSE -> p + "self_defense";
                case APOLOGY -> p + "apology";
                case ALIBI -> p + "alibi";
                case TRUTH -> p + "truth";
                case NEED -> p + "need";
                default -> p + "defense";
            };
        }
        if (this.base < 0.35) {
            return p + "no_evidence";
        }
        return p + "doubt";
    }

    /** Lang key of the Judgeman's reaction once a side has spoken. */
    static String reactionKey(Side s, boolean defenseSide) {
        String p = "message.jjkfruits.higuruma_react_";
        if (s.statements == 0) {
            return p + (defenseSide ? "defense_silent" : "prosecution_silent");
        }
        return p + switch (s.tag) {
            case APOLOGY -> "apology";
            case SELF_DEFENSE -> "self_defense";
            case ALIBI -> "alibi";
            case DENIAL -> "denial";
            case TRUTH -> "truth";
            case LIE -> "lie";
            case NEED -> "need";
            case CONFESSION -> "confession";
            case CONTEMPT -> defenseSide ? "contempt" : "strong";
            case EVIDENCE -> "evidence";
            case FIGURES -> "figures";
            case BASELESS -> "baseless";
            case STRONG -> "strong";
            case WEAK -> "weak";
            default -> defenseSide ? "defense" : "prosecution";
        };
    }
}
