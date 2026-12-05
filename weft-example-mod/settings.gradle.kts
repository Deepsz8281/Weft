pluginManagement {
    // Set this read-only URL when consuming a published release or when this directory is copied out of Weft.
    val repository = providers.gradleProperty("weftMavenRepoUrl")
        .orElse(providers.environmentVariable("WEFT_MAVEN_REPO_URL"))
        .map { uri(it) }
        .getOrElse(file("../build/maven").toURI())
    val loopback = repository.scheme == "http" && repository.host in listOf("127.0.0.1", "localhost", "[::1]")
    require((repository.scheme == "file" || repository.scheme == "https" && repository.host != null || loopback)
        && repository.userInfo == null && repository.query == null && repository.fragment == null) {
        "weftMavenRepoUrl must be a credential-free HTTPS or file URL; HTTP is only for loopback tests."
    }
    repositories {
        exclusiveContent {
            forRepository {
                maven {
                    name = "WeftReleases"
                    url = repository
                    isAllowInsecureProtocol = loopback
                }
            }
            filter {
                includeGroup("dev.weft.shuttle") // Plugin marker.
                includeGroup("dev.weft") // Shuttle implementation.
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "weft-example-mod"
