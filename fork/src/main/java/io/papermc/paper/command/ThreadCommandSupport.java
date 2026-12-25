package io.papermc.paper.command;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.CommandSender;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

final class ThreadCommandSupport {
    private ThreadCommandSupport() {
    }

    static boolean isEnabled() {
        return UlyxConfig.isDeveloperEnableThreadsCommand();
    }

    static void sendDisabledMessage(CommandSender sender) {
        sender.sendMessage("[UlyxSpigot] developer.enable-threads-command is false. Enable it in ulyxspigot/ulyxspigot.yml first.");
    }

    static List<Thread> getThreadSnapshot() {
        List<Thread> threads = new ArrayList<>(Thread.getAllStackTraces().keySet());
        threads.sort(Comparator.comparing(Thread::getName, String.CASE_INSENSITIVE_ORDER).thenComparingLong(Thread::getId));
        return threads;
    }

    static String toSuggestion(Thread thread) {
        return thread.getId() + ":" + thread.getName().replace(' ', '_');
    }

    static Thread findThreadByQuery(String query, List<Thread> threads) {
        if (query == null) {
            return null;
        } else {
            String trimmed = query.trim();
            if (trimmed.isEmpty()) {
                return null;
            } else {
                Thread match = findByIdToken(trimmed, threads);
                if (match != null) {
                    return match;
                } else {
                    String normalized = trimmed.replace('_', ' ');
                    match = findByName(normalized, threads, true);
                    if (match != null) {
                        return match;
                    } else {
                        if (!normalized.equals(trimmed)) {
                            match = findByName(trimmed, threads, true);
                            if (match != null) {
                                return match;
                            }
                        }

                        match = findByName(normalized, threads, false);
                        if (match != null) {
                            return match;
                        } else {
                            if (!normalized.equals(trimmed)) {
                                match = findByName(trimmed, threads, false);
                                if (match != null) {
                                    return match;
                                }
                            }

                            return null;
                        }
                    }
                }
            }
        }
    }

    private static Thread findByIdToken(String token, List<Thread> threads) {
        String idToken = token;
        int colonIndex = token.indexOf(58);
        if (colonIndex > 0) {
            idToken = token.substring(0, colonIndex);
        }

        try {
            long id = Long.parseLong(idToken);

            for (Thread thread : threads) {
                if (thread.getId() == id) {
                    return thread;
                }
            }
        } catch (NumberFormatException var8) {
        }

        return null;
    }

    private static Thread findByName(String name, List<Thread> threads, boolean exact) {
        String target = name.toLowerCase(Locale.ROOT);

        for (Thread thread : threads) {
            String threadName = thread.getName().toLowerCase(Locale.ROOT);
            if (exact ? threadName.equals(target) : threadName.contains(target)) {
                return thread;
            }
        }

        return null;
    }
}
