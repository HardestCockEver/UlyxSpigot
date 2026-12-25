package org.bukkit.configuration.file;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.configuration.MemoryConfigurationOptions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FileConfigurationOptions extends MemoryConfigurationOptions {
    private List<String> header = Collections.emptyList();
    private List<String> footer = Collections.emptyList();
    private static final boolean PAPER_PARSE_COMMENTS_BY_DEFAULT = Boolean.parseBoolean(System.getProperty("Paper.parseYamlCommentsByDefault", "true"));
    private boolean parseComments = PAPER_PARSE_COMMENTS_BY_DEFAULT;

    protected FileConfigurationOptions(@NotNull MemoryConfiguration configuration) {
        super(configuration);
    }

    @NotNull
    public FileConfiguration configuration() {
        return (FileConfiguration)super.configuration();
    }

    @NotNull
    public FileConfigurationOptions copyDefaults(boolean value) {
        super.copyDefaults(value);
        return this;
    }

    @NotNull
    public FileConfigurationOptions pathSeparator(char value) {
        super.pathSeparator(value);
        return this;
    }

    @NotNull
    public List<String> getHeader() {
        return this.header;
    }

    @Deprecated(since = "1.18.1")
    @NotNull
    public String header() {
        StringBuilder stringHeader = new StringBuilder();

        for (String line : this.header) {
            stringHeader.append(line == null ? "\n" : line + "\n");
        }

        return stringHeader.toString();
    }

    @NotNull
    public FileConfigurationOptions setHeader(@Nullable List<String> value) {
        this.header = value == null ? Collections.emptyList() : Collections.unmodifiableList(value);
        return this;
    }

    @Deprecated(since = "1.18.1")
    @NotNull
    public FileConfigurationOptions header(@Nullable String value) {
        this.header = value == null ? Collections.emptyList() : Collections.unmodifiableList(Arrays.asList(value.split("\\n")));
        return this;
    }

    @NotNull
    public List<String> getFooter() {
        return this.footer;
    }

    @NotNull
    public FileConfigurationOptions setFooter(@Nullable List<String> value) {
        this.footer = value == null ? Collections.emptyList() : Collections.unmodifiableList(value);
        return this;
    }

    public boolean parseComments() {
        return this.parseComments;
    }

    @NotNull
    public MemoryConfigurationOptions parseComments(boolean value) {
        this.parseComments = value;
        return this;
    }

    @Deprecated(since = "1.18.1")
    public boolean copyHeader() {
        return this.parseComments;
    }

    @Deprecated(since = "1.18.1")
    @NotNull
    public FileConfigurationOptions copyHeader(boolean value) {
        this.parseComments = value;
        return this;
    }
}
