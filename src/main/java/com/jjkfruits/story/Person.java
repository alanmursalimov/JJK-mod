package com.jjkfruits.story;

/** The people of the story. Standing spots are canvas positions at the academy (see Site); a CIVILIAN has none. */
public enum Person {
    /** Headmistress and barrier master: speakers' floor of the main hall. */
    SETSU(0xC9A6E8, 80.5, 35, 53.5, 0),
    /** Mentor, once a firefighter: by the sparring ring. */
    DAIGO(0xF08A4B, 113.5, 37, 28.5, -90),
    /** Fellow student and rival: common room. */
    MIO(0x6FD0C0, 119.5, 32, 84.5, 180),
    /** Archivist: path archive. */
    ITSUKI(0x7F8CF0, 36.5, 38.0625, 28.5, 0),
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
