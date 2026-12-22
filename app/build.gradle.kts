import org.gradle.internal.os.OperatingSystem

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Versions
//
// The version code is the number of commits in the history, so it rises with every commit;
// -PversionCode=N overrides it where there is no history. Dev builds (-Pdev=true) add
// "-dev.<version code>" to the name, so a bug report names the exact build. Once baseVersionName
// is released (its tag v<version> exists), dev builds are named for the next patch, so they never
// look older than the release to Obtainium or anyone else.
val baseVersionName = "0.1.0"
val isDevBuild: Boolean = providers.gradleProperty("dev").map { it == "true" }.getOrElse(false)
fun gitOut(vararg args: String): String = runCatching {
    providers.exec {
        commandLine("git", *args)
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim()
}.getOrDefault("")
val appVersionCode: Int = providers.gradleProperty("versionCode").map { it.toInt() }
    .getOrElse(gitOut("rev-list", "--count", "HEAD").toIntOrNull() ?: 1)
    .coerceAtLeast(1)
val isBaseReleased: Boolean = gitOut("tag", "--list", "v$baseVersionName").isNotEmpty()
val devBaseVersionName: String = if (!isBaseReleased) baseVersionName else
    baseVersionName.split(".").let { parts ->
        (parts.dropLast(1) + (parts.last().toInt() + 1).toString()).joinToString(".")
    }
val appVersionName: String = if (isDevBuild) "$devBaseVersionName-dev.$appVersionCode" else baseVersionName
val gitCommit: String = gitOut("rev-parse", "--short=12", "HEAD").ifEmpty { "unknown" }
val gitCommitTime: Long = gitOut("log", "-1", "--format=%ct").toLongOrNull() ?: 0L
val gitDirty: Boolean = gitOut("status", "--porcelain", "--untracked-files=no").isNotEmpty()

// Signing, as Heidrun's: a release is signed when KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS and
// KEY_PASSWORD are all set (CI sets them from its secrets), and unsigned when none are. Some but
// not all is always a mistake, so it stops the build. The key itself is never in the repository.
val signingVars = listOf("KEYSTORE_FILE", "KEYSTORE_PASSWORD", "KEY_ALIAS", "KEY_PASSWORD")
    .associateWith { providers.environmentVariable(it).orNull?.takeIf(String::isNotEmpty) }
val signingMissing = signingVars.filterValues { it == null }.keys
val signingRequested = signingMissing.size < signingVars.size
if (signingRequested && signingMissing.isNotEmpty()) {
    throw GradleException(
        "Release signing is partly set up. Missing: ${signingMissing.joinToString(", ")}. " +
            "Set all of ${signingVars.keys.joinToString(", ")}, or none of them to build unsigned."
    )
}
if (signingRequested && !file(signingVars.getValue("KEYSTORE_FILE")!!).exists()) {
    throw GradleException("KEYSTORE_FILE is set, but there is no such file.")
}

android {
    namespace = "fail.terrible.dev.hermod"
    compileSdk = 37
    // The NDK the engine is built with (cargo-ndk), and that strips it.
    ndkVersion = "30.0.16248370"
    defaultConfig {
        applicationId = "fail.terrible.dev.hermod"
        minSdk = 31
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "GIT_COMMIT", "\"$gitCommit\"")
        buildConfigField("long", "GIT_COMMIT_TIME", "${gitCommitTime}L")
        buildConfigField("boolean", "GIT_DIRTY", "$gitDirty")
        buildConfigField("boolean", "DEV_BUILD", "$isDevBuild")
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }
    signingConfigs {
        if (signingRequested) {
            create("release") {
                storeFile = file(signingVars.getValue("KEYSTORE_FILE")!!)
                storePassword = signingVars.getValue("KEYSTORE_PASSWORD")
                keyAlias = signingVars.getValue("KEY_ALIAS")
                keyPassword = signingVars.getValue("KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".debug"
        }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (signingRequested) signingConfigs.getByName("release") else null
        }
    }
    testOptions {
        // Robolectric reads the app's own strings and resources.
        unitTests.isIncludeAndroidResources = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    sourceSets["main"].kotlin.directories.add(layout.buildDirectory.dir("generated/uniffi").get().asFile.path)
    dependenciesInfo {
        // No dependency metadata in the APK (for F-Droid and IzzyOnDroid).
        includeInApk = false
        includeInBundle = false
    }
}
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// The engine
//
// hermod-mobile, in the hermod-client submodule, built with cargo-ndk for each ABI into
// src/main/jniLibs, and its Kotlin bindings generated by UniFFI from the built library.
// -PhermodClient=PATH builds from another checkout. -PskipEngine=true skips both, for the
// unit tests, which never load the library (the bindings must have been made once).
val engineDir: File = providers.gradleProperty("hermodClient").map { file(it) }
    .getOrElse(rootProject.file("hermod-client"))
val skipEngine: Boolean = providers.gradleProperty("skipEngine").map { it == "true" }.getOrElse(false)
val engineAbis = mapOf(
    "arm64-v8a" to "aarch64-linux-android",
    // 32-bit ARM, for phones whose Android is 32-bit, some low-cost ones even on 64-bit chips.
    "armeabi-v7a" to "armv7-linux-androideabi",
    "x86_64" to "x86_64-linux-android",
)
val jniLibsDir = layout.projectDirectory.dir("src/main/jniLibs")
val bindingsDir = layout.buildDirectory.dir("generated/uniffi")

// Whether Cargo's own config (CARGO_HOME/config.toml, else ~/.cargo/config.toml) sets [env]
// NAME to "1", as a machine that reuses a prebuilt OpenSSL does.
fun cargoEnvSays(name: String): Boolean {
    val home = System.getenv("CARGO_HOME") ?: (System.getProperty("user.home") + "/.cargo")
    val config = File(home, "config.toml")
    if (!config.isFile) return false
    val line = Regex("""^\s*""" + Regex.escape(name) + """\s*=\s*"1"\s*$""")
    return config.readLines().any { line.matches(it) }
}

val buildEngineTasks = engineAbis.map { (abi, triple) ->
    tasks.register<Exec>("buildEngine-$abi") {
        group = "hermod"
        description = "Builds hermod-mobile for $abi with cargo-ndk."
        enabled = !skipEngine
        workingDir = engineDir
        val ndk = androidComponents.sdkComponents.ndkDirectory.get().asFile.path.replace('\\', '/')
        environment("ANDROID_NDK_HOME", ndk)
        val args = mutableListOf(
            "cargo", "ndk", "-t", abi, "-P", "31", "-o", jniLibsDir.asFile.path,
            "build", "--locked", "-p", "hermod-mobile", "--release",
        )
        if (OperatingSystem.current().isWindows) {
            // On Windows, SQLCipher's OpenSSL is configured by MSYS2's perl and make, whose shell
            // drops the backslashes in the compiler's path that cargo-ndk gives: the same tools
            // are given again with forward slashes. A C compiler cache (sccache) breaks that
            // build too, so it is turned off whenever OpenSSL is built here; with a prebuilt
            // OpenSSL for the target (<TARGET>_OPENSSL_NO_VENDOR and _OPENSSL_DIR) it stays on.
            // MSYS2 (C:/msys64, or MSYS2_ROOT) gives perl and make.
            val prefix = triple.uppercase().replace('-', '_')
            val prebuilt = System.getenv("${prefix}_OPENSSL_NO_VENDOR") == "1" || cargoEnvSays("${prefix}_OPENSSL_NO_VENDOR")
            val msys = File(providers.environmentVariable("MSYS2_ROOT").getOrElse("C:/msys64"), "usr/bin")
            if (!prebuilt && System.getenv("OPENSSL_SRC_PERL") == null && File(msys, "perl.exe").exists()) {
                environment("OPENSSL_SRC_PERL", File(msys, "perl.exe").path.replace('\\', '/'))
                environment("PATH", System.getenv("PATH") + File.pathSeparator + msys.path)
            }
            val bin = "$ndk/toolchains/llvm/prebuilt/windows-x86_64/bin"
            if (!prebuilt) args += listOf("--config", "build.rustc-wrapper=''")
            for ((tool, exe) in listOf("CC" to "clang.exe", "AR" to "llvm-ar.exe", "RANLIB" to "llvm-ranlib.exe")) {
                args += listOf(
                    "--config", "env.${tool}_$triple.value='$bin/$exe'",
                    "--config", "env.${tool}_$triple.force=true",
                )
            }
        }
        commandLine(args)
    }
}

val generateBindings = tasks.register<Exec>("generateEngineBindings") {
    group = "hermod"
    description = "Writes the engine's Kotlin bindings with UniFFI."
    enabled = !skipEngine
    dependsOn(buildEngineTasks)
    workingDir = engineDir
    val library = jniLibsDir.file("arm64-v8a/libhermod_mobile.so").asFile.path
    // The ABI tasks always consult Cargo, including for build-script and
    // toolchain changes. Reuse Kotlin only when its actual inputs match.
    inputs.file(library)
    inputs.files(engineDir.resolve("Cargo.toml"), engineDir.resolve("Cargo.lock"))
    inputs.dir(engineDir.resolve("crates/hermod-bindgen"))
    inputs.file(engineDir.resolve("crates/hermod-mobile/Cargo.toml"))
    inputs.files(fileTree(engineDir.resolve("crates/hermod-mobile")) { include("**/uniffi.toml") })
    outputs.dir(bindingsDir)
    commandLine(
        "cargo", "run", "--locked", "-q", "-p", "hermod-bindgen", "--features", "bindgen", "--bin", "uniffi-bindgen", "--",
        "generate", "--library", library, "--language", "kotlin", "--no-format",
        "--out-dir", bindingsDir.get().asFile.path,
    )
}
tasks.named("preBuild") { dependsOn(generateBindings) }

// rustls-platform-verifier's Kotlin part must be the version its Rust crate was built with, as its
// README sets out: read from the engine's Cargo.lock.
abstract class RustlsVersion : ValueSource<String, RustlsVersion.Params> {
    interface Params : ValueSourceParameters {
        val lockFile: RegularFileProperty
    }

    override fun obtain(): String {
        val name = "rustls-platform-verifier-android"
        val lines = parameters.lockFile.get().asFile.readLines()
        val at = lines.indexOfFirst { it.trim() == "name = \"$name\"" }
        return lines.drop(at + 1).takeIf { at >= 0 }
            ?.firstOrNull { it.trimStart().startsWith("version = ") }
            ?.substringAfter('"')?.substringBefore('"')
            ?: error("$name is not in the engine's Cargo.lock")
    }
}
val rustlsPlatformVerifierVersion = providers.of(RustlsVersion::class.java) {
    parameters.lockFile.set(File(engineDir, "Cargo.lock"))
}
configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.rustls" && requested.name == "rustls-platform-verifier") {
            useVersion(rustlsPlatformVerifierVersion.get())
            because("it must match the rustls-platform-verifier-android crate the engine is built with")
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.adaptive.layout)
    implementation(libs.androidx.adaptive.navigation)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.tink.android)
    implementation(libs.zxing.android.embedded)
    // The headset button, through a media session.
    implementation(libs.androidx.media3.session)
    // Waking by push through the distributor the person installed; no Google push.
    implementation(libs.unifiedpush.connector) {
        // It uses Tink; the app's tink-android serves both, as the connector's docs advise.
        exclude(group = "com.google.crypto.tink", module = "tink")
    }
    // UniFFI's Kotlin bindings call the engine through JNA.
    implementation("${libs.jna.get().module}:${libs.jna.get().version}@aar")
    implementation(libs.rustls.platform.verifier)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
}

// The version name, for CI to name the APK and the release by.
tasks.register("printVersionName") {
    group = "hermod"
    description = "Prints the version name."
    val name = appVersionName
    doLast { println(name) }
}
