# Mobile 040 - Gradle bootstrap fix

Remove the Foojay settings plugin; no application sources, signing or SDK changes.
CI explicitly uses setup-java Temurin 25 and removes daemon JVM criteria only in its disposable checkout, before Gradle starts. Local daemon criteria remain untouched; local builds require a usable JDK 25 (already used by build 039).
Copy docs/Release-Mobile.yml to .github/workflows/release.yml, commit and push main. Run workflow manually with version 1.0.3; no tag is required. Review build and signed artifact before publishing.
If a later dependency cannot resolve, inspect that exact error; this patch does not change AGP or dependencies.
