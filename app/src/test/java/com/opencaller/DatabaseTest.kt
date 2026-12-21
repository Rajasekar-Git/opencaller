package com.opencaller

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.opencaller.data.AppDatabase
import com.opencaller.data.CallerEntry
import com.opencaller.data.Categories
import com.opencaller.data.Repository
import com.opencaller.screening.ScreeningPolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Room DAO + Repository tests on an in-memory database (Robolectric, runs on the JVM). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DatabaseTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: Repository
    private var now = 1_766_275_200_000L

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = Repository(db) { now }
    }

    @After fun tearDown() = db.close()

    @Test fun lookupNormalizesInput() = runBlocking {
        db.callerDao().upsert(CallerEntry("+910000000101", "x", Categories.LOAN_SCAM, 2, "example", 1))
        assertEquals("+910000000101", repo.lookup("+91 00000 00101")?.number)
        assertNull(repo.lookup("+91 00000 00999"))
    }

    @Test fun seedInsertNeverOverwritesUserData() = runBlocking {
        val dao = db.callerDao()
        dao.upsert(CallerEntry("+910000000101", "mine", Categories.LOAN_SCAM, 9, "user", 1))
        dao.insertIgnore(listOf(
            CallerEntry("+910000000101", "seed", Categories.LOAN_SCAM, 1, "example", 1),
            CallerEntry("+910000000102", "seed", Categories.LOAN_SCAM, 1, "example", 1),
        ))
        assertEquals(9, dao.find("+910000000101")?.reportsCount)
        assertEquals(2, dao.countFlow().first())
    }

    @Test fun reportFlowOffersAutoBlockAfterThreeAndBlocks() = runBlocking {
        val number = "09876 543210"
        val offers = (1..4).map { repo.reportSpam(number, Categories.PARCEL_SCAM).offerAutoBlock }
        assertEquals(listOf(false, false, false, true), offers)
        assertEquals(4, repo.lookup(number)?.reportsCount)
        repo.blockNumber(number)
        assertTrue(repo.isNumberBlocked("+919876543210"))
        assertFalse(repo.reportSpam(number, Categories.PARCEL_SCAM).offerAutoBlock)
    }

    @Test fun allowAndBlockAreExclusive() = runBlocking {
        repo.blockNumber("+910000000201")
        repo.allowNumber("+910000000201")
        assertFalse(repo.isNumberBlocked("+910000000201"))
        assertTrue(repo.isAllowed("+910000000201"))
        repo.blockNumber("+910000000201")
        assertTrue(repo.isNumberBlocked("+910000000201"))
        assertFalse(repo.isAllowed("+910000000201"))
    }

    @Test fun categoryBlockIsIdempotent() = runBlocking {
        repo.setCategoryBlocked(Categories.KYC_SCAM, true)
        repo.setCategoryBlocked(Categories.KYC_SCAM, true)
        assertEquals(setOf(Categories.KYC_SCAM), repo.blockedCategories())
        repo.setCategoryBlocked(Categories.KYC_SCAM, false)
        assertTrue(repo.blockedCategories().isEmpty())
    }

    @Test fun blockedTodayCountsRejectionsNotSilenced() = runBlocking {
        repo.logBlocked("+910000000101", ScreeningPolicy.REASON_NUMBER)
        repo.logBlocked("+910000000102", "category:loan_scam")
        repo.logBlocked("+910000000103", ScreeningPolicy.REASON_SILENCED)
        assertEquals(2, repo.blockedToday().first())
        assertEquals(3, repo.blockedLog().first().size)
    }

    @Test fun exportImportRoundTrip() = runBlocking {
        repo.reportSpam("+910000000101", Categories.LOAN_SCAM)
        repo.blockNumber("+910000000201")
        repo.setCategoryBlocked(Categories.TELEMARKETING, true)
        repo.allowNumber("+910000100101")
        val json = repo.exportJson()

        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db2 = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo2 = Repository(db2) { now }
            val s = repo2.importJson(json)
            assertEquals(1, s.numbers)
            assertEquals(2, s.blocks)
            assertEquals(1, s.allowed)
            assertEquals(1, repo2.lookup("+910000000101")?.reportsCount)
            assertTrue(repo2.isNumberBlocked("+910000000201"))
            assertEquals(setOf(Categories.TELEMARKETING), repo2.blockedCategories())
            assertTrue(repo2.isAllowed("+910000100101"))
        } finally {
            db2.close()
        }
    }

    @Test fun importKeepsHigherLocalReportCount() = runBlocking {
        db.callerDao().upsert(CallerEntry("+910000000101", "x", Categories.LOAN_SCAM, 7, "user", 1))
        repo.importJson("""[{"number":"+910000000101","category":"loan_scam","reports_count":2}]""")
        assertEquals(7, repo.lookup("+910000000101")?.reportsCount)
    }
}
