plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.vitalband"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.vitalband"
        minSdk = 24
        targetSdk = 37

        versionCode = 1
        versionName = "1.0"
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    // CRÍTICO PARA TARGET SDK 37: Evita errores de duplicación de archivos en librerías de red
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    // SDK de Firebase para Realtime Database (Módulo Móvil 9 - Gráficas en tiempo real)
    implementation(platform("com.google.firebase:firebase-bom:33.1.1")) // Sincronizado
    implementation("com.google.firebase:firebase-database-ktx")
    implementation("com.google.firebase:firebase-analytics")

    // Dependencias para Corrutinas (para no trabar la interfaz gráfica)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Conexión Web (Módulo Web 1): OkHttp para comunicarse con tu PHP en InfinityFree
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    // [LÍNEA NUEVA] Serializador GSON para convertir tus objetos Kotlin a JSON automáticamente
    // implementation("com.google.gson:gson:2.10.1")
    implementation("com.google.android.material:material:1.12.0")

    // Graficas
    implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")
    implementation("com.google.android.gms:play-services-location:21.2.0")


}