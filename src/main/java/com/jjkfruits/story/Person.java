package com.jjkfruits.story;

/** The people of the story. Standing spots are canvas positions at the academy (see Site); a CIVILIAN has none. */
public enum Person {
    // Side by side in front of the great fire, facing the visitors who arrive there.
    /** Headmistress and barrier master. */
    SETSU(0xC9A6E8, 74.5, 31, 93.5, -20),
    /** Mentor, once a firefighter. */
    DAIGO(0xF08A4B, 78.5, 31, 92.5, 0),
    /** Fellow student and rival. */
    MIO(0x6FD0C0, 82.5, 31, 92.5, 0),
    /** Archivist. */
    ITSUKI(0x7F8CF0, 86.5, 31, 93.5, 20),
    CIVILIAN(0xD8D8D8, 0, 0, 0, 0);

    /** Of the name in dialogues and subtitles. */
    public final int color;
    public final double x;
    public final double y;
    public final double z;
    public final float yaw;

    Person(int color, double x, double y, double z, float yaw) {
        this.color = color;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
    }
}
