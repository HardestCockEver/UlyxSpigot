package org.bukkit;

import com.google.common.base.Preconditions;
import com.google.common.collect.Maps;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class Note {
    private static final float[] pitchArray = new float[25];
    private final byte note;

    public Note(int note) {
        Preconditions.checkArgument(note >= 0 && note <= 24, "The note value has to be between 0 and 24.");
        this.note = (byte)note;
    }

    public Note(int octave, @NotNull Note.Tone tone, boolean sharped) {
        if (sharped && !tone.isSharpable()) {
            tone = Note.Tone.values()[tone.ordinal() + 1];
            sharped = false;
        }

        if (octave >= 0 && octave <= 2 && (octave != 2 || tone == Note.Tone.F && sharped)) {
            this.note = (byte)(octave * 12 + tone.getId(sharped));
        } else {
            throw new IllegalArgumentException("Tone and octave have to be between F#0 and F#2");
        }
    }

    @NotNull
    public static Note flat(int octave, @NotNull Note.Tone tone) {
        Preconditions.checkArgument(octave != 2, "Octave cannot be 2 for flats");
        tone = tone == Note.Tone.G ? Note.Tone.F : Note.Tone.values()[tone.ordinal() - 1];
        return new Note(octave, tone, tone.isSharpable());
    }

    @NotNull
    public static Note sharp(int octave, @NotNull Note.Tone tone) {
        return new Note(octave, tone, true);
    }

    @NotNull
    public static Note natural(int octave, @NotNull Note.Tone tone) {
        Preconditions.checkArgument(octave != 2, "Octave cannot be 2 for naturals");
        return new Note(octave, tone, false);
    }

    @NotNull
    public Note sharped() {
        Preconditions.checkArgument(this.note < 24, "This note cannot be sharped because it is the highest known note!");
        return new Note(this.note + 1);
    }

    @NotNull
    public Note flattened() {
        Preconditions.checkArgument(this.note > 0, "This note cannot be flattened because it is the lowest known note!");
        return new Note(this.note - 1);
    }

    @Internal
    public byte getId() {
        return this.note;
    }

    public int getOctave() {
        return this.note / 12;
    }

    private byte getToneByte() {
        return (byte)(this.note % 12);
    }

    @NotNull
    public Note.Tone getTone() {
        return Note.Tone.getById(this.getToneByte());
    }

    public boolean isSharped() {
        byte note = this.getToneByte();
        return Note.Tone.getById(note).isSharped(note);
    }

    public float getPitch() {
        return pitchArray[this.note];
    }

    @Override
    public int hashCode() {
        int prime = 31;
        int result = 1;
        return 31 * result + this.note;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        } else if (obj == null) {
            return false;
        } else if (this.getClass() != obj.getClass()) {
            return false;
        } else {
            Note other = (Note)obj;
            return this.note == other.note;
        }
    }

    @Override
    public String toString() {
        return "Note{" + this.getTone().toString() + (this.isSharped() ? "#" : "") + "}";
    }

    static {
        for (int i = 0; i <= 24; i++) {
            pitchArray[i] = (float)Math.pow(2.0, (i - 12) / 12.0F);
        }
    }

    public static enum Tone {
        G(1, true),
        A(3, true),
        B(5, false),
        C(6, true),
        D(8, true),
        E(10, false),
        F(11, true);

        private final boolean sharpable;
        private final byte id;
        private static final Map<Byte, Note.Tone> BY_DATA = Maps.newHashMap();
        public static final byte TONES_COUNT = 12;

        private Tone(int id, boolean sharpable) {
            this.id = (byte)(id % 12);
            this.sharpable = sharpable;
        }

        @Internal
        public byte getId() {
            return this.getId(false);
        }

        @Internal
        public byte getId(boolean sharped) {
            byte id = (byte)(sharped && this.sharpable ? this.id + 1 : this.id);
            return (byte)(id % 12);
        }

        public boolean isSharpable() {
            return this.sharpable;
        }

        @Internal
        public boolean isSharped(byte id) {
            if (id == this.getId(false)) {
                return false;
            } else if (id == this.getId(true)) {
                return true;
            } else {
                throw new IllegalArgumentException("The id isn't matching to the tone.");
            }
        }

        @Internal
        @Nullable
        public static Note.Tone getById(byte id) {
            return BY_DATA.get(id);
        }

        static {
            for (Note.Tone tone : values()) {
                int id = tone.id % 12;
                BY_DATA.put((byte)id, tone);
                if (tone.isSharpable()) {
                    id = (id + 1) % 12;
                    BY_DATA.put((byte)id, tone);
                }
            }
        }
    }
}
