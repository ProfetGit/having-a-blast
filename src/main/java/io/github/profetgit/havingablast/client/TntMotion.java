package io.github.profetgit.havingablast.client;

/** What the client remembers of a primed TNT's own motion for the cartoon fuse (added by PrimedTntMixin). */
public interface TntMotion {
    /** The tick count at which its fuse runs out, smoothed against the server's updates (NaN before the first tick). */
    float havingablast$bang(float partial);

    /** The age at which it was first drawn (`age` on that first call; 0 if that was long after it was lit). */
    float havingablast$seen(float age);

    /** The age it was last found inside its own, not yet removed block (`blocked`: it is right now). */
    float havingablast$blockedAt(boolean blocked, float age);

    /** Vertical move of the tick before the last one, in blocks. */
    float havingablast$dyPrev();

    /** The client tick it last landed on (very negative if never). */
    int havingablast$landTick();

    /** Its downward speed when it landed, in blocks per tick. */
    float havingablast$impact();
}
