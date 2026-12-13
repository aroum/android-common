plugins {
    `java-library`
}

group = "io.github.aroum"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.jar {
    from("LICENSE") { into("META-INF") }
}
