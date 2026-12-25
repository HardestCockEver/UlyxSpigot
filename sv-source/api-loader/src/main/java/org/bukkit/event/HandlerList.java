package org.bukkit.event;

import java.lang.StackWalker.Option;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;
import org.jetbrains.annotations.NotNull;

public class HandlerList {
    private volatile RegisteredListener[] handlers = null;
    private final EnumMap<EventPriority, ArrayList<RegisteredListener>> handlerslots;
    private static final ArrayList<HandlerList> allLists = new ArrayList<>();
    private static final Set<String> EVENT_TYPES = ConcurrentHashMap.newKeySet();

    public static void bakeAll() {
        synchronized (allLists) {
            for (HandlerList h : allLists) {
                h.bake();
            }
        }
    }

    public static void unregisterAll() {
        synchronized (allLists) {
            for (HandlerList h : allLists) {
                synchronized (h) {
                    for (List<RegisteredListener> list : h.handlerslots.values()) {
                        list.clear();
                    }

                    h.handlers = null;
                }
            }
        }
    }

    public static void unregisterAll(@NotNull Plugin plugin) {
        synchronized (allLists) {
            for (HandlerList h : allLists) {
                h.unregister(plugin);
            }
        }
    }

    public static void unregisterAll(@NotNull Listener listener) {
        synchronized (allLists) {
            for (HandlerList h : allLists) {
                h.unregister(listener);
            }
        }
    }

    public HandlerList() {
        StackWalker.getInstance(EnumSet.of(Option.RETAIN_CLASS_REFERENCE), 4)
            .walk(s -> s.filter(f -> Event.class.isAssignableFrom(f.getDeclaringClass())).findFirst())
            .map(f -> f.getDeclaringClass().getName())
            .ifPresent(EVENT_TYPES::add);
        this.handlerslots = new EnumMap<>(EventPriority.class);

        for (EventPriority o : EventPriority.values()) {
            this.handlerslots.put(o, new ArrayList<>());
        }

        synchronized (allLists) {
            allLists.add(this);
        }
    }

    public synchronized void register(@NotNull RegisteredListener listener) {
        if (this.handlerslots.get(listener.getPriority()).contains(listener)) {
            throw new IllegalStateException("This listener is already registered to priority " + listener.getPriority().toString());
        } else {
            this.handlers = null;
            this.handlerslots.get(listener.getPriority()).add(listener);
        }
    }

    public void registerAll(@NotNull Collection<RegisteredListener> listeners) {
        for (RegisteredListener listener : listeners) {
            this.register(listener);
        }
    }

    public synchronized void unregister(@NotNull RegisteredListener listener) {
        if (this.handlerslots.get(listener.getPriority()).remove(listener)) {
            this.handlers = null;
        }
    }

    public synchronized void unregister(@NotNull Plugin plugin) {
        boolean changed = false;

        for (List<RegisteredListener> list : this.handlerslots.values()) {
            ListIterator<RegisteredListener> i = list.listIterator();

            while (i.hasNext()) {
                if (i.next().getPlugin().equals(plugin)) {
                    i.remove();
                    changed = true;
                }
            }
        }

        if (changed) {
            this.handlers = null;
        }
    }

    public synchronized void unregister(@NotNull Listener listener) {
        boolean changed = false;

        for (List<RegisteredListener> list : this.handlerslots.values()) {
            ListIterator<RegisteredListener> i = list.listIterator();

            while (i.hasNext()) {
                if (i.next().getListener().equals(listener)) {
                    i.remove();
                    changed = true;
                }
            }
        }

        if (changed) {
            this.handlers = null;
        }
    }

    public synchronized void bake() {
        if (this.handlers == null) {
            List<RegisteredListener> entries = new ArrayList<>();

            for (Entry<EventPriority, ArrayList<RegisteredListener>> entry : this.handlerslots.entrySet()) {
                entries.addAll(entry.getValue());
            }

            this.handlers = entries.toArray(new RegisteredListener[entries.size()]);
        }
    }

    @NotNull
    public RegisteredListener[] getRegisteredListeners() {
        while (true) {
            RegisteredListener[] handlers = this.handlers;
            if (this.handlers != null) {
                return handlers;
            }

            this.bake();
        }
    }

    @NotNull
    public static ArrayList<RegisteredListener> getRegisteredListeners(@NotNull Plugin plugin) {
        ArrayList<RegisteredListener> listeners = new ArrayList<>();
        synchronized (allLists) {
            for (HandlerList h : allLists) {
                synchronized (h) {
                    for (List<RegisteredListener> list : h.handlerslots.values()) {
                        for (RegisteredListener listener : list) {
                            if (listener.getPlugin().equals(plugin)) {
                                listeners.add(listener);
                            }
                        }
                    }
                }
            }

            return listeners;
        }
    }

    @NotNull
    public static ArrayList<HandlerList> getHandlerLists() {
        synchronized (allLists) {
            return (ArrayList<HandlerList>)allLists.clone();
        }
    }
}
