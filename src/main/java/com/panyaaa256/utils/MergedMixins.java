package com.panyaaa256.utils;

import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;

import java.lang.reflect.Method;

/** Tells whether another mod's mixin was applied, without depending on that mod at compile time. */
public final class MergedMixins {

    private MergedMixins() {
    }

    /**
     * Whether {@code mixin} (a fully qualified class name) merged a method into {@code target}, from the annotation
     * Mixin leaves on merged methods. False when the mod is absent or its config turned the mixin off.
     */
    public static boolean applied(Class<?> target, String mixin) {
        for (Method method : target.getDeclaredMethods()) {
            MixinMerged merged = method.getAnnotation(MixinMerged.class);
            if (merged != null && merged.mixin().equals(mixin)) {
                return true;
            }
        }
        return false;
    }
}
