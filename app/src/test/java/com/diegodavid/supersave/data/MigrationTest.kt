package com.diegodavid.supersave.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate

/** Opens a version 4 database, as an existing user has it, with today's app. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @Test
    fun from4_keepsEverything() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("migration.db").apply { parentFile!!.mkdirs() }
        // The tables exactly as version 4 created them, from the exported schema.
        val schema = File(System.getProperty("schemas")!!, "${SuperSaveDatabase::class.java.name}/4.json")
        val v4 = JSONObject(schema.readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = v4.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = v4.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO settings (id, weekStartDayOfWeek, monthlySavingsGoal, defaultReviewChoice, startedOn) VALUES (1, 'MONDAY', 200000, 'KEEP', '2026-12-01')")
            db.execSQL("INSERT INTO fixed_payments (id, name, amount, schedule_type, schedule_anchorDate, schedule_dayOfMonth) VALUES (3, 'Claude', 39900, 'DAY_OF_MONTH', '2026-12-01', 10)")
            db.execSQL("INSERT INTO ledger (id, date, amount, type) VALUES (1, '2026-12-01', 900000, 'STARTING_MONEY')")
            db.execSQL("INSERT INTO ledger (id, date, amount, type, note) VALUES (2, '2026-12-08', -25000, 'EXPENSE', 'Tacos')")
            db.execSQL("INSERT INTO ledger (id, date, amount, type, paymentId) VALUES (3, '2026-12-10', -39900, 'FIXED_PAYMENT', 3)")
            db.execSQL("INSERT INTO segments (start, `end`, budget) VALUES ('2026-12-07', '2026-12-13', 12345)")
            db.version = 4
        }

        // Room runs the migration and then checks every table against version 5.
        val db = Room.databaseBuilder(context, SuperSaveDatabase::class.java, "migration.db").build()
        val expense = db.ledger().get(2)!!
        assertEquals("Tacos" to -25_000L, expense.note to expense.amount)
        assertNull(expense.spreadDays)
        val payment = db.fixedPayments().all().single()
        assertNull(payment.totalAmount)
        assertNull(payment.installments)
        val home = BudgetRepository(db).home(LocalDate.of(2026, 12, 13))!!
        assertEquals(900_000L - 25_000L - 39_900L, home.balance)
        // The frozen budget is still the one it had, plus 7 days of the starting money.
        assertEquals(12_345L + 210_000L, home.week.budget)
        assertEquals(25_000L, home.week.spent)
        assertNull(home.week.fromLastWeek)
        db.close()
    }
}
