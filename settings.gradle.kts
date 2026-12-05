pluginManagement {
    includeBuild("shuttle")
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

rootProject.name = "weft"
include("weft-bootstrap", "weft-api", "weft-loader", "example-mod", "weft-api-testmod")
listOf("event", "loader", "lifecycle", "registry", "resource-loader", "item-group", "command",
    "networking", "interaction", "client", "player", "loot", "config", "datagen").forEach { include("weft-api:$it") }

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://maven.fabricmc.net/") {
            content {
                includeModule("net.fabricmc", "sponge-mixin")
                includeModule("net.fabricmc", "fabric-loader")
            }
        }
    }
}
