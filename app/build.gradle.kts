import java.io.FileInputStream
import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.devtools.ksp")
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) load(FileInputStream(f))
}

fun resolveKeystoreFile(): File? {
    val localKey = file("release.keystore")
    if (localKey.exists()) {
        println(">>> [SIGN] Найден локальный ключ: ${localKey.absolutePath}")
        return localKey
    }

    val roots = mutableListOf<File>()
    if (System.getProperty("os.name").lowercase().contains("win")) {
        ('D'..'Z').forEach { roots.add(File("$it:/")) }
    } else {
        listOf("/run/media", "/media", "/mnt").forEach { base ->
            File(base).listFiles()?.forEach { sub ->
                roots.add(sub)
                sub.listFiles()?.let { roots.addAll(it) }
            }
        }
    }

    for (r in searchRoots(roots)) {
        val k = File(r, "release.keystore")
        if (k.exists() && k.canRead()) {
            println(">>> [SIGN] Ключ найден на флешке: ${k.absolutePath}")
            return k
        }
    }

    val cloudUrl = localProps.getProperty("KEYSTORE_URL") ?: System.getenv("KEYSTORE_URL") ?: ""
    if (cloudUrl.startsWith("http")) {
        try {
            val tmp = File(System.getProperty("java.io.tmpdir"), "geargore_cached.keystore")
            if (!tmp.exists() || tmp.length() == 0L) {
                println(">>> [SIGN] Скачиваю ключ из облака...")
                URI(cloudUrl).toURL().openStream().use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
            }
            if (tmp.exists() && tmp.length() > 0L) {
                println(">>> [SIGN] Используется ключ из облака: ${tmp.absolutePath}")
                return tmp
            }
        } catch (e: Exception) {
            println(">>> [SIGN] Не удалось скачать ключ: ${e.message}")
        }
    }

    println(">>> [SIGN] Внимание: release.keystore не найден, используется debug-ключ.")
    return null
}

fun searchRoots(roots: List<File>): List<File> = roots

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

android {
    namespace = "com.example.geargore"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.geargore"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val targetKey = resolveKeystoreFile()
            val pass = localProps.getProperty("KEYSTORE_PASS") ?: System.getenv("KEYSTORE_PASS") ?: "123456"
            if (targetKey != null) {
                storeFile = targetKey
                storePassword = pass
                keyAlias = "geargore-alias"
                keyPassword = pass
            } else {
                val debugCfg = getByName("debug")
                storeFile = debugCfg.storeFile
                storePassword = debugCfg.storePassword
                keyAlias = debugCfg.keyAlias
                keyPassword = debugCfg.keyPassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            optimization {
                enable = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("org.dhatim:fastexcel:0.18.4")

    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.compose.material:material-icons-core")

    val roomVersion = "2.7.0"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    implementation("androidx.datastore:datastore-preferences:1.1.1")

    implementation("io.coil-kt:coil-compose:2.7.0")

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation("androidx.room:room-testing:$roomVersion")
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}