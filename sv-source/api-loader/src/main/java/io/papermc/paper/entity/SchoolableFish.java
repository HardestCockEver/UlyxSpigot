package io.papermc.paper.entity;

import org.bukkit.entity.Fish;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface SchoolableFish extends Fish {
    void startFollowing(SchoolableFish var1);

    void stopFollowing();

    int getSchoolSize();

    int getMaxSchoolSize();

    @Nullable SchoolableFish getSchoolLeader();
}
