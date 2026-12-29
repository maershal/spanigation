plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
}

android {
    namespace = "io.github.maershal.spanigation"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "io.github.maershal.spanigation"
        minSdk = 26
        targetSdk = 37
        versionCode = 4
        versionName = "0.4.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // Keeps trial data apart from the everyday release build.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    testOptions {
        unitTests.all { test ->
            // Sample packs live outside the module, so Gradle has to track them explicitly.
            val repository = rootDir.parentFile
            test.systemProperty("spanigation.repository", repository.path)
            test.inputs.files(
                fileTree(repository.resolve("content")),
                repository.resolve("docs/madryt-demo.json"),
                repository.resolve("docs/paczka-v1.schema.json"),
                repository.resolve("docs/walencja-01.md"),
            ).withPathSensitivity(PathSensitivity.RELATIVE)
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

/** Puts selected repository files into assets at build time, so no second copy has to be maintained. */
abstract class CopyPacksTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val packs: ConfigurableFileCollection

    /** The folder inside the assets. */
    @get:Input
    abstract val folder: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val files: FileSystemOperations

    @TaskAction
    fun copy() {
        files.sync {
            from(packs)
            into(outputDir.dir(folder))
        }
    }
}

val repositoryDir: File = rootDir.parentFile
// Only packs approved by the owner. APPROVED_LIBRARY names the same files and their exact texts.
val copyBundledPacks = tasks.register<CopyPacksTask>("copyBundledPacks") {
    folder = "packs"
    packs.from(
        fileTree(repositoryDir.resolve("content")) {
            include("talia-startowa-01.json", "miejsca-w-rankingu-1-35.json", "granada-01.json")
            include("czasowniki-25-*.json", "czasowniki-26-35-*.json", "czasowniki-36-105-*.json", "czasowniki-106-400-*.json")
            include("czasowniki-1-400-*.json", "czasowniki-401-430*.json", "czasowniki-431-550.json", "czasowniki-401-550-*.json", "zdania-0*.json", "grammar-quiz-01.json")
            include("objasnienia-form-nieregularnych.json", "rozkazy-nie-dotyczy.json", "przyklady-*.json", "w-zdaniu-01.json")
        },
    )
}
val copySamplePacks = tasks.register<CopyPacksTask>("copySamplePacks") {
    folder = "packs"
    packs.from(
        repositoryDir.resolve("docs/madryt-demo.json"),
        repositoryDir.resolve("content/walencja-01.json"),
        fileTree(repositoryDir.resolve("content")) { include("czasowniki-*.json", "miejsca-w-rankingu-1-35.json", "granada-01.json", "zdania-*.json", "grammar-quiz-01.json", "przyklady-*.json") },
    )
}
// All of them, because a guide that nobody has approved yet is shown as a draft. See APPROVED_GUIDES.
val copyGrammarGuides = tasks.register<CopyPacksTask>("copyGrammarGuides") {
    folder = "grammar"
    packs.from(fileTree(repositoryDir.resolve("content/grammar")) { include("*.json") })
}
// All of them, because an unapproved exercise is shown as a draft. See APPROVED_EXERCISES.
val copyExercises = tasks.register<CopyPacksTask>("copyExercises") {
    folder = "exercises"
    packs.from(fileTree(repositoryDir.resolve("content/exercises")) { include("*.json") })
}
// Texts and pictures of all stories, because an unapproved one is shown as a draft. See APPROVED_STORIES.
val copyStories = tasks.register<CopyPacksTask>("copyStories") {
    folder = "stories"
    packs.from(fileTree(repositoryDir.resolve("content/stories")) { include("*.json", "*.webp") })
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copyBundledPacks, CopyPacksTask::outputDir)
        variant.sources.assets?.addGeneratedSourceDirectory(copyGrammarGuides, CopyPacksTask::outputDir)
        variant.sources.assets?.addGeneratedSourceDirectory(copyExercises, CopyPacksTask::outputDir)
        variant.sources.assets?.addGeneratedSourceDirectory(copyStories, CopyPacksTask::outputDir)
        // Madrid, Valencia and packs that wait for approval are for tests only and must not reach the app.
        variant.androidTest?.sources?.assets?.addGeneratedSourceDirectory(copySamplePacks, CopyPacksTask::outputDir)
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
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.kotlinx.serialization.json)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.json.schema.validator)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
