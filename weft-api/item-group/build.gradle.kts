dependencies {
    implementation(project(":weft-api:event"))
    implementation(project(":weft-api:loader"))
    implementation(project(":weft-api:registry"))
    add("testRuntimeOnly", project.extensions.getByType<SourceSetContainer>().getByName("client").output)
}
