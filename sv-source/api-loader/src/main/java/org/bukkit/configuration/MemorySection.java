package org.bukkit.configuration;

import com.google.common.base.Preconditions;
import com.google.common.base.Strings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.NumberConversions;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class MemorySection implements ConfigurationSection {
    protected final Map<String, SectionPathData> map = new LinkedHashMap<>();
    private final Configuration root;
    private final ConfigurationSection parent;
    private final String path;
    private final String fullPath;

    protected MemorySection() {
        if (!(this instanceof Configuration)) {
            throw new IllegalStateException("Cannot construct a root MemorySection when not a Configuration");
        } else {
            this.path = "";
            this.fullPath = "";
            this.parent = null;
            this.root = (Configuration)this;
        }
    }

    protected MemorySection(@NotNull ConfigurationSection parent, @NotNull String path) {
        Preconditions.checkArgument(parent != null, "Parent cannot be null");
        Preconditions.checkArgument(path != null, "Path cannot be null");
        this.path = path;
        this.parent = parent;
        this.root = parent.getRoot();
        Preconditions.checkArgument(this.root != null, "Path cannot be orphaned");
        this.fullPath = createPath(parent, path);
    }

    @NotNull
    @Override
    public Set<String> getKeys(boolean deep) {
        Set<String> result = new LinkedHashSet<>();
        Configuration root = this.getRoot();
        if (root != null && root.options().copyDefaults()) {
            ConfigurationSection defaults = this.getDefaultSection();
            if (defaults != null) {
                result.addAll(defaults.getKeys(deep));
            }
        }

        this.mapChildrenKeys(result, this, deep);
        return result;
    }

    @NotNull
    @Override
    public Map<String, Object> getValues(boolean deep) {
        Map<String, Object> result = new LinkedHashMap<>();
        Configuration root = this.getRoot();
        if (root != null && root.options().copyDefaults()) {
            ConfigurationSection defaults = this.getDefaultSection();
            if (defaults != null) {
                result.putAll(defaults.getValues(deep));
            }
        }

        this.mapChildrenValues(result, this, deep);
        return result;
    }

    @Override
    public boolean contains(@NotNull String path) {
        return this.contains(path, false);
    }

    @Override
    public boolean contains(@NotNull String path, boolean ignoreDefault) {
        return (ignoreDefault ? this.get(path, null) : this.get(path)) != null;
    }

    @Override
    public boolean isSet(@NotNull String path) {
        Configuration root = this.getRoot();
        if (root == null) {
            return false;
        } else {
            return root.options().copyDefaults() ? this.contains(path) : this.get(path, null) != null;
        }
    }

    @NotNull
    @Override
    public String getCurrentPath() {
        return this.fullPath;
    }

    @NotNull
    @Override
    public String getName() {
        return this.path;
    }

    @Nullable
    @Override
    public Configuration getRoot() {
        return this.root;
    }

    @Nullable
    @Override
    public ConfigurationSection getParent() {
        return this.parent;
    }

    @Override
    public void addDefault(@NotNull String path, @Nullable Object value) {
        Preconditions.checkArgument(path != null, "Path cannot be null");
        Configuration root = this.getRoot();
        if (root == null) {
            throw new IllegalStateException("Cannot add default without root");
        } else if (root == this) {
            throw new UnsupportedOperationException("Unsupported addDefault(String, Object) implementation");
        } else {
            root.addDefault(createPath(this, path), value);
        }
    }

    @Nullable
    @Override
    public ConfigurationSection getDefaultSection() {
        Configuration root = this.getRoot();
        Configuration defaults = root == null ? null : root.getDefaults();
        return defaults != null && defaults.isConfigurationSection(this.getCurrentPath()) ? defaults.getConfigurationSection(this.getCurrentPath()) : null;
    }

    @Override
    public void set(@NotNull String path, @Nullable Object value) {
        Preconditions.checkArgument(!Strings.isNullOrEmpty(path), "Cannot set to an empty path");
        Configuration root = this.getRoot();
        if (root == null) {
            throw new IllegalStateException("Cannot use section without a root");
        } else {
            char separator = root.options().pathSeparator();
            int i1 = -1;
            ConfigurationSection section = this;

            int i2;
            while ((i1 = path.indexOf(separator, i2 = i1 + 1)) != -1) {
                String node = path.substring(i2, i1);
                ConfigurationSection subSection = section.getConfigurationSection(node);
                if (subSection == null) {
                    if (value == null) {
                        return;
                    }

                    section = section.createSection(node);
                } else {
                    section = subSection;
                }
            }

            String key = path.substring(i2);
            if (section == this) {
                if (value == null) {
                    this.map.remove(key);
                } else {
                    SectionPathData entry = this.map.get(key);
                    if (entry == null) {
                        this.map.put(key, new SectionPathData(value));
                    } else {
                        entry.setData(value);
                    }
                }
            } else {
                section.set(key, value);
            }
        }
    }

    @Nullable
    @Override
    public Object get(@NotNull String path) {
        return this.get(path, this.getDefault(path));
    }

    @Contract("_, !null -> !null")
    @Nullable
    @Override
    public Object get(@NotNull String path, @Nullable Object def) {
        Preconditions.checkArgument(path != null, "Path cannot be null");
        if (path.length() == 0) {
            return this;
        } else {
            Configuration root = this.getRoot();
            if (root == null) {
                throw new IllegalStateException("Cannot access section without a root");
            } else {
                char separator = root.options().pathSeparator();
                int i1 = -1;
                ConfigurationSection section = this;

                int i2;
                while ((i1 = path.indexOf(separator, i2 = i1 + 1)) != -1) {
                    String currentPath = path.substring(i2, i1);
                    if (!section.contains(currentPath, true)) {
                        return def;
                    }

                    section = section.getConfigurationSection(currentPath);
                    if (section == null) {
                        return def;
                    }
                }

                String key = path.substring(i2);
                if (section == this) {
                    SectionPathData result = this.map.get(key);
                    return result == null ? def : result.getData();
                } else {
                    return section.get(key, def);
                }
            }
        }
    }

    @NotNull
    @Override
    public ConfigurationSection createSection(@NotNull String path) {
        Preconditions.checkArgument(!Strings.isNullOrEmpty(path), "Cannot create section at empty path");
        Configuration root = this.getRoot();
        if (root == null) {
            throw new IllegalStateException("Cannot create section without a root");
        } else {
            char separator = root.options().pathSeparator();
            int i1 = -1;
            ConfigurationSection section = this;

            int i2;
            while ((i1 = path.indexOf(separator, i2 = i1 + 1)) != -1) {
                String node = path.substring(i2, i1);
                ConfigurationSection subSection = section.getConfigurationSection(node);
                if (subSection == null) {
                    section = section.createSection(node);
                } else {
                    section = subSection;
                }
            }

            String key = path.substring(i2);
            if (section == this) {
                ConfigurationSection result = new MemorySection(this, key);
                this.map.put(key, new SectionPathData(result));
                return result;
            } else {
                return section.createSection(key);
            }
        }
    }

    @NotNull
    @Override
    public ConfigurationSection createSection(@NotNull String path, @NotNull Map<?, ?> map) {
        ConfigurationSection section = this.createSection(path);

        for (Entry<?, ?> entry : map.entrySet()) {
            if (entry.getValue() instanceof Map) {
                section.createSection(entry.getKey().toString(), (Map<?, ?>)entry.getValue());
            } else {
                section.set(entry.getKey().toString(), entry.getValue());
            }
        }

        return section;
    }

    @Nullable
    @Override
    public String getString(@NotNull String path) {
        Object def = this.getDefault(path);
        return this.getString(path, def != null ? def.toString() : null);
    }

    @Contract("_, !null -> !null")
    @Nullable
    @Override
    public String getString(@NotNull String path, @Nullable String def) {
        Object val = this.get(path, def);
        return val != null ? val.toString() : def;
    }

    @Override
    public boolean isString(@NotNull String path) {
        Object val = this.get(path);
        return val instanceof String;
    }

    @Override
    public int getInt(@NotNull String path) {
        Object def = this.getDefault(path);
        return this.getInt(path, def instanceof Number ? NumberConversions.toInt(def) : 0);
    }

    @Override
    public int getInt(@NotNull String path, int def) {
        Object val = this.get(path, def);
        return val instanceof Number ? NumberConversions.toInt(val) : def;
    }

    @Override
    public boolean isInt(@NotNull String path) {
        Object val = this.get(path);
        return val instanceof Integer;
    }

    @Override
    public boolean getBoolean(@NotNull String path) {
        Object def = this.getDefault(path);
        return this.getBoolean(path, def instanceof Boolean ? (Boolean)def : false);
    }

    @Override
    public boolean getBoolean(@NotNull String path, boolean def) {
        Object val = this.get(path, def);
        return val instanceof Boolean ? (Boolean)val : def;
    }

    @Override
    public boolean isBoolean(@NotNull String path) {
        Object val = this.get(path);
        return val instanceof Boolean;
    }

    @Override
    public double getDouble(@NotNull String path) {
        Object def = this.getDefault(path);
        return this.getDouble(path, def instanceof Number ? NumberConversions.toDouble(def) : 0.0);
    }

    @Override
    public double getDouble(@NotNull String path, double def) {
        Object val = this.get(path, def);
        return val instanceof Number ? NumberConversions.toDouble(val) : def;
    }

    @Override
    public boolean isDouble(@NotNull String path) {
        Object val = this.get(path);
        return val instanceof Double;
    }

    @Override
    public long getLong(@NotNull String path) {
        Object def = this.getDefault(path);
        return this.getLong(path, def instanceof Number ? NumberConversions.toLong(def) : 0L);
    }

    @Override
    public long getLong(@NotNull String path, long def) {
        Object val = this.get(path, def);
        return val instanceof Number ? NumberConversions.toLong(val) : def;
    }

    @Override
    public boolean isLong(@NotNull String path) {
        Object val = this.get(path);
        return val instanceof Long;
    }

    @Nullable
    @Override
    public List<?> getList(@NotNull String path) {
        Object def = this.getDefault(path);
        return this.getList(path, def instanceof List ? (List)def : null);
    }

    @Contract("_, !null -> !null")
    @Nullable
    @Override
    public List<?> getList(@NotNull String path, @Nullable List<?> def) {
        Object val = this.get(path, def);
        return (List<?>)(val instanceof List ? val : def);
    }

    @Override
    public boolean isList(@NotNull String path) {
        Object val = this.get(path);
        return val instanceof List;
    }

    @NotNull
    @Override
    public List<String> getStringList(@NotNull String path) {
        List<?> list = this.getList(path);
        if (list == null) {
            return new ArrayList<>(0);
        } else {
            List<String> result = new ArrayList<>();

            for (Object object : list) {
                if (object instanceof String || this.isPrimitiveWrapper(object)) {
                    result.add(String.valueOf(object));
                }
            }

            return result;
        }
    }

    @NotNull
    @Override
    public List<Integer> getIntegerList(@NotNull String path) {
        List<?> list = this.getList(path);
        if (list == null) {
            return new ArrayList<>(0);
        } else {
            List<Integer> result = new ArrayList<>();

            for (Object object : list) {
                if (object instanceof Integer) {
                    result.add((Integer)object);
                } else if (object instanceof String) {
                    try {
                        result.add(Integer.valueOf((String)object));
                    } catch (Exception var7) {
                    }
                } else if (object instanceof Character) {
                    result.add(Integer.valueOf((Character)object));
                } else if (object instanceof Number) {
                    result.add(((Number)object).intValue());
                }
            }

            return result;
        }
    }

    @NotNull
    @Override
    public List<Boolean> getBooleanList(@NotNull String path) {
        List<?> list = this.getList(path);
        if (list == null) {
            return new ArrayList<>(0);
        } else {
            List<Boolean> result = new ArrayList<>();

            for (Object object : list) {
                if (object instanceof Boolean) {
                    result.add((Boolean)object);
                } else if (object instanceof String) {
                    if (Boolean.TRUE.toString().equals(object)) {
                        result.add(true);
                    } else if (Boolean.FALSE.toString().equals(object)) {
                        result.add(false);
                    }
                }
            }

            return result;
        }
    }

    @NotNull
    @Override
    public List<Double> getDoubleList(@NotNull String path) {
        List<?> list = this.getList(path);
        if (list == null) {
            return new ArrayList<>(0);
        } else {
            List<Double> result = new ArrayList<>();

            for (Object object : list) {
                if (object instanceof Double) {
                    result.add((Double)object);
                } else if (object instanceof String) {
                    try {
                        result.add(Double.valueOf((String)object));
                    } catch (Exception var7) {
                    }
                } else if (object instanceof Character) {
                    result.add((double)((Character)object).charValue());
                } else if (object instanceof Number) {
                    result.add(((Number)object).doubleValue());
                }
            }

            return result;
        }
    }

    @NotNull
    @Override
    public List<Float> getFloatList(@NotNull String path) {
        List<?> list = this.getList(path);
        if (list == null) {
            return new ArrayList<>(0);
        } else {
            List<Float> result = new ArrayList<>();

            for (Object object : list) {
                if (object instanceof Float) {
                    result.add((Float)object);
                } else if (object instanceof String) {
                    try {
                        result.add(Float.valueOf((String)object));
                    } catch (Exception var7) {
                    }
                } else if (object instanceof Character) {
                    result.add((float)((Character)object).charValue());
                } else if (object instanceof Number) {
                    result.add(((Number)object).floatValue());
                }
            }

            return result;
        }
    }

    @NotNull
    @Override
    public List<Long> getLongList(@NotNull String path) {
        List<?> list = this.getList(path);
        if (list == null) {
            return new ArrayList<>(0);
        } else {
            List<Long> result = new ArrayList<>();

            for (Object object : list) {
                if (object instanceof Long) {
                    result.add((Long)object);
                } else if (object instanceof String) {
                    try {
                        result.add(Long.valueOf((String)object));
                    } catch (Exception var7) {
                    }
                } else if (object instanceof Character) {
                    result.add((long)((Character)object).charValue());
                } else if (object instanceof Number) {
                    result.add(((Number)object).longValue());
                }
            }

            return result;
        }
    }

    @NotNull
    @Override
    public List<Byte> getByteList(@NotNull String path) {
        List<?> list = this.getList(path);
        if (list == null) {
            return new ArrayList<>(0);
        } else {
            List<Byte> result = new ArrayList<>();

            for (Object object : list) {
                if (object instanceof Byte) {
                    result.add((Byte)object);
                } else if (object instanceof String) {
                    try {
                        result.add(Byte.valueOf((String)object));
                    } catch (Exception var7) {
                    }
                } else if (object instanceof Character) {
                    result.add((byte)((Character)object).charValue());
                } else if (object instanceof Number) {
                    result.add(((Number)object).byteValue());
                }
            }

            return result;
        }
    }

    @NotNull
    @Override
    public List<Character> getCharacterList(@NotNull String path) {
        List<?> list = this.getList(path);
        if (list == null) {
            return new ArrayList<>(0);
        } else {
            List<Character> result = new ArrayList<>();

            for (Object object : list) {
                if (object instanceof Character) {
                    result.add((Character)object);
                } else if (object instanceof String str) {
                    if (str.length() == 1) {
                        result.add(str.charAt(0));
                    }
                } else if (object instanceof Number) {
                    result.add((char)((Number)object).intValue());
                }
            }

            return result;
        }
    }

    @NotNull
    @Override
    public List<Short> getShortList(@NotNull String path) {
        List<?> list = this.getList(path);
        if (list == null) {
            return new ArrayList<>(0);
        } else {
            List<Short> result = new ArrayList<>();

            for (Object object : list) {
                if (object instanceof Short) {
                    result.add((Short)object);
                } else if (object instanceof String) {
                    try {
                        result.add(Short.valueOf((String)object));
                    } catch (Exception var7) {
                    }
                } else if (object instanceof Character) {
                    result.add((short)((Character)object).charValue());
                } else if (object instanceof Number) {
                    result.add(((Number)object).shortValue());
                }
            }

            return result;
        }
    }

    @NotNull
    @Override
    public List<Map<?, ?>> getMapList(@NotNull String path) {
        List<?> list = this.getList(path);
        List<Map<?, ?>> result = new ArrayList<>();
        if (list == null) {
            return result;
        } else {
            for (Object object : list) {
                if (object instanceof Map) {
                    result.add((Map<?, ?>)object);
                }
            }

            return result;
        }
    }

    @Nullable
    @Override
    public <T> T getObject(@NotNull String path, @NotNull Class<T> clazz) {
        Preconditions.checkArgument(clazz != null, "Class cannot be null");
        Object def = this.getDefault(path);
        return this.getObject(path, clazz, def != null && clazz.isInstance(def) ? clazz.cast(def) : null);
    }

    @Contract("_, _, !null -> !null")
    @Nullable
    @Override
    public <T> T getObject(@NotNull String path, @NotNull Class<T> clazz, @Nullable T def) {
        Preconditions.checkArgument(clazz != null, "Class cannot be null");
        Object val = this.get(path, def);
        return val != null && clazz.isInstance(val) ? clazz.cast(val) : def;
    }

    @Nullable
    @Override
    public <T extends ConfigurationSerializable> T getSerializable(@NotNull String path, @NotNull Class<T> clazz) {
        return this.getObject(path, clazz);
    }

    @Contract("_, _, !null -> !null")
    @Nullable
    @Override
    public <T extends ConfigurationSerializable> T getSerializable(@NotNull String path, @NotNull Class<T> clazz, @Nullable T def) {
        return this.getObject(path, clazz, def);
    }

    @Nullable
    @Override
    public Vector getVector(@NotNull String path) {
        return this.getSerializable(path, Vector.class);
    }

    @Contract("_, !null -> !null")
    @Nullable
    @Override
    public Vector getVector(@NotNull String path, @Nullable Vector def) {
        return this.getSerializable(path, Vector.class, def);
    }

    @Override
    public boolean isVector(@NotNull String path) {
        return this.getSerializable(path, Vector.class) != null;
    }

    @Nullable
    @Override
    public OfflinePlayer getOfflinePlayer(@NotNull String path) {
        return this.getSerializable(path, OfflinePlayer.class);
    }

    @Contract("_, !null -> !null")
    @Nullable
    @Override
    public OfflinePlayer getOfflinePlayer(@NotNull String path, @Nullable OfflinePlayer def) {
        return this.getSerializable(path, OfflinePlayer.class, def);
    }

    @Override
    public boolean isOfflinePlayer(@NotNull String path) {
        return this.getSerializable(path, OfflinePlayer.class) != null;
    }

    @Nullable
    @Override
    public ItemStack getItemStack(@NotNull String path) {
        return this.getSerializable(path, ItemStack.class);
    }

    @Contract("_, !null -> !null")
    @Nullable
    @Override
    public ItemStack getItemStack(@NotNull String path, @Nullable ItemStack def) {
        return this.getSerializable(path, ItemStack.class, def);
    }

    @Override
    public boolean isItemStack(@NotNull String path) {
        return this.getSerializable(path, ItemStack.class) != null;
    }

    @Nullable
    @Override
    public Color getColor(@NotNull String path) {
        return this.getSerializable(path, Color.class);
    }

    @Contract("_, !null -> !null")
    @Nullable
    @Override
    public Color getColor(@NotNull String path, @Nullable Color def) {
        return this.getSerializable(path, Color.class, def);
    }

    @Override
    public boolean isColor(@NotNull String path) {
        return this.getSerializable(path, Color.class) != null;
    }

    @Nullable
    @Override
    public Location getLocation(@NotNull String path) {
        return this.getSerializable(path, Location.class);
    }

    @Contract("_, !null -> !null")
    @Nullable
    @Override
    public Location getLocation(@NotNull String path, @Nullable Location def) {
        return this.getSerializable(path, Location.class, def);
    }

    @Override
    public boolean isLocation(@NotNull String path) {
        return this.getSerializable(path, Location.class) != null;
    }

    @Nullable
    @Override
    public ConfigurationSection getConfigurationSection(@NotNull String path) {
        Object val = this.get(path, null);
        if (val != null) {
            return val instanceof ConfigurationSection ? (ConfigurationSection)val : null;
        } else {
            val = this.get(path, this.getDefault(path));
            return val instanceof ConfigurationSection ? this.createSection(path) : null;
        }
    }

    @Override
    public boolean isConfigurationSection(@NotNull String path) {
        Object val = this.get(path);
        return val instanceof ConfigurationSection;
    }

    protected boolean isPrimitiveWrapper(@Nullable Object input) {
        return input instanceof Integer
            || input instanceof Boolean
            || input instanceof Character
            || input instanceof Byte
            || input instanceof Short
            || input instanceof Double
            || input instanceof Long
            || input instanceof Float;
    }

    @Nullable
    protected Object getDefault(@NotNull String path) {
        Preconditions.checkArgument(path != null, "Path cannot be null");
        Configuration root = this.getRoot();
        Configuration defaults = root == null ? null : root.getDefaults();
        return defaults == null ? null : defaults.get(createPath(this, path));
    }

    protected void mapChildrenKeys(@NotNull Set<String> output, @NotNull ConfigurationSection section, boolean deep) {
        if (section instanceof MemorySection sec) {
            for (Entry<String, SectionPathData> entry : sec.map.entrySet()) {
                output.add(createPath(section, entry.getKey(), this));
                if (deep && entry.getValue().getData() instanceof ConfigurationSection) {
                    ConfigurationSection subsection = (ConfigurationSection)entry.getValue().getData();
                    this.mapChildrenKeys(output, subsection, deep);
                }
            }
        } else {
            for (String key : section.getKeys(deep)) {
                output.add(createPath(section, key, this));
            }
        }
    }

    protected void mapChildrenValues(@NotNull Map<String, Object> output, @NotNull ConfigurationSection section, boolean deep) {
        if (section instanceof MemorySection sec) {
            for (Entry<String, SectionPathData> entry : sec.map.entrySet()) {
                String childPath = createPath(section, entry.getKey(), this);
                output.remove(childPath);
                output.put(childPath, entry.getValue().getData());
                if (entry.getValue().getData() instanceof ConfigurationSection && deep) {
                    this.mapChildrenValues(output, (ConfigurationSection)entry.getValue().getData(), deep);
                }
            }
        } else {
            Map<String, Object> values = section.getValues(deep);

            for (Entry<String, Object> entryx : values.entrySet()) {
                output.put(createPath(section, entryx.getKey(), this), entryx.getValue());
            }
        }
    }

    @NotNull
    public static String createPath(@NotNull ConfigurationSection section, @Nullable String key) {
        return createPath(section, key, section == null ? null : section.getRoot());
    }

    @NotNull
    public static String createPath(@NotNull ConfigurationSection section, @Nullable String key, @Nullable ConfigurationSection relativeTo) {
        Preconditions.checkArgument(section != null, "Cannot create path without a section");
        Configuration root = section.getRoot();
        if (root == null) {
            throw new IllegalStateException("Cannot create path without a root");
        } else {
            char separator = root.options().pathSeparator();
            StringBuilder builder = new StringBuilder();

            for (ConfigurationSection parent = section; parent != null && parent != relativeTo; parent = parent.getParent()) {
                if (builder.length() > 0) {
                    builder.insert(0, separator);
                }

                builder.insert(0, parent.getName());
            }

            if (key != null && key.length() > 0) {
                if (builder.length() > 0) {
                    builder.append(separator);
                }

                builder.append(key);
            }

            return builder.toString();
        }
    }

    @NotNull
    @Override
    public List<String> getComments(@NotNull String path) {
        SectionPathData pathData = this.getSectionPathData(path);
        return pathData == null ? Collections.emptyList() : pathData.getComments();
    }

    @NotNull
    @Override
    public List<String> getInlineComments(@NotNull String path) {
        SectionPathData pathData = this.getSectionPathData(path);
        return pathData == null ? Collections.emptyList() : pathData.getInlineComments();
    }

    @Override
    public void setComments(@NotNull String path, @Nullable List<String> comments) {
        SectionPathData pathData = this.getSectionPathData(path);
        if (pathData != null) {
            pathData.setComments(comments);
        }
    }

    @Override
    public void setInlineComments(@NotNull String path, @Nullable List<String> comments) {
        SectionPathData pathData = this.getSectionPathData(path);
        if (pathData != null) {
            pathData.setInlineComments(comments);
        }
    }

    @Nullable
    private SectionPathData getSectionPathData(@NotNull String path) {
        Preconditions.checkArgument(path != null, "Path cannot be null");
        Configuration root = this.getRoot();
        if (root == null) {
            throw new IllegalStateException("Cannot access section without a root");
        } else {
            char separator = root.options().pathSeparator();
            int i1 = -1;
            ConfigurationSection section = this;

            int i2;
            while ((i1 = path.indexOf(separator, i2 = i1 + 1)) != -1) {
                section = section.getConfigurationSection(path.substring(i2, i1));
                if (section == null) {
                    return null;
                }
            }

            String key = path.substring(i2);
            if (section == this) {
                SectionPathData entry = this.map.get(key);
                if (entry != null) {
                    return entry;
                }
            } else if (section instanceof MemorySection) {
                return ((MemorySection)section).getSectionPathData(key);
            }

            return null;
        }
    }

    @Override
    public String toString() {
        Configuration root = this.getRoot();
        return this.getClass().getSimpleName()
            + "[path='"
            + this.getCurrentPath()
            + "', root='"
            + (root == null ? null : root.getClass().getSimpleName())
            + "']";
    }
}
