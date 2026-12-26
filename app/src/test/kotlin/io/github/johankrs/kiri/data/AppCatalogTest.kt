package io.github.johankrs.kiri.data

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import io.github.johankrs.kiri.core.FormFactor
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowApplicationPackageManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], shadows = [AppCatalogTest.CatalogManager::class])
class AppCatalogTest {
    @Implements(className = "android.app.ApplicationPackageManager", isInAndroidSdk = false)
    class CatalogManager : ShadowApplicationPackageManager() {
        companion object {
            val calls = mutableListOf<String>()
            val entries = mutableMapOf<String, List<ResolveInfo>>()
        }

        @Implementation
        override fun queryIntentActivities(intent: Intent, flags: Int): MutableList<ResolveInfo> {
            val category = intent.categories?.singleOrNull()
            if (intent.action == Intent.ACTION_MAIN && category != null && category in entries) {
                calls.add(category)
                return entries.getValue(category).toMutableList()
            }
            return super.queryIntentActivities(intent, flags)
        }
    }

    private fun app(pkg: String, activity: String, label: String) = ResolveInfo().apply {
        activityInfo = ActivityInfo().apply {
            packageName = pkg
            name = activity
        }
        nonLocalizedLabel = label
    }

    @Test fun tvKeepsItsOwnEntryAndRefreshesBothListsOncePerLoad() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repository = AppRepository.of(context)
        val tv = Intent.CATEGORY_LEANBACK_LAUNCHER
        val regular = Intent.CATEGORY_LAUNCHER
        val both = app("player", "Television", "Player")
        CatalogManager.calls.clear()
        CatalogManager.entries[tv] = listOf(both, both, app(context.packageName, "Kiri", "Kiri"))
        CatalogManager.entries[regular] = listOf(app("player", "General", "General"), app("clock", "Time", "Clock"))

        suspend fun read(keys: List<String>, tvKeys: Set<String>) {
            val result = repository.loadCatalog(FormFactor.TV)
            assertEquals(listOf(tv, regular), CatalogManager.calls)
            CatalogManager.calls.clear()
            assertEquals(keys, result.apps.map { it.key })
            assertEquals(tvKeys, result.tvAppKeys)
        }

        read(listOf("clock/Time", "player/Television"), setOf("player/Television"))
        CatalogManager.entries[tv] = listOf(both, app("cinema", "Watch", "Cinema"))
        repository.invalidatePackage("cinema")
        read(listOf("cinema/Watch", "clock/Time", "player/Television"), setOf("cinema/Watch", "player/Television"))
        CatalogManager.entries[tv] = emptyList()
        repository.invalidatePackage("player")
        read(listOf("clock/Time", "player/General"), emptySet())
    }

    @Test fun phonesAndTabletsDoNotQueryTvCategories() = runBlocking {
        val repository = AppRepository.of(RuntimeEnvironment.getApplication())
        CatalogManager.entries[Intent.CATEGORY_LEANBACK_LAUNCHER] = emptyList()
        CatalogManager.entries[Intent.CATEGORY_LAUNCHER] = listOf(app("clock", "Time", "Clock"))
        for (form in listOf(FormFactor.PHONE, FormFactor.TABLET)) {
            CatalogManager.calls.clear()
            val result = repository.loadCatalog(form)
            assertEquals(listOf(Intent.CATEGORY_LAUNCHER), CatalogManager.calls)
            assertEquals("clock/Time", result.apps.single().key)
            assertNull(result.tvAppKeys)
        }
    }
}
