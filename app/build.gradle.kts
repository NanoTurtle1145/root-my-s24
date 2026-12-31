plugins {
    alias(libs.plugins.agp.app)
    // Kotlin itself comes from AGP 9's built-in support — applying
    // org.jetbrains.kotlin.android is an error since AGP 9.0. Its *version* is taken from
    // the Kotlin plugin on the buildscript classpath, which the root build pins to the
    // catalog's version (declared there with `apply false`). That matters here: Coil 3.5
    // ships class metadata an older compiler refuses to read.
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktfmt)
}

ktfmt { kotlinLangStyle() }

kotlin {
    compilerOptions {
        // Material 3 Expressive has not landed in a stable material3 release; the
        // expressive surface is gated behind these annotations even in 1.5.0-alpha25.
        // Opting in once here beats sprinkling @OptIn through every screen.
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.animation.ExperimentalSharedTransitionApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
        )
    }
}

// The daemon compiles this module's signing certificate into SignInfo.kt and verifies
// the manager.apk it serves against it at runtime, so :manager must be signed with the
// same key as the rest of the module or InstallerVerifier rejects it.
//
// This is what org.lsposed.lsplugin.apksign did, written out: the same four Gradle properties, a
// store file resolved against the root project, the same signing config on every build type, and
// the same fall back to the debug key when there is no keystore -- which is every build that is
// not CI's, since the workflow appends these properties to gradle.properties itself. The plugin
// read them through Project.getProperties, deprecated in Gradle 9 and gone in Gradle 10, and 1.4
// is its last release, so the deprecation warning it printed four times per build had no version
// to upgrade to.
val keystore = providers.gradleProperty("androidStoreFile").map { rootProject.file(it) }.orNull
val signed = keystore?.exists() == true

if (!signed) {
    // `info` rather than a print: a local build has no keystore by design and says so on every
    // single run, which is noise in the one place a real warning has to be noticed.
    logger.info(
        "No keystore at ${keystore?.absolutePath ?: "androidStoreFile"}; signing with debug"
    )
}

val defaultManagerPackageName = rootProject.extra["defaultManagerPackageName"] as String
val injectedPackageName = rootProject.extra["injectedPackageName"] as String
@Suppress("UNCHECKED_CAST")
val versionHashProvider = rootProject.extra["versionHashProvider"] as Provider<String>

android {
    namespace = "cn.nanoturtle.rootmys9280.manager"

    // DirtyFrag 引擎的 native 部分（netlink xfrm / splice / HMAC）。
    // 这些能力没有公开的 Java API：SA 的 SPI、alg_trunc_len、UDP 封装端口
    // 在 IpSecManager 里全被托管，而 splice(2)/vmsplice(2) 只能从 native 调。
    ndkVersion = "29.0.14206865"

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
        // SamTimer 引擎的 Shizuku UserService 需要 AIDL（IRootService/IRootCallback）
        aidl = true
    }

    // —— 按机型系列拆包（separate 版本）——
    //
    // 单包约 50MB，其中 58.7MB 是 KSU 驱动、5.7MB 是 cve 载荷，而任一台设备只用得到
    // 其中一个驱动 + 若干载荷。按 RootViewModel.Series 的 6 个系列各出一个包：
    //   all  全量（= 原完整包，无版本后缀，作为更新通道的回退/旧设备入口）
    //   s24 / s25 / s23 / s26 / fold / w  只装该系列的载荷与驱动
    // 资产由 tools/split_assets.py 分发到 src/<flavor>/assets/，main 只留全系列共用的
    // 文件（root helper / 许可证）。versionCode 与 applicationId 全系列一致、签名相同，
    // 因此不同系列的包可以互相覆盖安装。
    flavorDimensions += "series"
    productFlavors {
        create("all") {
            dimension = "series"
            buildConfigField("String", "SERIES", "\"ALL\"")
        }
        create("s24") {
            dimension = "series"
            versionNameSuffix = "-s24"
            buildConfigField("String", "SERIES", "\"S24\"")
        }
        create("s25") {
            dimension = "series"
            versionNameSuffix = "-s25"
            buildConfigField("String", "SERIES", "\"S25\"")
        }
        create("s23") {
            dimension = "series"
            versionNameSuffix = "-s23"
            buildConfigField("String", "SERIES", "\"S23\"")
        }
        create("s26") {
            dimension = "series"
            versionNameSuffix = "-s26"
            buildConfigField("String", "SERIES", "\"S26\"")
        }
        create("fold") {
            dimension = "series"
            versionNameSuffix = "-fold"
            buildConfigField("String", "SERIES", "\"FOLD\"")
        }
        create("w") {
            dimension = "series"
            versionNameSuffix = "-w"
            buildConfigField("String", "SERIES", "\"W\"")
        }
        // 测试通道：全量载荷 + 默认打开「未经测试的载荷」开关，给愿意帮忙验证的测试者。
        // 官方系列包只装该系列**已实测**的载荷，未实测的都在这里。
        create("exp") {
            dimension = "series"
            versionNameSuffix = "-exp"
            buildConfigField("String", "SERIES", "\"EXP\"")
        }
        // 一对一适配渠道（channel=gamma，不是公开 alpha/beta）：
        // 只装被适配的那一个载荷，直接发给特定用户验证。
        create("gamma") {
            dimension = "series"
            buildConfigField("String", "SERIES", "\"GAMMA\"")
        }
    }

    // 每个 flavor 实际打包了哪些固件条目（由 tools/split_assets.py 生成），
    // 运行时据此过滤固件列表，保证"列表里有的，包里一定有对应载荷"。
    val packagedEntriesByFlavor: Map<String, List<String>> = run {
        val f = file("series_entries.json")
        if (!f.exists()) {
            emptyMap()
        } else {
            @Suppress("UNCHECKED_CAST")
            val root = groovy.json.JsonSlurper().parse(f) as Map<String, Any?>
            @Suppress("UNCHECKED_CAST")
            (root["flavors"] as? Map<String, List<String>>) ?: emptyMap()
        }
    }
    productFlavors.all {
        val names = packagedEntriesByFlavor[name] ?: emptyList()
        buildConfigField("String", "PACKAGED_ENTRIES", "\"${names.joinToString(",")}\"")
    }

    defaultConfig {
        applicationId = "cn.nanoturtle.rootmys9280"
        // Which build this manager is: the repository on CI, the machine when built locally from
        // a modified tree, and the short commit either way. See GitCommitHashValueSource.
        // The version code is `git rev-list --count origin/master`, so a branch build and the
        // official build of the same depth are indistinguishable by number — and the manager and
        // the daemon are flashed separately, so they can be different builds of the same number.
        // This is what tells them apart, and the status page shows both.
        buildConfigField("String", "VERSION_HASH", """"${versionHashProvider.get()}"""")
        buildConfigField("String", "MANAGER_PACKAGE_NAME", "\"$defaultManagerPackageName\"")
        buildConfigField("String", "INJECTED_PACKAGE_NAME", "\"$injectedPackageName\"")

        // The languages this module is actually translated into, listed from the resource folders
        // that carry our own strings.xml. AssetManager.getLocales() cannot answer this: it reports
        // every locale any dependency ships a resource for — AndroidX alone drags in dozens — plus
        // the pseudo-locales, so a picker built from it offers languages the app has never seen.
        //
        // English is added by hand because it is not in a `values-xx` folder to be found: it lives
        // in `values/`, the base the others fall back to. Scanning alone therefore listed every
        // language the app has *except* the one it is written in — and a picker without English is
        // one that someone who switched to Polish to see how it looked cannot use to switch back.
        val translations =
            (listOf("en") +
                    file("src/main/res")
                        .listFiles()
                        .orEmpty()
                        .filter { it.isDirectory && it.name.startsWith("values-") }
                        .filter { File(it, "strings.xml").exists() }
                        .map { it.name.removePrefix("values-").replace("-r", "-") })
                .sorted()
        buildConfigField("String", "TRANSLATIONS", "\"${translations.joinToString(",")}\"")
    }

    // ic_launcher.xml references @drawable/ic_statue_monochrome, which lives in the
    // daemon's resources. Any name collision between the two resource sets becomes a
    // build error, so keep additions on the daemon side namespaced.
    packaging {
        resources {
            excludes += "META-INF/**"
            // Java resources only, so it is inert against the Android artifact, which ships its
            // public suffix list under assets/. Pinning the JVM variant would move that list back
            // to okhttp3/internal/publicsuffix/ and this line would then delete it.
            excludes += "okhttp3/**"
            excludes += "kotlin/**"
            excludes += "**.properties"
            excludes += "**.bin"
        }
    }

    dependenciesInfo.includeInApk = false

    if (signed) {
        signingConfigs.create("apksign") {
            storeFile = keystore
            storePassword = providers.gradleProperty("androidStorePassword").orNull
            keyAlias = providers.gradleProperty("androidKeyAlias").orNull
            keyPassword = providers.gradleProperty("androidKeyPassword").orNull
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles("proguard-rules.pro")
        }
        // Every build type, not just release: the daemon reads this config back off whichever
        // variant it is building to embed the certificate, so debug has to carry one too.
        configureEach {
            signingConfig = signingConfigs.getByName(if (signed) "apksign" else "debug")
        }
    }
}

dependencies {
    implementation(projects.services.managerService)
    implementation(projects.managerUi)

    implementation(libs.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.dnsoverhttps)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)

    // The Compose BOM aligns every androidx.compose.* artifact; none of them is
    // pinned individually in the version catalog.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    // 无线调试 TLS 配对（自签名证书、SPAKE2 native 库）
    implementation(libs.bouncycastle.bcpkix)
    implementation(libs.bouncycastle.bcprov)

    // 解除 hidden API 限制（Conscrypt.exportKeyingMaterial），与 Shizuku 相同做法
    implementation(libs.hiddenapibypass)

    // Tooling dependencies, debug builds only, for UI previews.
    debugImplementation(libs.androidx.compose.ui.tooling)

    // MochiUI (production UI)
    implementation(libs.mochi.compose)
    implementation(libs.mochi.icons)
    implementation(libs.mochi.ios)
    implementation(libs.mochi.material3)
    implementation(libs.mochi.navigation3)
}
