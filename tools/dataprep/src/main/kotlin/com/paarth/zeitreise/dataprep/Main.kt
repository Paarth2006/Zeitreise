package com.paarth.zeitreise.dataprep

import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.absolute
import kotlin.system.exitProcess

/** The names that pick a generator on the command line. */
private const val GENERATOR_COUNTRIES = "countries"
private const val GENERATOR_STATES = "states"
private const val GENERATOR_LANDMARKS = "landmarks"
private const val GENERATOR_COUNTRY_FACTS = "facts"

/** Every generator, by the name that runs it. */
private val GENERATORS = mapOf(
    GENERATOR_COUNTRIES to ::generateCountries,
    GENERATOR_STATES to ::generateStates,
    GENERATOR_LANDMARKS to ::generateLandmarks,
    GENERATOR_COUNTRY_FACTS to ::generateCountryFacts,
)

/** Entry point of the data preparation tool. */
fun main(args: Array<String>) {
    val requested = args.toList().ifEmpty { GENERATORS.keys.toList() }
    val unknown = requested - GENERATORS.keys
    if (unknown.isNotEmpty()) {
        println("Unknown generator(s): ${unknown.joinToString()}. Available: ${GENERATORS.keys.joinToString()}")
        exitProcess(1)
    }
    val resources = composeResourcesDirectory()
    requested.forEach { name ->
        println("Running the '$name' generator")
        GENERATORS.getValue(name).invoke(resources)
    }
}

/** Locates `shared/src/commonMain/composeResources/files`, where the generated data is committed. */
private fun composeResourcesDirectory(): Path {
    val marker = "shared/src/commonMain/composeResources/files"
    var candidate: Path? = Path("").absolute()
    while (candidate != null) {
        val resources = candidate.resolve(marker)
        if (resources.toFile().isDirectory) return resources
        candidate = candidate.parent
    }
    error("Could not find '$marker' above ${Path("").absolute()}; run this tool from inside the repository.")
}
