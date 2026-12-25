package io.papermc.paper.plugin.provider.classloader;

import net.kyori.adventure.util.Services;

class PaperClassLoaderStorageAccess {
    static final PaperClassLoaderStorage INSTANCE = (PaperClassLoaderStorage)Services.service(PaperClassLoaderStorage.class).orElseThrow();
}
