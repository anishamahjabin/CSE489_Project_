plugins {
    alias(libs.plugins.android.application)
}

// google-services.json is not committed (see README). Apply the Google Services
// plugin only when the file exists so a clean clone still builds.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
} else {
    logger.warn("app/google-services.json not found: Firebase will not be configured in this build.")
}

// The -P build options become BuildConfig constants, which Kotlin copies into the classes that
// use them. Recompile all Kotlin when one changes (e.g. switching to -Pbackend=local), so an
// incremental build cannot keep the old value.
val buildConfigOptions = listOf("backend", "emulatorHost", "requireVerifiedEmail")
    .associateWith { (project.findProperty(it) as String?).orEmpty() }
tasks.matching { it.name.startsWith("compile") && it.name.endsWith("Kotlin") }.configureEach {
    inputs.property("campusconnect.buildConfigOptions", buildConfigOptions)
}

android {
    namespace = "com.campusconnect.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.campusconnect.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Where the app finds the local Firebase Emulator Suite (debug builds without
        // google-services.json). Default 10.0.2.2 = this computer, seen from the Android
        // emulator. For a real phone on the same Wi-Fi, build with
        //   gradlew assembleDebug -PemulatorHost=<this PC's Wi-Fi IPv4 address>
        val emulatorHost = (project.findProperty("emulatorHost") as String?) ?: "10.0.2.2"
        require(Regex("""[A-Za-z0-9.\-]+""").matches(emulatorHost)) { "emulatorHost must be a host name or IP address" }
        buildConfigField("String", "EMULATOR_HOST", "\"$emulatorHost\"")

        // Data backend: "firebase" (default) or "local" = phone-only mode, everything saved on
        // the device, no PC or internet needed:  gradlew assembleDebug -Pbackend=local
        val backend = (project.findProperty("backend") as String?) ?: "firebase"
        require(backend == "firebase" || backend == "local") { "backend must be firebase or local" }
        buildConfigField("String", "BACKEND", "\"$backend\"")

        // REQUIRE_VERIFIED_EMAIL_TO_POST: when true, students must verify their email before
        // posting in Lost & Found or the Marketplace. Off by default (sign-up has no verification
        // step):  gradlew assembleDebug -PrequireVerifiedEmail=true
        val requireVerifiedEmail = (project.findProperty("requireVerifiedEmail") as String?)?.toBooleanStrict() ?: false
        buildConfigField("boolean", "REQUIRE_VERIFIED_EMAIL_TO_POST", requireVerifiedEmail.toString())
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

kotlin {
    // Compile with the installed JDK (17+), emit Java 17 bytecode.
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.viewpager2)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.facebook.shimmer)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
