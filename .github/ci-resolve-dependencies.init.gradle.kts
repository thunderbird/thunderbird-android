// Downloads the external dependencies of every resolvable configuration so CI can cache them.
// Used by the "Build - Common code" job to avoid Maven Central rate limits in PR jobs.
allprojects {
    val project = this
    tasks.register("resolveAllDependencies") {
        notCompatibleWithConfigurationCache("Resolves configurations at execution time")
        doLast {
            var resolved = 0
            var failed = 0
            project.configurations.filter { it.isCanBeResolved }.forEach { configuration ->
                // Only resolve external modules: they are what CI downloads from Maven Central.
                // Project dependencies are built locally, and resolving them without AGP's artifact-type
                // request fails as ambiguous, which would skip the whole configuration.
                val artifacts = configuration.incoming.artifactView {
                    lenient(true)
                    componentFilter { it is org.gradle.api.artifacts.component.ModuleComponentIdentifier }
                }.artifacts
                runCatching { artifacts.artifactFiles.files }
                    .onSuccess {
                        resolved++
                        artifacts.failures.forEach { failure ->
                            logger.info("Failure in ${project.path}:${configuration.name}: ${failure.message}")
                        }
                    }
                    .onFailure {
                        failed++
                        logger.info("Skipped ${project.path}:${configuration.name}: ${it.message}")
                    }
            }
            logger.lifecycle("${project.path}: resolved $resolved configurations, skipped $failed")
        }
    }
}
