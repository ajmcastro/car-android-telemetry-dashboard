import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The check protects the release, so it is itself checked: each broken rule must be found. */
class VerifyCarManifestTaskTest {
    private val flag = """<meta-data android:name="distractionOptimized" android:value="true"/>"""
    private val carApp = """<activity android:name="androidx.car.app.activity.CarAppActivity">$flag</activity>"""

    private fun manifest(
        activities: String = carApp,
        automotive: String = "true",
        wifi: String = "false",
    ) = """
        <manifest xmlns:android="http://schemas.android.com/apk/res/android">
            <uses-feature android:name="android.hardware.type.automotive" android:required="$automotive"/>
            <uses-feature android:name="android.software.car.templates_host" android:required="true"/>
            <uses-feature android:name="android.hardware.wifi" android:required="$wifi"/>
            <uses-feature android:name="android.hardware.camera" android:required="false"/>
            <uses-feature android:name="android.hardware.screen.portrait" android:required="false"/>
            <uses-feature android:name="android.hardware.screen.landscape" android:required="false"/>
            <application>$activities</application>
        </manifest>
    """.trimIndent()

    private fun problems(xml: String, dashboardAllowed: Boolean = false) =
        VerifyCarManifestTask.problems(xml, dashboardAllowed)

    @Test
    fun `accepts a correct manifest`() = assertEquals(emptyList<String>(), problems(manifest()))

    @Test
    fun `rejects the flag on another activity`() {
        val found = problems(manifest(carApp + """<activity android:name="x.Setup">$flag</activity>"""))
        assertTrue(found.single().startsWith("distractionOptimized"))
    }

    @Test
    fun `rejects a missing flag`() {
        val found = problems(manifest("""<activity android:name="androidx.car.app.activity.CarAppActivity"/>"""))
        assertTrue(found.single().startsWith("distractionOptimized"))
    }

    @Test
    fun `rejects wrong features`() {
        assertEquals(1, problems(manifest(automotive = "false")).size)
        assertEquals(1, problems(manifest(wifi = "true")).size)
    }

    @Test
    fun `allows the dashboard only where it belongs`() {
        val xml = manifest(carApp + """<activity android:name="x.ui.parked.DashboardActivity"/>""")
        assertEquals(1, problems(xml, dashboardAllowed = false).size)
        assertEquals(emptyList<String>(), problems(xml, dashboardAllowed = true))
    }
}
