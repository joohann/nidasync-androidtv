import groovy.json.JsonSlurper

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Name, version and everything else come from config.json, so a rename or a version bump stays a change in one file.
@Suppress("UNCHECKED_CAST")
fun readJson(path: String) = JsonSlurper().parse(rootProject.file(path)) as Map<String, Any?>
val tv = readJson("config.json")
val shared = tv
@Suppress("UNCHECKED_CAST") val standalone = tv["standalone"] as Map<String, Any?>
@Suppress("UNCHECKED_CAST") val ha = tv["homeAssistant"] as Map<String, Any?>
@Suppress("UNCHECKED_CAST") val display = tv["display"] as Map<String, Any?>
@Suppress("UNCHECKED_CAST") val alerts = tv["alerts"] as Map<String, Any?>
val appVersion = shared["version"] as String
val appVersionCode = appVersion.split(".").map { it.toInt() }.let { (a, b, c) -> a * 10000 + b * 100 + c }

// Strings/<lang>.json (flat keys, EN is the source) -> generated res/values[-lang]/strings.xml.
// Empty or missing values are left out, so Android falls back to EN.
val generatedRes = layout.buildDirectory.dir("generated/strings-res")
val generateStrings by tasks.registering {
    val stringsDir = rootProject.file("Strings")
    inputs.dir(stringsDir)
    outputs.dir(generatedRes)
    doLast {
        val out = generatedRes.get().asFile
        out.deleteRecursively()
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("'", "\\'").replace("\"", "\\\"").replace("\n", "\\n")
            // A literal percent sign ("Vasten · 82%") must not start a format conversion.
            .replace("%", "%%")
            .replace(Regex("\\{(\\d+)\\}")) { "%${it.groupValues[1].toInt() + 1}\$s" }
        stringsDir.listFiles { f -> f.extension == "json" }!!.sorted().forEach { file ->
            val lang = file.nameWithoutExtension
            @Suppress("UNCHECKED_CAST")
            val map = JsonSlurper().parse(file) as Map<String, String>
            // Android qualifiers: Indonesian is still "in", scripts use the BCP 47 form.
            val qualifier = when {
                lang == "en" -> ""
                lang == "id" -> "-in"
                '-' in lang -> "-b+" + lang.replace('-', '+')
                else -> "-$lang"
            }
            val dir = File(out, "values$qualifier").apply { mkdirs() }
            val body = map.toSortedMap().filterValues { it.isNotEmpty() }.entries.joinToString("\n") { (k, v) ->
                "    <string name=\"${k.replace('.', '_')}\" formatted=\"false\">${esc(v)}</string>"
            }
            File(dir, "strings.xml").writeText("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n$body\n</resources>\n")
        }
    }
}

android {
    namespace = "nl.majikan.nidaconnect.tv"
    compileSdk = 36

    defaultConfig {
        applicationId = tv["applicationId"] as String
        minSdk = (tv["minSdk"] as Number).toInt()
        targetSdk = 36
        versionName = appVersion
        versionCode = appVersionCode
        resValue("string", "app_name", shared["displayName"] as String)
        // The end of the name that is written raised (nidā^sync), on screen and on the phone pages.
        buildConfigField("String", "DISPLAY_NAME", "\"${shared["displayName"]}\"")
        buildConfigField("String", "DISPLAY_NAME_SUPERSCRIPT", "\"${shared["displayNameSuperscript"] ?: ""}\"")
        buildConfigField("String", "ALADHAN_URL", "\"${standalone["aladhanUrl"]}\"")
        buildConfigField("String", "PLACE_SEARCH_URL", "\"${standalone["placeSearchUrl"]}\"")
        buildConfigField("int", "DEFAULT_METHOD", "${standalone["defaultMethod"]}")
        buildConfigField("int", "FIRST_PRE_ADHAN_MINUTES", "${standalone["firstPreAdhanMinutes"]}")
        buildConfigField("int", "SECOND_PRE_ADHAN_MINUTES", "${standalone["secondPreAdhanMinutes"]}")
        buildConfigField("int", "PRAYER_LABEL_MINUTES", "${display["prayerLabelMinutes"]}")
        buildConfigField("int", "DAYLIGHT_AFTER_FAJR_MINUTES", "${display["daylightAfterFajrMinutes"]}")
        buildConfigField("boolean", "ALERTS_ENABLED_BY_DEFAULT", "${alerts["enabledByDefault"]}")
        buildConfigField("boolean", "ALERTS_PAUSE_PLAYBACK_BY_DEFAULT", "${alerts["pausePlaybackByDefault"]}")
        buildConfigField("int", "ALERT_ADHAN_SECONDS", "${alerts["adhanCardSeconds"]}")
        buildConfigField("int", "ALERT_DISPLAY_SECONDS", "${alerts["displaySeconds"]}")
        buildConfigField("int", "ALERT_LATE_TOLERANCE_SECONDS", "${alerts["lateToleranceSeconds"]}")
        buildConfigField("int", "PHOTO_UPLOAD_PORT", "${display["photoUploadPort"]}")
        buildConfigField("String", "BACKGROUND_LIBRARY_URL", "\"${display["backgroundLibraryUrl"]}\"")
        val sound = tv["sound"] as Map<*, *>
        buildConfigField("String", "SOUND_LIBRARY_URL", "\"${sound["libraryUrl"]}\"")
        buildConfigField("boolean", "SOUND_PLAY_BY_DEFAULT", "${sound["playByDefault"]}")
        buildConfigField("String", "SOUND_ADHAN", "\"${sound["adhan"]}\"")
        buildConfigField("String", "SOUND_FAJR_ADHAN", "\"${sound["fajrAdhan"]}\"")
        buildConfigField("String", "SOUND_JINGLE", "\"${sound["jingle"]}\"")
        buildConfigField("int", "SOUND_VOLUME", "${sound["volume"]}")
        val live = tv["liveRecitation"] as Map<*, *>
        buildConfigField("String", "LIVE_RADIOS_URL", "\"${live["radiosUrl"]}\"")
        buildConfigField("String", "LIVE_TV_URL", "\"${live["liveTvUrl"]}\"")
        buildConfigField("int", "LIVE_MAKKAH_CHANNEL", "${live["makkahChannel"]}")
        buildConfigField("int", "LIVE_MADINAH_CHANNEL", "${live["madinahChannel"]}")
        buildConfigField("int", "LIVE_VOLUME", "${live["volume"]}")
        // The reciters chosen until the viewer chooses: the last part of each radio's address.
        @Suppress("UNCHECKED_CAST")
        val defaultRadios = (live["defaultRadios"] as List<String>).joinToString(",")
        buildConfigField("String", "LIVE_DEFAULT_RADIOS", "\"$defaultRadios\"")
        buildConfigField("String", "DONATE_URL", "\"${(shared["support"] as Map<*, *>)["donateUrl"]}\"")
        buildConfigField("String", "CONTACT_URL", "\"${(shared["support"] as Map<*, *>)["contactUrl"]}\"")
        buildConfigField("String", "HA_DOMAIN", "\"${ha["integrationDomain"]}\"")
        buildConfigField("int", "HA_LOGIN_PORT", "${ha["loginPort"]}")
        // The Home Assistant helper with the minutes before imsak that HA wakes the TVs (Wake-on-LAN); 0 is off.
        buildConfigField("String", "HA_TV_WAKE_ENTITY", "\"${ha["tvWakeEntity"]}\"")
        buildConfigField("long", "HA_RECONNECT_SECONDS", "${ha["reconnectSeconds"]}L")
        buildConfigField("long", "HA_MAX_RECONNECT_SECONDS", "${ha["maxReconnectSeconds"]}L")
    }

    sourceSets["main"].res.srcDir(generatedRes)

    // Release signing comes from the environment (the GitHub release workflow, or a local build):
    // RELEASE_KEYSTORE (path), RELEASE_KEYSTORE_PASSWORD, RELEASE_KEY_ALIAS and RELEASE_KEY_PASSWORD.
    // Without them the release build is left unsigned.
    val releaseKeystore = System.getenv("RELEASE_KEYSTORE")?.takeIf { it.isNotBlank() }
    if (releaseKeystore != null) {
        signingConfigs.create("release") {
            storeFile = file(releaseKeystore)
            storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("RELEASE_KEY_ALIAS")
            keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            if (releaseKeystore != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

tasks.named("preBuild") { dependsOn(generateStrings) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.00")
    implementation(composeBom)
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Live recitation: HLS (Makkah, Madinah) and Icecast radio streams, sound only.
    implementation("androidx.media3:media3-exoplayer:1.6.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.6.1")
    // QR code for signing in on the phone.
    implementation("com.google.zxing:core:3.5.3")

    testImplementation("junit:junit:4.13.2")
    // Android's org.json is a stub in local unit tests; this is the real one.
    testImplementation("org.json:json:20250517")
}
