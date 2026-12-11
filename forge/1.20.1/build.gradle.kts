import org.gradle.api.tasks.compile.JavaCompile

buildscript {
    repositories {
        maven("https://repo.spongepowered.org/repository/maven-public/")
    }
    dependencies {
        classpath("org.spongepowered:mixingradle:0.7-SNAPSHOT")
    }
}

plugins {
    java
    id("net.minecraftforge.gradle") version "6.0.54"
}

apply(plugin = "org.spongepowered.mixin")

group = providers.gradleProperty("mod_group_id").get()
version = providers.gradleProperty("mod_version").get()
base { archivesName.set(providers.gradleProperty("mod_id").get()) }

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(17))
    withSourcesJar()
}

repositories {
    mavenCentral()
    maven("https://maven.minecraftforge.net")
    maven("https://cursemaven.com")
    maven("https://maven.createmod.net")
    maven("https://maven.blamejared.com")
    maven("https://maven.ithundxr.dev/mirror") {
        content { includeGroup("com.tterrag.registrate") }
    }
}

dependencies {
    val minecraftVersion = providers.gradleProperty("minecraft_version").get()
    val forgeVersion = providers.gradleProperty("forge_version").get()
    val createVersion = providers.gradleProperty("create_version").get()
    val jeiVersion = providers.gradleProperty("jei_version").get()

    minecraft("net.minecraftforge:forge:$minecraftVersion-$forgeVersion")
    implementation(fg.deobf("curse.maven:create-328085:7178761"))
    implementation(fg.deobf("net.createmod.ponder:Ponder-Forge-1.20.1:1.0.91"))
    compileOnly(fg.deobf("dev.engine-room.flywheel:flywheel-forge-api-1.20.1:1.0.5"))
    runtimeOnly(fg.deobf("dev.engine-room.flywheel:flywheel-forge-1.20.1:1.0.5"))
    compileOnly(fg.deobf("com.tterrag.registrate:Registrate:MC1.20-1.3.3"))
    implementation("io.github.llamalad7:mixinextras-forge:0.4.1")
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
    compileOnly(fg.deobf("mezz.jei:jei-1.20.1-common-api:$jeiVersion"))
    compileOnly(fg.deobf("mezz.jei:jei-1.20.1-forge-api:$jeiVersion"))
    runtimeOnly(fg.deobf("mezz.jei:jei-1.20.1-forge:$jeiVersion"))
    testImplementation(platform("org.junit:junit-bom:${providers.gradleProperty("junit_version").get()}"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

minecraft {
    mappings("official", providers.gradleProperty("minecraft_version").get())
    runs {
        create("client") {
            workingDirectory(file("run"))
            property("forge.logging.console.level", "info")
            property("mixin.env.remapRefMap", "true")
            property("mixin.env.refMapRemappingFile", "${projectDir}/build/createSrgToMcp/output.srg")
            mods { create("createprobabilitytuning") { source(sourceSets.main.get()) } }
        }
        create("server") {
            workingDirectory(file("run"))
            args("nogui")
            property("forge.logging.console.level", "info")
            property("mixin.env.remapRefMap", "true")
            property("mixin.env.refMapRemappingFile", "${projectDir}/build/createSrgToMcp/output.srg")
            mods { create("createprobabilitytuning") { source(sourceSets.main.get()) } }
        }
        create("gameTestServer") {
            workingDirectory(file("run/gametest"))
            property("forge.logging.console.level", "info")
            property("mixin.env.remapRefMap", "true")
            property("mixin.env.refMapRemappingFile", "${projectDir}/build/createSrgToMcp/output.srg")
            property("forge.enabledGameTestNamespaces", "createprobabilitytuning")
            mods { create("createprobabilitytuning") { source(sourceSets.main.get()) } }
        }
    }
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(17)
}

configure<org.spongepowered.asm.gradle.plugins.MixinExtension> {
    add(sourceSets.main.get(), "createprobabilitytuning.refmap.json")
    config("createprobabilitytuning.mixins.json")
}

val resourceProperties = mapOf(
    "mod_id" to providers.gradleProperty("mod_id").get(),
    "mod_name" to providers.gradleProperty("mod_name").get(),
    "mod_version" to providers.gradleProperty("mod_version").get(),
    "mod_authors" to providers.gradleProperty("mod_authors").get(),
    "mod_description" to providers.gradleProperty("mod_description").get(),
    "mod_license" to providers.gradleProperty("mod_license").get(),
    "forge_version_range" to providers.gradleProperty("forge_version_range").get(),
)

tasks.processResources {
    inputs.properties(resourceProperties)
    filesMatching(listOf("META-INF/mods.toml", "pack.mcmeta")) { expand(resourceProperties) }
}
