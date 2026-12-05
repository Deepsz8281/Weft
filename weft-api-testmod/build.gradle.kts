plugins { id("dev.weft.shuttle") }

version = "1.0.0"

weft {
    minecraft.set(providers.gradleProperty("minecraftVersion"))
    loader.set(providers.gradleProperty("weftVersion"))
    splitEnvironmentSourceSets()
    datagenOutput.set(layout.projectDirectory.dir("src/generated/resources"))
}

sourceSets.main { resources.srcDir("src/generated/resources") }

dependencies { add("weftMod", project(":weft-api")) }
