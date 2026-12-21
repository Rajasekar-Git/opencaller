package com.opencaller

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.opencaller.data.AppDatabase
import com.opencaller.data.Categories
import com.opencaller.data.Repository
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 0.2.0 (DB v1) -> 0.3.0 (DB v2): existing numbers and rules survive, "Not spam" works. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MigrationTest {

    private fun createV1(ctx: Context, name: String) {
        val schema = JSONObject(ProjectFiles.file("app/schemas/com.opencaller.data.AppDatabase/1.json").readText())
            .getJSONObject("database")
        val file = ctx.getDatabasePath(name).apply { parentFile?.mkdirs(); delete() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val e = entities.getJSONObject(i)
                val table = e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
                val idx = e.optJSONArray("indices")
                if (idx != null) for (j in 0 until idx.length()) {
                    db.execSQL(idx.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO numbers VALUES ('+910000000201','x','kyc_scam',5,'community',1766275200000)")
            db.execSQL("INSERT INTO block_rules (type, value, created_at) VALUES ('number','+910000000301',1)")
            db.version = 1
        }
    }

    @Test fun v1DataSurvivesAndNotSpamWorks() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        createV1(ctx, "migrate.db")
        val db = Room.databaseBuilder(ctx, AppDatabase::class.java, "migrate.db").allowMainThreadQueries().build()
        try {
            val repo = Repository(db) { 1_766_275_200_000L }
            assertEquals(Categories.KYC_SCAM, repo.lookup("+910000000201")?.category)
            assertTrue(repo.isNumberBlocked("+910000000301"))
            repo.markNotSpam("+910000000201")
            assertNull(repo.lookup("+910000000201"))
        } finally {
            db.close()
        }
    }
}
