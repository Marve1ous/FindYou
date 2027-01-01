package com.example.hp.findyou.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ContactRepositoryTest {
    @get:Rule val directory = TemporaryFolder()

    private fun store(scope: CoroutineScope) = PreferenceDataStoreFactory.create(scope = scope) {
        directory.root.resolve("contact.preferences_pb")
    }

    @Test
    fun savesReplacesAndDeletesAcrossReopens() = runTest {
        suspend fun reopen(block: suspend (ContactRepository) -> Unit) {
            val job = Job(coroutineContext[Job])
            try {
                block(DataStoreContactRepository(store(CoroutineScope(coroutineContext + job))))
            } finally {
                job.cancelAndJoin()
            }
        }

        reopen { repository ->
            assertNull(repository.phone.first())
            repository.save("138 0013 8000")
            assertEquals("13800138000", repository.phone.first())
            repository.save("+1 (415) 555-0101")
        }
        reopen { repository ->
            assertEquals("+14155550101", repository.phone.first())
            val error = runCatching { repository.save("invalid") }.exceptionOrNull()
            assertTrue(error is IllegalArgumentException)
            assertEquals("+14155550101", repository.phone.first())
            repository.delete()
            repository.delete()
        }
        reopen { repository -> assertNull(repository.phone.first()) }
    }

    @Test
    fun invalidStoredContactRaisesReadErrorAndCanBeCleared() = runTest {
        val data = store(backgroundScope)
        data.edit { it[stringPreferencesKey("phone")] = "invalid" }
        val repository = DataStoreContactRepository(data)
        val error = runCatching { repository.phone.first() }.exceptionOrNull()
        assertTrue(error is IOException)
        repository.delete()
        assertNull(repository.phone.first())
    }

    @Test
    fun corruptFileIsNotReportedAsMissingContact() = runTest {
        directory.newFile("contact.preferences_pb").writeBytes(byteArrayOf(0))
        val repository = DataStoreContactRepository(store(backgroundScope))
        val error = runCatching { repository.phone.first() }.exceptionOrNull()
        assertTrue(error is IOException)
    }
}
