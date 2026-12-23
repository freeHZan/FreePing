pluginManagement { repositories {
    maven { url = uri("http://127.0.0.1:18083/google"); isAllowInsecureProtocol = true }
    maven { url = uri("http://127.0.0.1:18083/tencent"); isAllowInsecureProtocol = true }
        maven { url = uri("http://127.0.0.1:18083/central"); isAllowInsecureProtocol = true }
    maven { url = uri("http://127.0.0.1:18083/plugins"); isAllowInsecureProtocol = true }
} }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("http://127.0.0.1:18083/google"); isAllowInsecureProtocol = true }
        maven { url = uri("http://127.0.0.1:18083/tencent"); isAllowInsecureProtocol = true }
        maven { url = uri("http://127.0.0.1:18083/central"); isAllowInsecureProtocol = true }
    }
}
rootProject.name = "ReedSpeedCompose"
include(":app")
