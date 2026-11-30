package com.panyaaa256.optimization.explosion;

import com.panyaaa256.PanyaaaExtension;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;

/**
 * Tells whether a subclass overrides a method, finding the method by its signature instead of its name. On 1.21.11
 * the game runs with intermediary names ({@code method_5774}), so a lookup by the Mojang name finds nothing outside
 * the dev environment.
 */
final class OverrideCheck {

    /** The method this checks, or null when the signature did not pick exactly one; then nothing counts as pure. */
    private final Method method;

    private OverrideCheck(Method method) {
        this.method = method;
    }

    /**
     * Finds the public instance method of {@code owner} with exactly this return type and these parameter types.
     * If there is none or more than one, logs a warning and returns a check that never passes, so the caller falls
     * back to the original code.
     */
    static OverrideCheck of(Class<?> owner, Class<?> returnType, Class<?>... parameterTypes) {
        Method found = null;
        for (Method candidate : owner.getDeclaredMethods()) {
            int modifiers = candidate.getModifiers();
            if (!Modifier.isPublic(modifiers) || Modifier.isStatic(modifiers) || candidate.isSynthetic()
                    || candidate.getReturnType() != returnType || !Arrays.equals(candidate.getParameterTypes(), parameterTypes)) {
                continue;
            }
            if (found != null) {
                PanyaaaExtension.LOGGER.warn("Two methods of {} match {}: {} and {}; the explosion part of parityOptimizations stays off",
                        owner.getName(), describe(returnType, parameterTypes), found.getName(), candidate.getName());
                return new OverrideCheck(null);
            }
            found = candidate;
        }
        if (found == null) {
            PanyaaaExtension.LOGGER.warn("No method of {} matches {}; the explosion part of parityOptimizations stays off",
                    owner.getName(), describe(returnType, parameterTypes));
        }
        return new OverrideCheck(found);
    }

    /** Whether {@code type} inherits the method as declared in its owner, without an override anywhere in between. */
    boolean notOverriddenBy(Class<?> type) {
        if (this.method == null) {
            return false;
        }
        try {
            return type.getMethod(this.method.getName(), this.method.getParameterTypes()).getDeclaringClass() == this.method.getDeclaringClass();
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    private static String describe(Class<?> returnType, Class<?>[] parameterTypes) {
        StringBuilder builder = new StringBuilder(returnType.getSimpleName()).append('(');
        for (int i = 0; i < parameterTypes.length; i++) {
            builder.append(i == 0 ? "" : ", ").append(parameterTypes[i].getSimpleName());
        }
        return builder.append(')').toString();
    }
}
