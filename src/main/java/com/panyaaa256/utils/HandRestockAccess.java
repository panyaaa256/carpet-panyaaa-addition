package com.panyaaa256.utils;

/**
 * Per-player opt-in flag for {@link HandRestock}, implemented on {@code ServerPlayer} by
 * {@code ServerPlayerMixin}.
 *
 * <p>The flag rides along in the player's own {@code playerdata} entry rather than in a file of our
 * own, so it follows the player through world copies and backups and disappears with them when they
 * are removed. Nothing has to be keyed by UUID and nothing has to be cleaned up on logout.
 */
public interface HandRestockAccess {

    boolean panyaaa$isHandRestockEnabled();

    void panyaaa$setHandRestockEnabled(boolean enabled);
}
