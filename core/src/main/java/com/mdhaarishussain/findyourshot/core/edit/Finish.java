package com.mdhaarishussain.findyourshot.core.edit;

/** A suggested way to finish a photo: what it does, why it suits this one, and the edit itself. */
public final class Finish {
    public final String name, why;
    /** Light, colour and detail, and sometimes a few spots of its own. The cut and the person's own spots stay as they are. */
    public final Edit edit;

    public Finish(String name, String why, Edit edit) { this.name = name; this.why = why; this.edit = edit; }
}
