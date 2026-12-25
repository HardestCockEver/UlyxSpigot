package org.bukkit.map;

import java.util.HashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class MapFont {
    private final HashMap<Character, MapFont.CharacterSprite> chars = new HashMap<>();
    private int height = 0;
    protected boolean malleable = true;

    public void setChar(char ch, @NotNull MapFont.CharacterSprite sprite) {
        if (!this.malleable) {
            throw new IllegalStateException("this font is not malleable");
        } else {
            this.chars.put(ch, sprite);
            if (sprite.getHeight() > this.height) {
                this.height = sprite.getHeight();
            }
        }
    }

    @Nullable
    public MapFont.CharacterSprite getChar(char ch) {
        return this.chars.get(ch);
    }

    public int getWidth(@NotNull String text) {
        if (!this.isValid(text)) {
            throw new IllegalArgumentException("text contains invalid characters");
        } else if (text.length() == 0) {
            return 0;
        } else {
            int result = 0;

            for (int i = 0; i < text.length(); i++) {
                char ch = text.charAt(i);
                if (ch == 167) {
                    int j = text.indexOf(59, i);
                    if (j < 0) {
                        throw new IllegalArgumentException("Text contains unterminated color string");
                    }

                    i = j;
                } else {
                    result += this.chars.get(ch).getWidth();
                }
            }

            return result + (text.length() - 1);
        }
    }

    public int getHeight() {
        return this.height;
    }

    public boolean isValid(@NotNull String text) {
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch != 167 && ch != '\n' && this.chars.get(ch) == null) {
                return false;
            }
        }

        return true;
    }

    public static class CharacterSprite {
        private final int width;
        private final int height;
        private final boolean[] data;

        public CharacterSprite(int width, int height, boolean @NotNull [] data) {
            this.width = width;
            this.height = height;
            this.data = data;
            if (data.length != width * height) {
                throw new IllegalArgumentException("size of data does not match dimensions");
            }
        }

        public boolean get(int row, int col) {
            return row >= 0 && col >= 0 && row < this.height && col < this.width ? this.data[row * this.width + col] : false;
        }

        public int getWidth() {
            return this.width;
        }

        public int getHeight() {
            return this.height;
        }
    }
}
