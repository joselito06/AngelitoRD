
// Bloques de anuncios nuevos de AdMob [R-41]: pégalos aquí al crearlos en AdMob → Apps →
// Angelito KLK → Bloques de anuncios (formato "Bonificado"). Mientras estén vacíos, en release
// los videos dicen "No hay videos ahora"; en debug siempre se usan los ID de prueba de Google.
val rewardedNoAdsId = "ca-app-pub-7091067576578095/3135048650" // klk_rewarded_sin_anuncios: ca-app-pub-7091067576578095/XXXXXXXXXX
val rewardedThemeId = "ca-app-pub-7091067576578095/1574554971" // klk_rewarded_tema:         ca-app-pub-7091067576578095/XXXXXXXXXX
// klk_rewarded_organizador [R-47]: un video por cada grupo extra. Vacío = en release no hay video y
// el grupo se crea sin pedirlo (la app nunca se traba por falta de anuncios).
val rewardedOrganizerId = "ca-app-pub-7091067576578095/4593414646" // klk_rewarded_organizador: ca-app-pub-7091067576578095/XXXXXXXXXX

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.googleServices)
    alias(libs.plugins.crashlytics)
    alias(libs.plugins.kotlin.kapt)
    //alias(libs.plugins.google.devtools.ksp)
    alias(libs.plugins.dagger.hilt.services)
}

android {
    namespace = "com.jbncode.angelitord"
    compileSdk =36

    defaultConfig {
        applicationId = "com.jbncode.angelitord"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.1"

        resValue("string", "app_version_name", "\"${versionName}\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            isShrinkResources = false

            //buildConfigField("String", "INTERSTITIAL_AD_ID", "\"ca-app-pub-3940256099942544/1033173712\"")
            //resValue("string", "ad_banner_id", "ca-app-pub-3940256099942544/6300978111")
            //resValue("string", "interstitial_ad_id", "ca-app-pub-3940256099942544/1033173712")
            // ID de prueba de Google: nunca anuncios reales en debug
            resValue("string", "ad_banner_id", "ca-app-pub-3940256099942544/6300978111")
            resValue("string", "interstitial_ad_id", "ca-app-pub-3940256099942544/1033173712")
            resValue("string", "native_ad_id", "ca-app-pub-3940256099942544/2247696110")
            resValue("string", "rewarded_no_ads_id", "ca-app-pub-3940256099942544/5224354917")
            resValue("string", "rewarded_theme_id", "ca-app-pub-3940256099942544/5224354917")
            resValue("string", "rewarded_organizer_id", "ca-app-pub-3940256099942544/5224354917")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            resValue("string", "ad_banner_id", "ca-app-pub-7091067576578095/7680781798")
            resValue("string", "interstitial_ad_id", "ca-app-pub-7091067576578095/6368388484")
            // Sin anuncios de apertura (App Open) [R-41]
            resValue("string", "native_ad_id", "ca-app-pub-7091067576578095/9825908453")
            resValue("string", "rewarded_no_ads_id", rewardedNoAdsId)
            resValue("string", "rewarded_theme_id", rewardedThemeId)
            resValue("string", "rewarded_organizer_id", rewardedOrganizerId)
        }
    }

    flavorDimensions += "environment"
    productFlavors {
        create("dev") {
            dimension = "environment"
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            resValue("string", "app_name", "Angelito KLK (Dev)")

            // Dominio de los enlaces de invitación nuevos [E-03, R-38]: Hosting de dev (.firebaserc).
            // El host viejo sigue en el manifiesto para que abran los enlaces ya compartidos.
            val inviteHost = "dev.angelitoklk.com"
            manifestPlaceholders["inviteHost"] = inviteHost
            manifestPlaceholders["inviteHostOld"] = "angelitord-dev.web.app"
            buildConfigField("String", "INVITE_HOST", "\"$inviteHost\"")
        }
        create("prod") {
            dimension = "environment"
            // Mantiene el applicationId original: com.jbncode.angelitord
            resValue("string", "app_name", "Angelito KLK")

            // En prod no hay enlaces viejos que conservar: un solo host [R-38]
            val inviteHost = "angelitoklk.com"
            manifestPlaceholders["inviteHost"] = inviteHost
            manifestPlaceholders["inviteHostOld"] = inviteHost
            buildConfigField("String", "INVITE_HOST", "\"$inviteHost\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true // BuildConfig.DEBUG para Remote Config [CF-04]
    }

    // Idiomas: values (español), -en, -fr, -pt-rBR, -it; lista en res/xml/locales_config.xml [R-30]
    lint {
        // Ningún texto nuevo sin traducir [R-30]
        error += "MissingTranslation"
    }
}

// Dependencias solo para la combinación sabor + tipo (devDebug): Gradle no crea esta
// configuración solo, hay que declararla. [SD-06]
val devDebugImplementation: Configuration = configurations.create("devDebugImplementation")

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    // Pantalla de inicio con el logo [UI-09]
    implementation(libs.androidx.core.splashscreen)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // Pantallas adaptables: barra abajo / riel y lista + detalle [R-03]
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.adaptive)
    implementation(libs.androidx.adaptive.layout)
    implementation(libs.androidx.adaptive.navigation)

    // Mapa: MapLibre + OpenFreeMap, sin clave ni facturación [R-20]
    implementation(libs.maplibre.android)
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("org.json:json:20251224")

    // WorkManager: revisión periódica de grupos (avisos sin push) [N-01]
    implementation(libs.androidx.work.runtime.ktx)

    // Iniciar sesión con Google [C-11]
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    // Código QR de la invitación [E-04]
    implementation(libs.zxing.core)

    //Navigation
    implementation(libs.navigation.compose)

    //Icons
    implementation(libs.icons.extended)

    //Dagger Hilt
    implementation(libs.dagger.hilt)
    implementation(libs.androidx.compose.foundation)
    //implementation(libs.firebase.config.ktx)
    kapt(libs.dagger.hilt.compiler)
    //ksp(libs.dagger.hilt.compiler)
    implementation(libs.dagger.hilt.compose)

    //Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.config)
    // App Check [SD-06]: Play Integrity en las versiones de Play; en devDebug, el proveedor
    // de depuración (su token se registra en la consola). Ver AppCheckFactory.kt de cada variante.
    implementation(libs.firebase.appcheck.playintegrity)
    devDebugImplementation(libs.firebase.appcheck.debug)


    // AdMob
    implementation(libs.play.services.ads)
    // Consentimiento de anuncios antes de cargarlos [R-40]
    implementation(libs.ump)
    // Premios de los videos y límites de anuncios, solo en el teléfono [R-41]
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.play.services.code.scanner)

    // Custom Tabs: enlaces de tiendas en el navegador [R-29]
    implementation(libs.androidx.browser)
    // Idioma de la app sin reiniciar [R-30]
    implementation(libs.androidx.appcompat)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}