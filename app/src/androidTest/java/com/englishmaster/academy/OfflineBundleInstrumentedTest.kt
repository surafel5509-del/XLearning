package com.englishmaster.academy

import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.englishmaster.academy.core.common.AppResult
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.di.AppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineBundleInstrumentedTest {

    @Test
    fun manifest_never_requests_internet_permission() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
        val requested = info.requestedPermissions?.toList().orEmpty()
        assertThat(requested).doesNotContain(android.Manifest.permission.INTERNET)
        assertThat(requested).doesNotContain(android.Manifest.permission.ACCESS_NETWORK_STATE)
    }

    @Test
    fun seed_shards_and_mp3s_are_packaged_uncompressed_for_openFd() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val seedFiles = ctx.assets.list("seed").orEmpty().filter { it.endsWith(".json.gz") }
        assertThat(seedFiles).isNotEmpty()
        ctx.assets.openFd("seed/${seedFiles.first()}").use { afd ->
            assertThat(afd.length > 0L).isTrue()
            assertThat(afd.startOffset >= 0L).isTrue()
        }
        val firstVocabMp3 = ctx.assets.list("audio/vocab").orEmpty().firstOrNull { it.endsWith(".mp3") }
        assertThat(firstVocabMp3).isNotNull()
        ctx.assets.openFd("audio/vocab/$firstVocabMp3").use { afd ->
            assertThat(afd.length >= 200L).isTrue()
        }
    }

    @Test
    fun end_to_end_offline_seed_search_and_srs_on_device() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, AcademyDatabase::class.java).build()
        val container = AppContainer(ctx, database = db)
        try {
            val res = container.seedImporter.ensureImported(force = true)
            assertThat(res).isInstanceOf(AppResult.Success::class.java)
            val profile = container.learnerRepository.createProfile("Device Test", CefrLevel.A1)
            val results = container.searchRepository.search("coffee", profile.currentLevel, profile.id)
            assertThat(results).isNotEmpty()
            val decks = container.studyRepository.observeDecks(profile.id).first()
            assertThat(decks).isEmpty()
        } finally {
            container.shutdown()
            db.close()
        }
    }
}
