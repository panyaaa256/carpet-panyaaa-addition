package com.panyaaa256.optimization.piston;

import com.panyaaa256.PanyaaaExtension;
import com.panyaaa256.mixin.EntitySectionStorageAccessor;
import com.panyaaa256.mixin.LevelEntityGetterAdapterAccessor;
import com.panyaaa256.mixin.LevelInvoker;
import com.panyaaa256.utils.MergedMixins;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.level.entity.LevelEntityGetterAdapter;
import net.minecraft.world.phys.AABB;

/**
 * Answers "can {@code level.getEntities(except, box)} find anything at all?" with a few hash lookups.
 *
 * <p>Vanilla's {@code EntitySectionStorage.forEachAccessibleNonEmptySection} walks, for each section column x in
 * range, every section id with that x in a sorted set, across the whole world's y and z, and filters them. Looking
 * up the handful of section keys inside the box directly gives the same answer.
 *
 * <p>Lithium's {@code entity.fast_retrieval} already replaces that walk with the same direct lookups for boxes this
 * small. With it, the check saves next to nothing when the box is empty and repeats Lithium's lookups when it is not,
 * which in a world eater (TNT and items around the pistons) is nearly always: a 1.21.11 JFR showed the search as
 * expensive as without the check, plus the check itself.
 */
public final class EntitySections {

    private static final String LITHIUM_FAST_RETRIEVAL = "net.caffeinemc.mods.lithium.mixin.entity.fast_retrieval.EntitySectionStorageMixin";

    /** Whether {@link #certainlyEmpty} is worth calling: false when Lithium's {@code entity.fast_retrieval} is applied. */
    public static final boolean WORTH_CHECKING = worthChecking();

    /** Boxes spanning more sections than this go the vanilla way; piston boxes span at most 8. */
    private static final int MAX_SECTIONS = 27;

    private EntitySections() {
    }

    private static boolean worthChecking() {
        if (MergedMixins.applied(EntitySectionStorage.class, LITHIUM_FAST_RETRIEVAL)) {
            PanyaaaExtension.LOGGER.info("Lithium's entity.fast_retrieval is active; the piston-entity-push part of parityOptimizations stays off");
            return false;
        }
        return true;
    }

    /**
     * True only if {@code level.getEntities(except, box)} would return an empty list whatever the predicate: no
     * accessible non-empty entity section overlaps the box (with the margins vanilla adds) and there are no dragon
     * parts. False when unsure.
     */
    public static boolean certainlyEmpty(Level level, AABB box) {
        if (!level.dragonParts().isEmpty()) {
            return false;
        }
        LevelEntityGetter<Entity> getter = ((LevelInvoker) level).panyaaa$getEntityGetter();
        if (!(getter instanceof LevelEntityGetterAdapter<?> adapter)) {
            return false;
        }
        Long2ObjectMap<? extends EntitySection<?>> sections =
                ((EntitySectionStorageAccessor) ((LevelEntityGetterAdapterAccessor) adapter).panyaaa$getSectionStorage()).panyaaa$getSections();

        // The same margins as forEachAccessibleNonEmptySection.
        int xMin = SectionPos.posToSectionCoord(box.minX - 2.0);
        int yMin = SectionPos.posToSectionCoord(box.minY - 4.0);
        int zMin = SectionPos.posToSectionCoord(box.minZ - 2.0);
        int xMax = SectionPos.posToSectionCoord(box.maxX + 2.0);
        int yMax = SectionPos.posToSectionCoord(box.maxY + 0.0);
        int zMax = SectionPos.posToSectionCoord(box.maxZ + 2.0);
        if ((long) (xMax - xMin + 1) * (yMax - yMin + 1) * (zMax - zMin + 1) > MAX_SECTIONS) {
            return false;
        }
        for (int x = xMin; x <= xMax; x++) {
            for (int y = yMin; y <= yMax; y++) {
                for (int z = zMin; z <= zMax; z++) {
                    EntitySection<?> section = sections.get(SectionPos.asLong(x, y, z));
                    if (section != null && !section.isEmpty() && section.getStatus().isAccessible()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
