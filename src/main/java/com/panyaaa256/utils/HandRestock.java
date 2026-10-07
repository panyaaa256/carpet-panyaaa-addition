package com.panyaaa256.utils;

import com.panyaaa256.PanyaaaSetting;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side refill of the held stack before it runs out.
 *
 * <p>Tweakeroo's client-side {@code tweakHandRestock} does this by sending a pair of slot clicks. If
 * that sequence is interrupted mid-way -- which happens while placing during a fall -- the picked-up
 * stack is left on the cursor and the feature stays broken for the rest of the descent. This
 * implementation moves items between {@link Inventory} slots directly instead, synchronously and
 * with no cursor involved, so there is no intermediate state that can be left half-finished.
 *
 * <p>The refill fills the hand back to a whole stack rather than trading it for another one. A
 * straight swap leaves the remainder in the slot it emptied, and that fragment is then worse than
 * useless: it is smaller than anything the hand will hold, so it is never chosen again, one is
 * created per refill, and once every remaining stack has been reduced to a fragment the refill stops
 * firing and the hand empties with items still in the inventory. Filling from the smallest stacks
 * upwards spends those fragments first, so they never pile up, and a full hand also means the refill
 * has to run far less often.
 */
public final class HandRestock {

    private HandRestock() {
    }

    /**
     * Key under which the per-player opt-in is stored in the player's {@code playerdata} entry.
     */
    public static final String SAVE_KEY = "panyaaaHandRestock";

    /**
     * Upper bound for the auto-computed threshold, so an outlier ping reading cannot make the swap
     * fire on every placement.
     */
    private static final int MAX_AUTO_THRESHOLD = 32;

    public static boolean isEnabled(ServerPlayer player) {
        return ((HandRestockAccess) player).panyaaa$isHandRestockEnabled();
    }

    public static void setEnabled(ServerPlayer player, boolean enabled) {
        ((HandRestockAccess) player).panyaaa$setHandRestockEnabled(enabled);
    }

    /**
     * Called from the use-item packet handlers, once per placement. Deliberately not batched to the
     * end of the tick: measured consumption while falling reaches ~2.3 items per tick, so a tick-end
     * check would miss placements made within the same tick.
     */
    public static void afterUse(ServerPlayer player, InteractionHand hand) {
        tryRestock(player, hand);
    }

    /**
     * Fallback for consumption paths that do not go through a use-item packet (finishing a food
     * item, a tool breaking, and so on). One count comparison per player per tick.
     */
    public static void onTick(MinecraftServer server) {
        if (!PanyaaaSetting.serverSideHandRestock) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tryRestock(player, InteractionHand.MAIN_HAND);
            tryRestock(player, InteractionHand.OFF_HAND);
        }
    }

    /**
     * @return true if a swap was performed.
     */
    public static boolean tryRestock(ServerPlayer player, InteractionHand hand) {
        if (!PanyaaaSetting.serverSideHandRestock) {
            return false;
        }
        if (player.isCreative() || player.isSpectator()) {
            // Creative does not consume items, so there is nothing to restock.
            return false;
        }
        if (!isEnabled(player)) {
            return false;
        }
        if (player.containerMenu != player.inventoryMenu) {
            // A container is open, so the player may be dragging a stack around. Moving items under
            // an open menu would fight with its own slot tracking; the next placement retries.
            return false;
        }

        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) {
            // Intentionally not handled: once the hand is empty there is no reliable way to know
            // what should go back into it. With a threshold >= 1 and a per-event check the count
            // never reaches zero, so this path only means "no matching stack existed".
            return false;
        }
        if (held.getMaxStackSize() <= 1) {
            // Tools, armour, and other unstackables are out of scope.
            return false;
        }

        int threshold = effectiveThreshold(player);
        if (threshold <= 0 || held.getCount() > threshold) {
            return false;
        }

        int need = held.getMaxStackSize() - held.getCount();
        if (need <= 0) {
            return false;
        }

        Inventory inventory = player.getInventory();
        int targetSlot = handSlot(inventory, hand);

        // Top the held stack up to a full one, draining the smallest matching stacks first. Taking
        // from the smallest is what consumes the odd remainders left by earlier refills instead of
        // stranding them: swapping two slots deposits the remainder into the slot it just emptied,
        // where a "strictly larger" source rule can never pick it up again, so one dead fragment
        // accumulated per refill until nothing qualified as a source and the hand ran dry with items
        // still sitting in the inventory.
        boolean refilled = false;
        while (need > 0) {
            int sourceSlot = findSmallestSource(inventory, held, targetSlot);
            if (sourceSlot < 0) {
                break;
            }
            ItemStack source = inventory.getItem(sourceSlot);
            int taken = Math.min(need, source.getCount());

            // Paired shrink/grow, so the total is conserved by construction.
            source.shrink(taken);
            held.grow(taken);
            need -= taken;

            if (source.isEmpty()) {
                inventory.setItem(sourceSlot, ItemStack.EMPTY);
            }
            sendSlot(player, sourceSlot);
            refilled = true;
        }

        if (!refilled) {
            return false;
        }

        // Write the hand back explicitly: for the offhand this routes through EntityEquipment, which
        // is what notices the change. Then push immediately rather than waiting for the menu's own
        // sync at the end of the tick, which would cost up to a further 50 ms. This packet maps
        // straight onto `player.getInventory().setItem(slot, stack)` on the client and carries no
        // state id, so there is no container revision for a mismatch to creep into.
        inventory.setItem(targetSlot, held);
        inventory.setChanged();
        sendSlot(player, targetSlot);
        return true;
    }

    /**
     * Required threshold is (round-trip time x consumption rate). Measured consumption while falling
     * and placing is ~2.3 items per tick, so a 100 ms ping needs roughly 5-6 items of headroom. A
     * fixed value would under-serve high-ping players, so derive it from the actual latency unless
     * the rule specifies a concrete number.
     */
    private static int effectiveThreshold(ServerPlayer player) {
        int configured = PanyaaaSetting.serverSideHandRestockThreshold;
        if (configured >= 0) {
            return configured;
        }
        int latencyMs = Math.max(0, player.connection.latency());
        int latencyTicks = Math.max(1, (int) Math.ceil(latencyMs / 50.0D));
        return Math.min(MAX_AUTO_THRESHOLD, 4 + latencyTicks * 4);
    }

    private static int handSlot(Inventory inventory, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND
                ? inventory.getSelectedSlot()
                : Inventory.SLOT_OFFHAND;
    }

    /**
     * Picks the smallest matching stack, so the fragments left behind by earlier refills are spent
     * before a full stack is broken into. At most one partial stack of an item survives, and empty
     * slots are handed back to the player.
     *
     * <p>Matching uses full component equality. Comparing item ids alone misbehaves on filled
     * shulker boxes, potions, enchanted books, and the bucket variants.
     *
     * <p>Only the main inventory (hotbar plus storage) is scanned. Armour and the offhand are
     * outside {@link Inventory#INVENTORY_SIZE}, which also means the offhand is never its own source.
     */
    private static int findSmallestSource(Inventory inventory, ItemStack held, int targetSlot) {
        int bestSlot = -1;
        int bestCount = Integer.MAX_VALUE;

        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (slot == targetSlot) {
                continue;
            }
            ItemStack candidate = inventory.getItem(slot);
            if (candidate.isEmpty() || candidate.getCount() >= bestCount) {
                continue;
            }
            if (!ItemStack.isSameItemSameComponents(held, candidate)) {
                continue;
            }
            bestSlot = slot;
            bestCount = candidate.getCount();
        }
        return bestSlot;
    }

    private static void sendSlot(ServerPlayer player, int slot) {
        player.connection.send(new ClientboundSetPlayerInventoryPacket(slot, player.getInventory().getItem(slot)));
    }
}
