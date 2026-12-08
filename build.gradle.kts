// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}

tasks.register("syncGithubApk") {
  val rootDir = layout.projectDirectory
  doLast {
    val srcCandidates = listOf(
      rootDir.file(".build-outputs/app-debug.apk").asFile,
      rootDir.file("app/build/outputs/apk/debug/app-debug.apk").asFile
    )
    val src = srcCandidates.firstOrNull { it.exists() }
      ?: throw GradleException("No compiled APK found. Run :app:assembleDebug first.")
    val outDir = rootDir.dir("downloads").asFile
    outDir.mkdirs()
    val dest = rootDir.file("downloads/PrivateConnect.apk").asFile
    src.copyTo(dest, overwrite = true)
    val mb = String.format(java.util.Locale.US, "%.2f", dest.length() / (1024.0 * 1024.0))
    println("Copied APK to ${dest.path} ($mb MB)")
  }
}
