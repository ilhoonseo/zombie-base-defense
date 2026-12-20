plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.zombiebase.game"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.zombiebase.game"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    sourceSets {
        getByName("main") {
            assets.srcDirs("assets")
            // Native .so files extracted from the libGDX natives jars
            // by the extractNativeLibraries task below.
            jniLibs.srcDirs("libs")
        }
    }
}

// libGDX ships its native libraries as plain jars containing .so files.
// AGP does not package .so files from jar dependencies into the APK, so
// they must be extracted into libs/<abi>/ (see extractNativeLibraries).
// Without this the app crashes immediately on launch with
// UnsatisfiedLinkError.
val natives by configurations.creating

dependencies {
    implementation(project(":core"))
    implementation("com.badlogicgames.gdx:gdx:1.12.1")
    implementation("com.badlogicgames.gdx:gdx-backend-android:1.12.1")
    natives("com.badlogicgames.gdx:gdx-platform:1.12.1:natives-armeabi-v7a")
    natives("com.badlogicgames.gdx:gdx-platform:1.12.1:natives-arm64-v8a")
    natives("com.badlogicgames.gdx:gdx-platform:1.12.1:natives-x86")
    natives("com.badlogicgames.gdx:gdx-platform:1.12.1:natives-x86_64")
}

val extractNativeLibraries by tasks.registering {
    doFirst {
        val abiByJarSuffix = mapOf(
            "natives-armeabi-v7a.jar" to "armeabi-v7a",
            "natives-arm64-v8a.jar" to "arm64-v8a",
            "natives-x86_64.jar" to "x86_64",
            "natives-x86.jar" to "x86"
        )
        configurations.getByName("natives").files.forEach { jar ->
            val abi = abiByJarSuffix.entries
                .firstOrNull { jar.name.endsWith(it.key) }?.value
            if (abi != null) {
                val outputDir = layout.projectDirectory.dir("libs/$abi").asFile
                outputDir.mkdirs()
                copy {
                    from(zipTree(jar))
                    into(outputDir)
                    include("*.so")
                }
            }
        }
    }
}

tasks.matching { it.name.contains("merge") && it.name.contains("JniLibFolders") }
    .configureEach {
        dependsOn(extractNativeLibraries)
    }
