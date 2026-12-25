package org.bukkit;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import org.jetbrains.annotations.ApiStatus.Internal;

@Retention(RetentionPolicy.CLASS)
@Documented
@Deprecated(since = "1.13.2")
@Internal
public @interface UndefinedNullability {
    String value() default "";
}
