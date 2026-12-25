package org.bukkit.plugin.java;

import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;
import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.maven.repository.internal.MavenRepositorySystemUtils;
import org.bukkit.plugin.PluginDescriptionFile;
import org.eclipse.aether.DefaultRepositorySystemSession;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.artifact.Artifact;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.collection.CollectRequest;
import org.eclipse.aether.connector.basic.BasicRepositoryConnectorFactory;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.impl.DefaultServiceLocator;
import org.eclipse.aether.repository.LocalRepository;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.aether.repository.RemoteRepository.Builder;
import org.eclipse.aether.resolution.ArtifactResult;
import org.eclipse.aether.resolution.DependencyRequest;
import org.eclipse.aether.resolution.DependencyResolutionException;
import org.eclipse.aether.resolution.DependencyResult;
import org.eclipse.aether.spi.connector.RepositoryConnectorFactory;
import org.eclipse.aether.spi.connector.transport.TransporterFactory;
import org.eclipse.aether.transfer.AbstractTransferListener;
import org.eclipse.aether.transfer.TransferEvent;
import org.eclipse.aether.transport.http.HttpTransporterFactory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public class LibraryLoader {
    private final Logger logger;
    private final RepositorySystem repository;
    private final DefaultRepositorySystemSession session;
    private final List<RemoteRepository> repositories;
    public static BiFunction<URL[], ClassLoader, URLClassLoader> LIBRARY_LOADER_FACTORY;
    public static Function<List<Path>, List<Path>> REMAPPER;

    private static List<RemoteRepository> getRepositories() {
        return List.of(new Builder("central", "default", MavenLibraryResolver.MAVEN_CENTRAL_DEFAULT_MIRROR).build());
    }

    public LibraryLoader(@NotNull final Logger logger) {
        this.logger = logger;
        DefaultServiceLocator locator = MavenRepositorySystemUtils.newServiceLocator();
        locator.addService(RepositoryConnectorFactory.class, BasicRepositoryConnectorFactory.class);
        locator.addService(TransporterFactory.class, HttpTransporterFactory.class);
        this.repository = (RepositorySystem)locator.getService(RepositorySystem.class);
        this.session = MavenRepositorySystemUtils.newSession();
        this.session.setSystemProperties(System.getProperties());
        this.session.setChecksumPolicy("fail");
        this.session.setLocalRepositoryManager(this.repository.newLocalRepositoryManager(this.session, new LocalRepository("libraries")));
        this.session.setTransferListener(new AbstractTransferListener() {
            public void transferStarted(@NotNull TransferEvent event) {
                logger.log(Level.INFO, "Downloading {0}", event.getResource().getRepositoryUrl() + event.getResource().getResourceName());
            }
        });
        this.session.setSystemProperties(System.getProperties());
        this.session.setReadOnly();
        this.repositories = this.repository.newResolutionRepositories(this.session, getRepositories());
    }

    @Nullable
    public ClassLoader createLoader(@NotNull PluginDescriptionFile desc) {
        return this.createLoader(desc, null);
    }

    @Nullable
    public ClassLoader createLoader(@NotNull PluginDescriptionFile desc, @Nullable List<Path> paperLibraryPaths) {
        if (desc.getLibraries().isEmpty() && paperLibraryPaths == null) {
            return null;
        } else {
            this.logger
                .log(
                    Level.INFO,
                    "[{0}] Loading {1} libraries... please wait",
                    new Object[]{Objects.requireNonNullElseGet(desc.getPrefix(), desc::getName), desc.getLibraries().size()}
                );
            List<Dependency> dependencies = new ArrayList<>();

            for (String library : desc.getLibraries()) {
                Artifact artifact = new DefaultArtifact(library);
                Dependency dependency = new Dependency(artifact, null);
                dependencies.add(dependency);
            }

            DependencyResult result;
            if (!dependencies.isEmpty()) {
                try {
                    result = this.repository
                        .resolveDependencies(this.session, new DependencyRequest(new CollectRequest((Dependency)null, dependencies, this.repositories), null));
                } catch (DependencyResolutionException var13) {
                    throw new RuntimeException("Error resolving libraries", var13);
                }
            } else {
                result = null;
            }

            List<URL> jarFiles = new ArrayList<>();
            List<Path> jarPaths = new ArrayList<>();
            if (paperLibraryPaths != null) {
                jarPaths.addAll(paperLibraryPaths);
            }

            if (result != null) {
                for (ArtifactResult artifact : result.getArtifactResults()) {
                    jarPaths.add(artifact.getArtifact().getFile().toPath());
                }
            }

            if (REMAPPER != null) {
                jarPaths = REMAPPER.apply(jarPaths);
            }

            for (Path path : jarPaths) {
                File file = path.toFile();

                URL url;
                try {
                    url = file.toURI().toURL();
                } catch (MalformedURLException var12) {
                    throw new AssertionError(var12);
                }

                jarFiles.add(url);
                this.logger.log(Level.INFO, "[{0}] Loaded library {1}", new Object[]{Objects.requireNonNullElseGet(desc.getPrefix(), desc::getName), file});
            }

            URLClassLoader loader;
            if (LIBRARY_LOADER_FACTORY == null) {
                loader = new URLClassLoader(jarFiles.toArray(new URL[jarFiles.size()]), this.getClass().getClassLoader());
            } else {
                loader = LIBRARY_LOADER_FACTORY.apply(jarFiles.toArray(new URL[jarFiles.size()]), this.getClass().getClassLoader());
            }

            return loader;
        }
    }
}
