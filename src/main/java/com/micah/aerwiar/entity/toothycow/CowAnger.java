package com.micah.aerwiar.entity.toothycow;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;

/** Player grudges outlive an active path, logout, dimension change, or unloading the cow. */
final class CowAnger {
    private record Grudge(long until, int deaths) {}

    private final Map<UUID, Grudge> players = new HashMap<>();

    // The vanilla death counter also catches a respawn while this cow was unloaded.
    private static int deaths(Player player) {
        return player instanceof ServerPlayer serverPlayer
                ? serverPlayer.getStats().getValue(Stats.CUSTOM, Stats.DEATHS) : 0;
    }

    void remember(Player player, long now) {
        players.put(player.getUUID(), new Grudge(now + ToothyCow.config().behavior().targeting().playerAngerTicks(), deaths(player)));
    }

    boolean remembers(Player player, long now) {
        Grudge grudge = players.get(player.getUUID());
        if (grudge == null) return false;
        if (now >= grudge.until || player.isDeadOrDying() || deaths(player) != grudge.deaths) {
            players.remove(player.getUUID());
            return false;
        }
        return true;
    }

    boolean hasPlayers(long now) {
        if (!players.isEmpty()) players.values().removeIf(grudge -> now >= grudge.until);
        return !players.isEmpty();
    }

    void save(CompoundTag tag) {
        if (players.isEmpty()) return;
        ListTag list = new ListTag();
        players.forEach((id, grudge) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", id);
            entry.putLong("Until", grudge.until);
            entry.putInt("Deaths", grudge.deaths);
            list.add(entry);
        });
        tag.put("ToothyCowAnger", list);
    }

    void load(CompoundTag tag) {
        players.clear();
        ListTag list = tag.getList("ToothyCowAnger", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (entry.hasUUID("Player")) {
                players.put(entry.getUUID("Player"), new Grudge(entry.getLong("Until"), entry.getInt("Deaths")));
            }
        }
    }
}
