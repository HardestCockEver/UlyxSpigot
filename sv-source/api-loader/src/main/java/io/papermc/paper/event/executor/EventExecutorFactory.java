package io.papermc.paper.event.executor;

import java.io.IOException;
import java.io.InputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.MethodHandles.Lookup;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Objects;
import org.bukkit.event.Event;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Internal
public final class EventExecutorFactory {
    private static final byte[] TEMPLATE_CLASS_BYTES;

    private EventExecutorFactory() {
    }

    public static EventExecutor create(Method method, Class<? extends Event> eventClass) {
        List<?> classData = List.of(method, eventClass);

        try {
            Lookup newClass = MethodHandles.lookup().defineHiddenClassWithClassData(TEMPLATE_CLASS_BYTES, classData, true);
            return newClass.lookupClass().asSubclass(EventExecutor.class).getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException var4) {
            throw new AssertionError(var4);
        }
    }

    static EventExecutorFactory.ClassData classData(Lookup lookup) {
        try {
            Method method = MethodHandles.classDataAt(lookup, "_", Method.class, 0);
            MethodHandle mh = lookup.unreflect(method);
            if (Modifier.isStatic(method.getModifiers())) {
                mh = MethodHandles.dropArguments(mh, 0, Listener.class);
            }

            mh = mh.asType(MethodType.methodType(void.class, Listener.class, Event.class));
            Class<?> eventClass = MethodHandles.classDataAt(lookup, "_", Class.class, 1);
            return new EventExecutorFactory.ClassData(method, mh, eventClass.asSubclass(Event.class));
        } catch (ReflectiveOperationException var4) {
            throw new AssertionError(var4);
        }
    }

    static {
        try {
            try (InputStream is = EventExecutorFactory.class.getResourceAsStream("MethodHandleEventExecutorTemplate.class")) {
                TEMPLATE_CLASS_BYTES = Objects.requireNonNull(is, "template class is missing").readAllBytes();
            }
        } catch (IOException var5) {
            throw new AssertionError(var5);
        }
    }

    record ClassData(Method method, MethodHandle methodHandle, Class<? extends Event> eventClass) {
    }
}
