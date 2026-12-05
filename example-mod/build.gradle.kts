plugins { id("dev.weft.shuttle") }

version = "1.0.0"

weft {
    minecraft.set(providers.gradleProperty("minecraftVersion"))
    loader.set(providers.gradleProperty("weftVersion"))
}
