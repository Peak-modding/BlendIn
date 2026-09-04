# BlendIn

**Forge 1.21.1 compatibility layer for Fabric's maintained Sponge Mixin fork.**

BlendIn lets Forge 1.21.1 mods use Fabric's maintained Mixin implementation without leaving Forge's normal ModLauncher environment.

It handles the cursed runtime plumbing so you don't have to.

```text
Forge
  │
ModLauncher
  │
BlendIn
  ├─ replaces Forge's Mixin launch plugin
  ├─ provides Fabric Sponge Mixin
  └─ deals with the secure module system
```

## For developers

Add Fabric Mixin as `compileOnly`, then add BlendIn:

```gradle
repositories {
    mavenCentral()
    maven { url "https://peaksuperior885.github.io/peaks_maven/files/" }
}

dependencies {
    compileOnly "net.fabricmc:sponge-mixin:0.17.4+mixin.0.8.7"
    implementation "com.peak885:blendin:1.0.0-forge-1.21.1"
}
```

Don't like Peak Maven? **JitPack exists, I guess.**

```gradle
repositories {
    mavenCentral()
    maven { url "https://jitpack.io" }
}

dependencies {
    compileOnly "net.fabricmc:sponge-mixin:0.17.4+mixin.0.8.7"
    implementation "com.github.peaksuperior885:BlendIn:Forge-1.21.1-V1.0.0"
}
```

`compileOnly` is intentional. Your mod shouldn't ship another copy of Mixin. BlendIn handles the runtime side.

## Supported

| Component | Version |
|---|---|
| Minecraft | 1.21.1 |
| Forge | 52.x |
| Java | 21 |
| Fabric Sponge Mixin | 0.17.4 + Mixin 0.8.7 |

Currently intended for **Forge 1.21.1**.

## How it works

During ModLauncher startup, BlendIn replaces Forge's Mixin launch plugin with the bundled Fabric Mixin implementation and integrates it with Forge's secure module system.

It also handles the package signer nonsense required to make the JVM accept the replacement.

> **You write the mod. BlendIn deals with the JVM wizardry.**

And yes, it was a massive pain in the ass.

## Status

**Release** 😊

BlendIn has successfully demonstrated:

- ModLauncher transformation-service registration
- Forge Mixin launch-plugin replacement
- Fabric Mixin 0.8.7 initialization
- Secure module-system integration
- Package signer handling
- Loading Mixin directly from the bundled JAR

Real-world compatibility testing is still recommended.

## Credits

BlendIn uses **Fabric Sponge Mixin**:

`net.fabricmc:sponge-mixin:0.17.4+mixin.0.8.7`

Parts of the runtime integration were adapted from **MixinTransmogrifier** by Sinytra and its contributors.

See the upstream [project](https://github.com/Sinytra/MixinTransmogrifier) and [license](https://github.com/Sinytra/MixinTransmogrifier/blob/agentful/LICENSE.txt) for attribution and licensing.

## License

**PGCL-1.0 — Peak's General Cave License v1.0**

See [LICENSE.txt](LICENSE.txt).

> 🗿 The Rock has veto power.

## Contributing

Found a bug? Open an issue with:

- Minecraft + Forge versions
- BlendIn version
- Java version
- Relevant mods
- Full error log

And please don't reach for ASM before opening an issue.

**Seriously.**

## Why?

Forge's bundled Mixin implementation wasn't giving us what we needed, while Fabric's maintained fork had the functionality we wanted.

So obviously the reasonable solution was to replace Mixin during ModLauncher startup, inject another module into Forge's secure module system, fight JVM package signers, and hope nothing explodes.

It works.

We aren't questioning it.

### The important questions

**Does it work?**  
Yes.

**Should it exist?**  
Probably.

**Was it a massive pain in the ass?**  
Absolutely.

**Would we do it again?**  
...probably.

🪨 **Approved by The Rock.**

---

Made by **Peak885**.

🪨 Approved by The Rock.