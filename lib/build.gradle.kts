import java.text.SimpleDateFormat
import java.util.*

plugins {
  id("groovy")
  id("java-library")
  id("maven-publish")
  id("signing")
  id("io.github.ben-manes.versions")
  id("org.sonatype.gradle.plugins.scan")
  id("io.freefair.maven-central.validate-poms")
}

java {
  toolchain {
    languageVersion.set(JavaLanguageVersion.of(17))
  }
}

dependencies {
  constraints {
    listOf(libs.bundles.kotlin).forEach {
      implementation(it) {
        version {
          strictly(libs.versions.kotlinVersionrange.get())
          prefer(libs.versions.kotlin.get())
        }
      }
    }
    listOf(libs.bundles.okio).forEach {
      implementation(it) {
        version {
          strictly(libs.versions.okioVersionrange.get())
          prefer(libs.versions.okio.get())
        }
      }
    }
    // The upper bound excludes the old date-style releases (e.g. 2026-03-13T20-13-00),
    // which Gradle and Maven would otherwise rank above the 2.0.x releases.
    implementation("de.gesellix:docker-filesocket") {
      version {
        strictly("[2.0.0-202606131111,3)")
      }
    }
    implementation("de.gesellix:docker-remote-api-client") {
      version {
        strictly("[2.0.0-202606131218,3)")
      }
    }
    implementation("de.gesellix:docker-remote-api-model-1-52") {
      version {
        strictly("[2.0.0-202606131148,3)")
      }
    }
    listOf(
      "org.bouncycastle:bcpkix-jdk18on",
      "org.bouncycastle:bcprov-jdk18on",
      "org.bouncycastle:bcutil-jdk18on",
    ).forEach {
      implementation(it) {
        version {
          strictly("[1.84,)")
        }
      }
    }
  }
  implementation("de.gesellix:docker-remote-api-client:2.0.202612062312")
  implementation("de.gesellix:docker-remote-api-model-1-52:2.0.202612062145")

  implementation("org.slf4j:slf4j-api:${libs.versions.slf4jVersionrange.get()}!!${libs.versions.slf4j.get()}")
  testImplementation("ch.qos.logback:logback-classic:${libs.versions.logbackVersionrange.get()}!!${libs.versions.logback.get()}")

  testImplementation("org.spockframework:spock-core:2.5-groovy-4.0")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks {
  withType<JavaCompile> {
    options.encoding = "UTF-8"
  }
  withType<Test> {
    useJUnitPlatform()
  }
}

val javadocJar by tasks.registering(Jar::class) {
  dependsOn("classes")
  archiveClassifier.set("javadoc")
  from(tasks.javadoc)
}

val sourcesJar by tasks.registering(Jar::class) {
  dependsOn("classes")
  archiveClassifier.set("sources")
  from(sourceSets.main.get().allSource)
}

artifacts {
  add("archives", sourcesJar.get())
  add("archives", javadocJar.get())
}

fun findProperty(s: String) = project.findProperty(s) as String?

val isSnapshot = project.version == "unspecified"
val artifactVersion = if (!isSnapshot) project.version as String else SimpleDateFormat("yyyy-MM-dd\'T\'HH-mm-ss").format(Date())!!
val publicationName = "dockerRegistry"
publishing {
  repositories {
    maven {
      name = "GitHubPackages"
      url = uri("https://maven.pkg.github.com/${property("github.package-registry.owner")}/${property("github.package-registry.repository")}")
      credentials {
        username = System.getenv("GITHUB_ACTOR") ?: findProperty("github.package-registry.username")
        password = System.getenv("GITHUB_TOKEN") ?: findProperty("github.package-registry.password")
      }
    }
  }
  publications {
    register(publicationName, MavenPublication::class) {
      pom {
        name.set("docker-registry")
        description.set("Docker Registry/Distribution abstraction")
        url.set("https://github.com/docker-client/docker-registry")
        licenses {
          license {
            name.set("MIT")
            url.set("https://opensource.org/licenses/MIT")
          }
        }
        developers {
          developer {
            id.set("gesellix")
            name.set("Tobias Gesellchen")
            email.set("tobias@gesellix.de")
          }
        }
        scm {
          connection.set("scm:git:github.com/docker-client/docker-registry.git")
          developerConnection.set("scm:git:ssh://github.com/docker-client/docker-registry.git")
          url.set("https://github.com/docker-client/docker-registry")
        }
      }
      artifactId = "docker-registry"
      version = artifactVersion
      from(components["java"])
      artifact(sourcesJar.get())
      artifact(javadocJar.get())
    }
  }
}

signing {
  // snapshots are published without a signature
  isRequired = !isSnapshot
  val signingKey: String? by project
  val signingPassword: String? by project
  useInMemoryPgpKeys(signingKey, signingPassword)
  sign(publishing.publications[publicationName])
}
