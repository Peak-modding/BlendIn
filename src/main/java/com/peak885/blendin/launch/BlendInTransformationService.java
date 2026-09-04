package com.peak885.blendin.launch;

import com.peak885.blendin.BlendIn;
import cpw.mods.jarhandling.SecureJar;
import cpw.mods.modlauncher.LaunchPluginHandler;
import cpw.mods.modlauncher.Launcher;
import cpw.mods.modlauncher.api.IEnvironment;
import cpw.mods.modlauncher.api.ITransformer;
import cpw.mods.modlauncher.api.ITransformationService;
import cpw.mods.modlauncher.serviceapi.ILaunchPluginService;
import net.minecraftforge.securemodules.SecureModuleClassLoader;
import org.spongepowered.asm.launch.MixinLaunchPlugin;

import java.io.InputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.module.ModuleReference;
import java.lang.module.ResolvedModule;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class BlendInTransformationService implements ITransformationService {

    private static final String MIXIN_MODULE = "org.spongepowered.mixin";
    private static final String SECURE_MODULE_REFERENCE_CLASS =
            "net.minecraftforge.securemodules.SecureModuleFinder$Reference";


    @Override
    public String name() {
        return "blendin";
    }


    @Override
    public void onLoad(
            IEnvironment environment,
            Set<String> otherServices
    ) {

        BlendIn.LOGGER.info("BlendIn loaded");
        BlendIn.LOGGER.info(
                "Other transformation services: {}",
                otherServices
        );


        try {

            replaceMixinLaunchPlugin();

            injectFabricMixin();


            BlendIn.LOGGER.info(
                    "Fabric Mixin injection complete!"
            );


        } catch (Throwable throwable) {

            BlendIn.LOGGER.error(
                    "Failed to inject Fabric Mixin",
                    throwable
            );

        }
    }



    @Override
    public void initialize(IEnvironment environment) {

        environment.findLaunchPlugin("mixin")
                .ifPresentOrElse(

                        plugin ->
                                BlendIn.LOGGER.info(
                                        "Mixin plugin: {}",
                                        plugin.getClass().getName()
                                ),

                        () ->
                                BlendIn.LOGGER.error(
                                        "Mixin plugin missing!"
                                )
                );

    }



    @Override
    public List<Resource> beginScanning(
            IEnvironment environment
    ) {

        return List.of();

    }



    @Override
    public List<ITransformer> transformers() {

        return List.of();

    }



    private static void replaceMixinLaunchPlugin() throws Exception {

        Field launchPluginsField =
                Launcher.class.getDeclaredField("launchPlugins");

        launchPluginsField.setAccessible(true);

        LaunchPluginHandler handler =
                (LaunchPluginHandler)
                        launchPluginsField.get(Launcher.INSTANCE);


        Field pluginsField =
                LaunchPluginHandler.class.getDeclaredField("plugins");

        pluginsField.setAccessible(true);


        @SuppressWarnings("unchecked")
        Map<String, ILaunchPluginService> plugins =
                (Map<String, ILaunchPluginService>)
                        pluginsField.get(handler);


        ILaunchPluginService old = plugins.get("mixin");

        BlendIn.LOGGER.info(
                "Old Mixin plugin: {}",
                old.getClass().getName()
        );


        plugins.put(
                "mixin",
                new MixinLaunchPlugin()
        );


        BlendIn.LOGGER.info(
                "Mixin plugin replaced"
        );
    }

    private static void injectFabricMixin() throws Throwable {

        Path mixinJarPath = extractFabricMixin();

        SecureJar mixinJar = SecureJar.from(mixinJarPath);


        Module mixinModule =
                Launcher.class
                        .getModule()
                        .getLayer()
                        .findModule(MIXIN_MODULE)
                        .orElseThrow(() ->
                                new IllegalStateException(
                                        "Mixin module not found"
                                )
                        );


        ResolvedModule resolvedModule =
                Launcher.class
                        .getModule()
                        .getLayer()
                        .configuration()
                        .findModule(MIXIN_MODULE)
                        .orElseThrow(() ->
                                new IllegalStateException(
                                        "Resolved Mixin module not found"
                                )
                        );


        ModuleReference reference =
                resolvedModule.reference();



        Class<?> secureModuleReferenceClass =
                Class.forName(
                        SECURE_MODULE_REFERENCE_CLASS,
                        false,
                        Launcher.class.getClassLoader()
                );


        if (!secureModuleReferenceClass.isInstance(reference)) {

            throw new IllegalStateException(
                    "Mixin module does not use SecureModuleFinder$Reference: "
                            + reference.getClass().getName()
            );

        }



        /*
         * Replace SecureJar backing (SecureModuleFinder$Reference#jar)
         */

        Field jarField =
                secureModuleReferenceClass.getDeclaredField(
                        "jar"
                );

        jarField.setAccessible(true);

        jarField.set(
                reference,
                mixinJar.moduleDataProvider()
        );



        /*
         * Replace manifest backing (SecureModuleFinder$Reference#manifest),
         * so it reflects the swapped-in jar instead of the original one.
         */

        Field manifestField =
                secureModuleReferenceClass.getDeclaredField(
                        "manifest"
                );

        manifestField.setAccessible(true);

        manifestField.set(
                reference,
                mixinJar.moduleDataProvider().getManifest()
        );



        /*
         * java.base does not open java.lang.module for deep reflection by
         * default, so open it to our own module before touching
         * ModuleReference's private fields below.
         */

        addOpensEdge(
                ModuleReference.class.getModule(),
                "java.lang.module",
                BlendInTransformationService.class.getModule()
        );



        /*
         * Replace module descriptor
         * (inherited from java.lang.module.ModuleReference — unaffected
         * by Forge's SecureModuleFinder fork)
         */

        Field descriptorField =
                ModuleReference.class
                        .getDeclaredField(
                                "descriptor"
                        );

        descriptorField.setAccessible(true);


        descriptorField.set(
                reference,
                mixinJar.moduleDataProvider()
                        .descriptor()
        );



        /*
         * Replace module location
         * (inherited from java.lang.module.ModuleReference — unaffected
         * by Forge's SecureModuleFinder fork)
         */

        Field locationField =
                ModuleReference.class
                        .getDeclaredField(
                                "location"
                        );

        locationField.setAccessible(true);


        locationField.set(
                reference,
                mixinJar.getRootPath()
                        .toUri()
        );



        /*
         * Allow Mixin module to read unnamed module
         */

        addReadEdge(
                mixinModule
        );


        /*
         * Clear the JVM's cached signer info for these packages before any
         * class from the (unsigned) Fabric jar gets defined into them —
         * see MixinSignerHack for why this is required.
         */

        MixinSignerHack.clearPackageSigners(
                mixinModule,
                mixinJar.getPackages()
        );


        if (mixinModule.getClassLoader() instanceof SecureModuleClassLoader mcl) {

            Field packageToOurModulesField =
                    SecureModuleClassLoader.class
                            .getDeclaredField("packageToOurModules");

            packageToOurModulesField.setAccessible(true);

            @SuppressWarnings("unchecked")
            Map<String, ResolvedModule> packageToOurModules =
                    (Map<String, ResolvedModule>)
                            packageToOurModulesField.get(mcl);


            for (String pkg : mixinJar.getPackages()) {
                packageToOurModules.put(pkg, resolvedModule);
            }

            BlendIn.LOGGER.info(
                    "Injected {} packages into ModLauncher lookup",
                    mixinJar.getPackages().size()
            );
        }

        BlendIn.LOGGER.info(
                "Mixin module replaced with Fabric Mixin jar: {}",
                mixinJar.getRootPath()
        );

    }




    private static MethodHandles.Lookup getTrustedLookup() throws Throwable {

        Field unsafeField =
                sun.misc.Unsafe.class.getDeclaredField("theUnsafe");

        unsafeField.setAccessible(true);

        sun.misc.Unsafe unsafe =
                (sun.misc.Unsafe) unsafeField.get(null);


        Field lookupField =
                MethodHandles.Lookup.class
                        .getDeclaredField("IMPL_LOOKUP");


        return (MethodHandles.Lookup)
                unsafe.getObject(
                        unsafe.staticFieldBase(lookupField),
                        unsafe.staticFieldOffset(lookupField)
                );
    }


    private static void addReadEdge(Module module) throws Throwable {

        MethodHandles.Lookup trustedLookup = getTrustedLookup();


        MethodHandle handle =
                trustedLookup.findVirtual(
                        Module.class,
                        "implAddReads",
                        MethodType.methodType(
                                void.class,
                                Module.class
                        )
                );


        handle.invokeExact(
                module,
                module.getClassLoader()
                        .getUnnamedModule()
        );
    }


    private static void addOpensEdge(
            Module fromModule,
            String packageName,
            Module toModule
    ) throws Throwable {

        MethodHandles.Lookup trustedLookup = getTrustedLookup();


        MethodHandle handle =
                trustedLookup.findVirtual(
                        Module.class,
                        "implAddOpens",
                        MethodType.methodType(
                                void.class,
                                String.class,
                                Module.class
                        )
                );


        handle.invokeExact(
                fromModule,
                packageName,
                toModule
        );
    }

    private static Path extractFabricMixin()
            throws Exception {


        Path output =
                Files.createTempFile(
                        "fabric-mixin",
                        ".jar"
                );


        try(InputStream input =
                    BlendIn.class
                            .getClassLoader()
                            .getResourceAsStream(
                                    "META-INF/jarjar/sponge-mixin-0.17.4+mixin.0.8.7.jar"
                            )) {


            if(input == null) {

                throw new IllegalStateException(
                        "Fabric Mixin jar missing from JarJar"
                );

            }


            Files.copy(
                    input,
                    output,
                    StandardCopyOption.REPLACE_EXISTING
            );

        }


        return output;

    }
}