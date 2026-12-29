plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

application {
    mainClass.set("com.evglukhov.twobrotherschess.server.ApplicationKt")
}

dependencies {
    implementation(libs.ktor.server.netty)
    runtimeOnly(libs.slf4j.simple)
}
