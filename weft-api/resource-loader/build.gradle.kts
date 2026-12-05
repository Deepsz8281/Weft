dependencies {
    implementation(project(":weft-api:event"))
    // Fabric's public contracts are embedded in the loader JAR, not compiled from loader sources.
    compileOnly(project(":weft-loader")) {
        attributes { attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR)) }
    }
}
