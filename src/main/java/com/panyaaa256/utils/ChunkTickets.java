package com.panyaaa256.utils;

import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.TicketStorage;

import java.util.*;

public final class ChunkTickets {

    public static final int MIN_LEVEL = 0;
    public static final int MAX_LEVEL = 45;

    private static final int FULL_CHUNK_LEVEL = ChunkLevel.byStatus(FullChunkStatus.FULL);

    private static final Comparator<ChunkPos> CHUNK_ORDER = Comparator.comparingInt(ChunkPositions::x).thenComparingInt(ChunkPositions::z);

    private ChunkTickets() {
    }

    public static List<ChunkPos> add(ServerLevel serverLevel, ChunkRange range, int level) {
        TicketStorage storage = ticketStorage(serverLevel);
        List<ChunkPos> loaded = new ArrayList<>();
        range.forEach(chunk -> {
            List<Integer> existing = levels(storage, ChunkPositions.pack(chunk));
            if (existing.stream().anyMatch(existingLevel -> existingLevel <= level)) {
                return;
            }
            existing.forEach(existingLevel -> serverLevel.getChunkSource()
                    .removeTicketWithRadius(TicketType.FORCED, chunk, FULL_CHUNK_LEVEL - existingLevel));
            serverLevel.getChunkSource().addTicket(new Ticket(TicketType.FORCED, level), chunk);
            loaded.add(chunk);
        });
        return loaded;
    }

    public static List<ChunkPos> remove(ServerLevel serverLevel, ChunkRange range) {
        List<ChunkPos> released = new ArrayList<>();
        range.forEach(chunk -> {
            if (!isForced(serverLevel, chunk)) {
                return;
            }
            for (int level = MIN_LEVEL; level <= MAX_LEVEL; level++) {
                serverLevel.getChunkSource().removeTicketWithRadius(TicketType.FORCED, chunk, FULL_CHUNK_LEVEL - level);
            }
            if (!isForced(serverLevel, chunk)) {
                released.add(chunk);
            }
        });
        return released;
    }

    public static int count(ServerLevel serverLevel) {
        return serverLevel.getForceLoadedChunks().size();
    }

    public static NavigableMap<Integer, List<ChunkPos>> byLevel(ServerLevel serverLevel) {
        TicketStorage storage = ticketStorage(serverLevel);
        NavigableMap<Integer, List<ChunkPos>> byLevel = new TreeMap<>();
        for (long packed : storage.getForceLoadedChunks()) {
            ChunkPos chunk = ChunkPositions.unpack(packed);
            for (int level : levels(storage, packed)) {
                byLevel.computeIfAbsent(level, key -> new ArrayList<>()).add(chunk);
            }
        }
        byLevel.values().forEach(chunks -> chunks.sort(CHUNK_ORDER));
        return byLevel;
    }

    public static List<Integer> levelsAt(ServerLevel serverLevel, ChunkPos chunk) {
        return levels(ticketStorage(serverLevel), ChunkPositions.pack(chunk));
    }

    private static List<Integer> levels(TicketStorage storage, long packed) {
        return storage.getTickets(packed).stream()
                .filter(ticket -> ticket.getType() == TicketType.FORCED)
                .map(Ticket::getTicketLevel)
                .distinct()
                .sorted()
                .toList();
    }

    private static TicketStorage ticketStorage(ServerLevel serverLevel) {
        return serverLevel.getDataStorage().computeIfAbsent(TicketStorage.TYPE);
    }

    private static boolean isForced(ServerLevel serverLevel, ChunkPos chunk) {
        return serverLevel.getForceLoadedChunks().contains(ChunkPositions.pack(chunk));
    }
}
