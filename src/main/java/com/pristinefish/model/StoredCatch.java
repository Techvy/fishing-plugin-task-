package com.pristinefish.model;

import java.time.Instant;

public record StoredCatch(
        Long id,
        String fishId,
        String rarity,
        double weightKg,
        double lengthCm,
        String biomeKey,
        String worldName,
        Instant caughtAt
) {
    /** Row coming from JDBC after insert retrieval not needed — id null for payloads not used anymore. */
    public static StoredCatch fromRow(long id,
                                      String fishId,
                                      String rarity,
                                      double w,
                                      double l,
                                      String biome,
                                      String world,
                                      Instant when) {
        return new StoredCatch(id, fishId, rarity, w, l, biome, world, when);
    }
}
