package io.papermc.paper.event.executor;

import com.destroystokyo.paper.util.SneakyThrow;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodHandles.Lookup;
import java.lang.reflect.Method;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Internal
class MethodHandleEventExecutorTemplate implements EventExecutor {
    private static final Method METHOD;
    private static final MethodHandle HANDLE;
    private static final Class<? extends Event> EVENT_CLASS;

    @Override
    public void execute(Listener listener, Event event) throws EventException {
        if (EVENT_CLASS.isInstance(event)) {
            try {
                HANDLE.invokeExact((Listener)listener, (Event)event);
            } catch (Throwable var4) {
                SneakyThrow.sneaky(var4);
            }
        }
    }

    @Override
    public String toString() {
        return "MethodHandleEventExecutorTemplate['" + METHOD + "']";
    }

    static {
        Lookup lookup = MethodHandles.lookup();
        EventExecutorFactory.ClassData classData = EventExecutorFactory.classData(lookup);
        METHOD = classData.method();
        HANDLE = classData.methodHandle();
        EVENT_CLASS = classData.eventClass();
    }
}
