package com.peak885.blendin.launch;

import com.peak885.blendin.BlendIn;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class MixinSignerHack {

    private MixinSignerHack() {
    }

    /**
     * Removes the JVM's cached signer information for all packages
     * belonging to the replacement Mixin JAR.
     *
     * <p>The original Forge Mixin JAR may already have caused
     * ClassLoader#package2certs to associate org.spongepowered.asm.*
     * packages with its code-signing certificate. When Fabric Mixin
     * subsequently defines classes from a differently signed JAR,
     * ClassLoader.checkCerts() rejects them.</p>
     *
     * <p>Clearing these entries allows the replacement classes to
     * establish their own signer information.</p>
     */
    public static void clearPackageSigners(
            Module mixinModule,
            Set<String> mixinPackages
    ) throws Throwable {

        ClassLoader classLoader = mixinModule.getClassLoader();

        if (classLoader == null) {
            throw new IllegalStateException(
                    "Mixin module has no class loader"
            );
        }

        MethodHandles.Lookup trustedLookup = getTrustedLookup();

        VarHandle package2certsField =
                trustedLookup.findVarHandle(
                        ClassLoader.class,
                        "package2certs",
                        ConcurrentHashMap.class
                );

        @SuppressWarnings("unchecked")
        Map<String, ?> package2certs =
                (Map<String, ?>) package2certsField.get(classLoader);

        int removed = 0;

        for (String pkg : mixinPackages) {
            if (package2certs.remove(pkg) != null) {
                removed++;
            }
        }

        BlendIn.LOGGER.info(
                "Cleared signer information for {}/{} Mixin packages",
                removed,
                mixinPackages.size()
        );
    }

    private static MethodHandles.Lookup getTrustedLookup()
            throws Throwable {

        Field unsafeField =
                sun.misc.Unsafe.class.getDeclaredField("theUnsafe");

        unsafeField.setAccessible(true);

        sun.misc.Unsafe unsafe =
                (sun.misc.Unsafe) unsafeField.get(null);

        Field lookupField =
                MethodHandles.Lookup.class.getDeclaredField(
                        "IMPL_LOOKUP"
                );

        return (MethodHandles.Lookup)
                unsafe.getObject(
                        unsafe.staticFieldBase(lookupField),
                        unsafe.staticFieldOffset(lookupField)
                );
    }
}