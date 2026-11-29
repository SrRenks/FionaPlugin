plugins {
    java
}

val paperApi = providers.gradleProperty("paperApi")
    .orElse("26.1.2.build.74-stable")
    .get()
extra["paperApi"] = paperApi

allprojects {
    group = "com.fiona"
    version = "0.1.0"

    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

subprojects {
    apply(plugin = "java")

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release = 25
    }

    tasks.withType<Test>().configureEach {
        failOnNoDiscoveredTests = false
    }

    dependencies {
        add("testImplementation", "io.papermc.paper:paper-api:$paperApi")
        if (name != "api") add("testImplementation", project(":api"))
    }

    afterEvaluate {
        val testSources = fileTree("src/test/java") { include("**/*Test.java") }
        val execTasks = testSources.files.map { file ->
            tasks.register<JavaExec>("run${file.nameWithoutExtension}") {
                dependsOn(tasks.named("testClasses"))
                classpath = sourceSets["test"].runtimeClasspath
                mainClass.set(file.nameWithoutExtension)
            }
        }
        tasks.named("check") { dependsOn(execTasks) }
    }
}
