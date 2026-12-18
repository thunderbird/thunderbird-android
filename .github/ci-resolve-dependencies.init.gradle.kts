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

            // KSP and Spotless resolve their tools at execution time, outside any configuration, so trigger that
            // through their internals. The plugin classes aren't visible here, hence the reflection by name.
            // Fails instead of skipping so a plugin update that changes these internals doesn't go unnoticed.
            project.tasksOfType("com.google.devtools.ksp", "ksp", "com.google.devtools.ksp.gradle.KspAATask")
                .forEach { task ->
                    task.resolveViaInternal("getKspClasspath") { (it as FileCollection).files }
                }
            project.tasksOfType("com.diffplug.spotless", "spotless", "com.diffplug.gradle.spotless.SpotlessTask")
                .forEach { task ->
                    // Serializing the steps makes Spotless provision the formatter artifacts.
                    task.resolveViaInternal("getStepsInternalEquality") { steps ->
                        java.io.ObjectOutputStream(java.io.OutputStream.nullOutputStream())
                            .use { it.writeObject(steps) }
                    }
                }
        }
    }
}

fun Project.tasksOfType(pluginId: String, namePrefix: String, className: String): List<Task> {
    if (!pluginManager.hasPlugin(pluginId)) return emptyList()
    return tasks.names.filter { it.startsWith(namePrefix) }
        .map { tasks.named(it).get() }
        .filter { task -> generateSequence<Class<*>>(task.javaClass) { it.superclass }.any { it.name == className } }
        .ifEmpty {
            throw pluginInternalsChanged("$path applies $pluginId but has no $namePrefix* task of type $className")
        }
}

fun Task.resolveViaInternal(methodName: String, resolve: (Any?) -> Unit) {
    val method = javaClass.methods.firstOrNull { it.name == methodName && it.parameterCount == 0 }
        ?: throw pluginInternalsChanged("$path (${javaClass.name}) has no $methodName() method")
    runCatching { resolve(method.invoke(this)) }.onFailure {
        val cause = (it as? java.lang.reflect.InvocationTargetException)?.targetException ?: it
        throw pluginInternalsChanged("$path: resolving dependencies via $methodName() failed: $cause", cause)
    }
}

fun pluginInternalsChanged(problem: String, cause: Throwable? = null) = GradleException(
    "$problem. The KSP or Spotless plugin internals this script relies on have likely changed; " +
        "update .github/ci-resolve-dependencies.init.gradle.kts to match.",
    cause,
)
