plugins {
    id("football-server.library-conventions")
}

dependencies {
    implementation(libs.com.google.gson)
}

testing {
    suites {
        withType<JvmTestSuite> {
            useJUnitJupiter()
            dependencies {
                implementation(platform(libs.lipinskipawel.football.platform))
                implementation(libs.testing.assertj)
            }
        }
    }
}
