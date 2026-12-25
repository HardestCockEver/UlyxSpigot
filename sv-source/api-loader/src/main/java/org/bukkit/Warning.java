package org.bukkit;

import com.google.common.collect.ImmutableMap;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Locale;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Target({ElementType.CONSTRUCTOR, ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Warning {
    boolean value() default false;

    String reason() default "";

    public static enum WarningState {
        ON,
        OFF,
        DEFAULT;

        private static final Map<String, Warning.WarningState> values = ImmutableMap.builder()
            .put("off", OFF)
            .put("false", OFF)
            .put("f", OFF)
            .put("no", OFF)
            .put("n", OFF)
            .put("on", ON)
            .put("true", ON)
            .put("t", ON)
            .put("yes", ON)
            .put("y", ON)
            .put("", DEFAULT)
            .put("d", DEFAULT)
            .put("default", DEFAULT)
            .build();

        public boolean printFor(@Nullable Warning warning) {
            if (Boolean.getBoolean("paper.alwaysPrintWarningState")) {
                return true;
            } else {
                return this != DEFAULT ? this == ON : warning == null || warning.value();
            }
        }

        @NotNull
        public static Warning.WarningState value(@Nullable String value) {
            if (value == null) {
                return DEFAULT;
            } else {
                Warning.WarningState state = values.get(value.toLowerCase(Locale.ROOT));
                return state == null ? DEFAULT : state;
            }
        }
    }
}
