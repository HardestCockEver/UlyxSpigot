package io.papermc.paper;

import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.util.Services;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@NonExtendable
public interface ServerBuildInfo {
    Key BRAND_PAPER_ID = Key.key("papermc", "paper");

    static ServerBuildInfo buildInfo() {
        final class Holder {
            static final Optional<ServerBuildInfo> INSTANCE = Services.service(ServerBuildInfo.class);
        }

        return Holder.INSTANCE.orElseThrow();
    }

    Key brandId();

    @Experimental
    boolean isBrandCompatible(Key var1);

    String brandName();

    String minecraftVersionId();

    String minecraftVersionName();

    OptionalInt buildNumber();

    Instant buildTime();

    Optional<String> gitBranch();

    Optional<String> gitCommit();

    String asString(ServerBuildInfo.StringRepresentation var1);

    public static enum StringRepresentation {
        VERSION_SIMPLE,
        VERSION_FULL;
    }
}
