// Fetches the dex2jar command line tool and its libraries into a folder (task `export`, -PoutDir=...).
plugins { java }
dependencies { runtimeOnly("de.femtopedia.dex2jar:dex-tools:2.4.39") }
tasks.register<Sync>("export") {
    from(configurations.runtimeClasspath)
    into(findProperty("outDir") as String)
}
