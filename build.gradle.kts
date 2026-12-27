plugins {
    application
}

group = "ru.vsu.cosmeticsshop"
version = "1.0-SNAPSHOT"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

application {
    mainClass.set("ru.vsu.cosmeticsshop.Main")
}

tasks.named<JavaExec>("run") {
    standardInput = System.`in`
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.apache.tomcat.embed:tomcat-embed-core:10.1.63")
    runtimeOnly("org.postgresql:postgresql:42.7.15") {
        isTransitive = false
    }
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform {
        excludeTags("postgresql")
    }
}

tasks.register<Test>("integrationTest") {
    group = "verification"
    description = "Runs tests against the dedicated PostgreSQL test database."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform {
        includeTags("postgresql")
    }
    shouldRunAfter(tasks.test)
    outputs.upToDateWhen { false }
}
