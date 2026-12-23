import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/** Fails the build when a merged manifest breaks a rule that would block the app in a car or in Google's review. */
@DisableCachingByDefault(because = "Reading one small file is faster than the cache")
abstract class VerifyCarManifestTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    /** Only the personal flavour may contain the parked dashboard (Google's rule PE-1). */
    @get:Input
    abstract val dashboardAllowed: Property<Boolean>

    init {
        group = "verification"
        description = "Checks driver distraction and AAOS rules in the merged manifest."
    }

    @TaskAction
    fun verify() {
        val problems = problems(manifest.get().asFile.readText(), dashboardAllowed.get())
        if (problems.isNotEmpty()) throw GradleException("Car manifest rules broken:\n" + problems.joinToString("\n") { "- $it" })
    }

    companion object {
        private const val ANDROID = "http://schemas.android.com/apk/res/android"
        private const val CAR_APP_ACTIVITY = "androidx.car.app.activity.CarAppActivity"

        fun problems(xml: String, dashboardAllowed: Boolean): List<String> {
            val root = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                .newDocumentBuilder().parse(xml.byteInputStream()).documentElement
            val problems = mutableListOf<String>()

            val activities = root.all("activity") + root.all("activity-alias")
            val optimized = activities.filter { activity ->
                activity.all("meta-data").any { it.android("name") == "distractionOptimized" && it.android("value") == "true" }
            }.map { it.android("name") }
            if (optimized != listOf(CAR_APP_ACTIVITY)) {
                problems += "distractionOptimized must be on $CAR_APP_ACTIVITY only, but is on $optimized"
            }

            val features = root.all("uses-feature").associate { it.android("name") to (it.android("required") != "false") }
            for (needed in listOf("android.hardware.type.automotive", "android.software.car.templates_host")) {
                if (features[needed] != true) problems += "$needed must be required"
            }
            for (optional in listOf(
                "android.hardware.wifi", "android.hardware.camera",
                "android.hardware.screen.portrait", "android.hardware.screen.landscape",
            )) {
                if (features[optional] != false) problems += "$optional must be declared with required=\"false\", or some cars are left out"
            }

            val dashboard = activities.map { it.android("name") }.filter { ".ui.parked." in it }
            if (!dashboardAllowed && dashboard.isNotEmpty()) problems += "the parked dashboard is not allowed here: $dashboard"
            return problems
        }

        private fun Element.android(name: String): String = getAttributeNS(ANDROID, name)

        private fun Element.all(tag: String): List<Element> =
            getElementsByTagName(tag).let { nodes -> (0 until nodes.length).map { nodes.item(it) as Element } }
    }
}
