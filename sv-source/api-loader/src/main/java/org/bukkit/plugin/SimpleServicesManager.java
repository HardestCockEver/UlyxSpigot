package org.bukkit.plugin;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableList.Builder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.Map.Entry;
import org.bukkit.Bukkit;
import org.bukkit.event.server.ServiceRegisterEvent;
import org.bukkit.event.server.ServiceUnregisterEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class SimpleServicesManager implements ServicesManager {
    private final Map<Class<?>, List<RegisteredServiceProvider<?>>> providers = new HashMap<>();

    @Override
    public <T> void register(@NotNull Class<T> service, @NotNull T provider, @NotNull Plugin plugin, @NotNull ServicePriority priority) {
        RegisteredServiceProvider<T> registeredProvider = null;
        synchronized (this.providers) {
            List<RegisteredServiceProvider<?>> registered = this.providers.get(service);
            if (registered == null) {
                registered = new ArrayList<>();
                this.providers.put(service, registered);
            }

            registeredProvider = new RegisteredServiceProvider<>(service, provider, priority, plugin);
            int position = Collections.binarySearch(registered, registeredProvider);
            if (position < 0) {
                registered.add(-(position + 1), registeredProvider);
            } else {
                registered.add(position, registeredProvider);
            }
        }

        Bukkit.getServer().getPluginManager().callEvent(new ServiceRegisterEvent(registeredProvider));
    }

    @Override
    public void unregisterAll(@NotNull Plugin plugin) {
        ArrayList<ServiceUnregisterEvent> unregisteredEvents = new ArrayList<>();
        synchronized (this.providers) {
            Iterator<Entry<Class<?>, List<RegisteredServiceProvider<?>>>> it = this.providers.entrySet().iterator();

            try {
                while (it.hasNext()) {
                    Entry<Class<?>, List<RegisteredServiceProvider<?>>> entry = it.next();
                    Iterator<RegisteredServiceProvider<?>> it2 = entry.getValue().iterator();

                    try {
                        while (it2.hasNext()) {
                            RegisteredServiceProvider<?> registered = it2.next();
                            if (registered.getPlugin().equals(plugin)) {
                                it2.remove();
                                unregisteredEvents.add(new ServiceUnregisterEvent(registered));
                            }
                        }
                    } catch (NoSuchElementException var9) {
                    }

                    if (entry.getValue().size() == 0) {
                        it.remove();
                    }
                }
            } catch (NoSuchElementException var10) {
            }
        }

        for (ServiceUnregisterEvent event : unregisteredEvents) {
            Bukkit.getServer().getPluginManager().callEvent(event);
        }
    }

    @Override
    public void unregister(@NotNull Class<?> service, @NotNull Object provider) {
        ArrayList<ServiceUnregisterEvent> unregisteredEvents = new ArrayList<>();
        synchronized (this.providers) {
            Iterator<Entry<Class<?>, List<RegisteredServiceProvider<?>>>> it = this.providers.entrySet().iterator();

            try {
                while (it.hasNext()) {
                    Entry<Class<?>, List<RegisteredServiceProvider<?>>> entry = it.next();
                    if (entry.getKey() == service) {
                        Iterator<RegisteredServiceProvider<?>> it2 = entry.getValue().iterator();

                        try {
                            while (it2.hasNext()) {
                                RegisteredServiceProvider<?> registered = it2.next();
                                if (registered.getProvider() == provider) {
                                    it2.remove();
                                    unregisteredEvents.add(new ServiceUnregisterEvent(registered));
                                }
                            }
                        } catch (NoSuchElementException var10) {
                        }

                        if (entry.getValue().size() == 0) {
                            it.remove();
                        }
                    }
                }
            } catch (NoSuchElementException var11) {
            }
        }

        for (ServiceUnregisterEvent event : unregisteredEvents) {
            Bukkit.getServer().getPluginManager().callEvent(event);
        }
    }

    @Override
    public void unregister(@NotNull Object provider) {
        ArrayList<ServiceUnregisterEvent> unregisteredEvents = new ArrayList<>();
        synchronized (this.providers) {
            Iterator<Entry<Class<?>, List<RegisteredServiceProvider<?>>>> it = this.providers.entrySet().iterator();

            try {
                while (it.hasNext()) {
                    Entry<Class<?>, List<RegisteredServiceProvider<?>>> entry = it.next();
                    Iterator<RegisteredServiceProvider<?>> it2 = entry.getValue().iterator();

                    try {
                        while (it2.hasNext()) {
                            RegisteredServiceProvider<?> registered = it2.next();
                            if (registered.getProvider().equals(provider)) {
                                it2.remove();
                                unregisteredEvents.add(new ServiceUnregisterEvent(registered));
                            }
                        }
                    } catch (NoSuchElementException var9) {
                    }

                    if (entry.getValue().size() == 0) {
                        it.remove();
                    }
                }
            } catch (NoSuchElementException var10) {
            }
        }

        for (ServiceUnregisterEvent event : unregisteredEvents) {
            Bukkit.getServer().getPluginManager().callEvent(event);
        }
    }

    @Nullable
    @Override
    public <T> T load(@NotNull Class<T> service) {
        synchronized (this.providers) {
            List<RegisteredServiceProvider<?>> registered = this.providers.get(service);
            return registered == null ? null : service.cast(registered.get(0).getProvider());
        }
    }

    @Nullable
    @Override
    public <T> RegisteredServiceProvider<T> getRegistration(@NotNull Class<T> service) {
        synchronized (this.providers) {
            List<RegisteredServiceProvider<?>> registered = this.providers.get(service);
            return registered == null ? null : (RegisteredServiceProvider)registered.get(0);
        }
    }

    @NotNull
    @Override
    public List<RegisteredServiceProvider<?>> getRegistrations(@NotNull Plugin plugin) {
        Builder<RegisteredServiceProvider<?>> ret = ImmutableList.builder();
        synchronized (this.providers) {
            for (List<RegisteredServiceProvider<?>> registered : this.providers.values()) {
                for (RegisteredServiceProvider<?> provider : registered) {
                    if (provider.getPlugin().equals(plugin)) {
                        ret.add(provider);
                    }
                }
            }
        }

        return ret.build();
    }

    @NotNull
    public <T> List<RegisteredServiceProvider<T>> getRegistrations(@NotNull Class<T> service) {
        Builder<RegisteredServiceProvider<T>> ret;
        synchronized (this.providers) {
            List<RegisteredServiceProvider<?>> registered = this.providers.get(service);
            if (registered == null) {
                return ImmutableList.of();
            }

            ret = ImmutableList.builder();

            for (RegisteredServiceProvider<?> provider : registered) {
                ret.add(provider);
            }
        }

        return ret.build();
    }

    @NotNull
    public Set<Class<?>> getKnownServices() {
        synchronized (this.providers) {
            return ImmutableSet.copyOf(this.providers.keySet());
        }
    }

    @Override
    public <T> boolean isProvidedFor(@NotNull Class<T> service) {
        synchronized (this.providers) {
            return this.providers.containsKey(service);
        }
    }
}
