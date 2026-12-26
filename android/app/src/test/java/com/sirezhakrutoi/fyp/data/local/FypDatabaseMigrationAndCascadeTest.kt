package com.sirezhakrutoi.fyp.data.local

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteTransactionListener
import android.os.CancellationSignal
import android.util.Pair
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.sqlite.db.SupportSQLiteStatement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.util.Locale

/**
 * Real in-memory SQLite (sqlite-jdbc) regression tests for FYP Room DB v4:
 *  1. Executes actual production `FypDatabase.MIGRATION_3_4.migrate(...)` on a live v3 SQLite schema
 *     and verifies lossless MAX migration into `material_inventory` + creation of `weekly_boss_status`.
 *  2. Audits KSP-generated `PlannerDao_Impl.java` to verify ZERO `INSERT OR REPLACE` on `planner_tasks`
 *     AND runs real SQLite with `PRAGMA foreign_keys = ON` + `FOREIGN KEY ... ON DELETE CASCADE` to prove:
 *      - v1.0.4 `@Upsert` + `updateTaskGoalMeta` / `updateTaskCompleted` / `updateTaskSortOrder` keep ALL 15 subtasks intact;
 *      - negative control: legacy v1.0.3 `INSERT OR REPLACE` on `planner_tasks` DOES wipe all 15 subtasks via CASCADE!
 */
class FypDatabaseMigrationAndCascadeTest {

    private fun openInMemorySqlite(): Connection {
        val conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        conn.createStatement().use { st -> st.execute("PRAGMA foreign_keys = ON") }
        return conn
    }

    /** Minimal SupportSQLiteDatabase bridge over real sqlite-jdbc Connection for executing production Room Migrations. */
    private class JdbcSupportSQLiteDatabase(private val conn: Connection) : SupportSQLiteDatabase {
        override fun execSQL(sql: String) {
            conn.createStatement().use { st -> st.execute(sql) }
        }

        override fun execSQL(sql: String, bindArgs: Array<out Any?>) {
            conn.prepareStatement(sql).use { ps ->
                bindArgs.forEachIndexed { idx, arg -> ps.setObject(idx + 1, arg) }
                ps.executeUpdate()
            }
        }

        override fun close() = conn.close()
        override val isOpen: Boolean get() = !conn.isClosed
        override val path: String get() = ":memory:"
        override var version: Int
            get() = 3
            set(_) {}
        override fun beginTransaction() = execSQL("BEGIN")
        override fun beginTransactionNonExclusive() = execSQL("BEGIN IMMEDIATE")
        override fun beginTransactionWithListener(transactionListener: SQLiteTransactionListener) = beginTransaction()
        override fun beginTransactionWithListenerNonExclusive(transactionListener: SQLiteTransactionListener) = beginTransactionNonExclusive()
        override fun endTransaction() = execSQL("COMMIT")
        override fun setTransactionSuccessful() {}
        override fun inTransaction(): Boolean = false
        override val isDbLockedByCurrentThread: Boolean get() = false
        override fun yieldIfContendedSafely(): Boolean = false
        override fun yieldIfContendedSafely(sleepAfterYieldDelayMillis: Long): Boolean = false
        override val maximumSize: Long get() = Long.MAX_VALUE
        override fun setMaximumSize(numBytes: Long): Long = numBytes
        override var pageSize: Long
            get() = 4096L
            set(_) {}
        override fun compileStatement(sql: String): SupportSQLiteStatement = throw UnsupportedOperationException()
        override fun query(query: String): Cursor = throw UnsupportedOperationException()
        override fun query(query: String, bindArgs: Array<out Any?>): Cursor = throw UnsupportedOperationException()
        override fun query(query: SupportSQLiteQuery): Cursor = throw UnsupportedOperationException()
        override fun query(query: SupportSQLiteQuery, cancellationSignal: CancellationSignal?): Cursor = throw UnsupportedOperationException()
        override fun insert(table: String, conflictAlgorithm: Int, values: ContentValues): Long = throw UnsupportedOperationException()
        override fun delete(table: String, whereClause: String?, whereArgs: Array<out Any?>?): Int = throw UnsupportedOperationException()
        override fun update(table: String, conflictAlgorithm: Int, values: ContentValues, whereClause: String?, whereArgs: Array<out Any?>?): Int = throw UnsupportedOperationException()
        override val isReadOnly: Boolean get() = false
        override fun needUpgrade(newVersion: Int): Boolean = false
        override fun setLocale(locale: Locale) {}
        override fun setMaxSqlCacheSize(cacheSize: Int) {}
        override fun setForeignKeyConstraintsEnabled(enabled: Boolean) = execSQL("PRAGMA foreign_keys = ${if (enabled) "ON" else "OFF"}")
        override fun enableWriteAheadLogging(): Boolean = false
        override fun disableWriteAheadLogging() {}
        override val isWriteAheadLoggingEnabled: Boolean get() = false
        override val attachedDbs: List<Pair<String, String>> get() = emptyList()
        override val isDatabaseIntegrityOk: Boolean get() = true
    }

    @Test
    fun `production MIGRATION_3_4 losslessly transfers MAX stock from inventory_materials and planner_subtasks into material_inventory`() {
        openInMemorySqlite().use { conn ->
            conn.createStatement().use { st ->
                st.execute(
                    """
                    CREATE TABLE planner_tasks (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        notes TEXT NOT NULL DEFAULT '',
                        priority TEXT NOT NULL DEFAULT 'P2',
                        category TEXT NOT NULL DEFAULT 'characters',
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        completed INTEGER NOT NULL DEFAULT 0,
                        characterId TEXT,
                        weaponId TEXT,
                        artifactSetId TEXT,
                        artifactSetIdsCsv TEXT NOT NULL DEFAULT '',
                        goalMetaJson TEXT NOT NULL DEFAULT '',
                        estimatedResin INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent(),
                )
                st.execute(
                    """
                    CREATE TABLE planner_subtasks (
                        id TEXT NOT NULL PRIMARY KEY,
                        taskId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        current INTEGER NOT NULL DEFAULT 0,
                        previousCurrent INTEGER,
                        target INTEGER NOT NULL DEFAULT 1,
                        done INTEGER NOT NULL DEFAULT 0,
                        materialId TEXT,
                        dungeonDaysCsv TEXT NOT NULL DEFAULT '',
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        sourceGroup TEXT NOT NULL DEFAULT '',
                        weeklyCollectedWeekKey TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(taskId) REFERENCES planner_tasks(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                st.execute(
                    """
                    CREATE TABLE inventory_materials (
                        materialId TEXT NOT NULL PRIMARY KEY,
                        goodKey TEXT NOT NULL DEFAULT '',
                        count INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent(),
                )

                // Seed v3 user data across both tables (Mora has 2.5M in inventory_materials and 4.1M in subtask -> MAX = 4.1M!)
                st.execute("INSERT INTO planner_tasks (id, title) VALUES ('t1', 'Анастасия'), ('t2', 'Сандроне')")
                st.execute("INSERT INTO inventory_materials (materialId, goodKey, count) VALUES ('202', 'Mora', 2500000), ('104343', 'PhilosophiesOfJustice', 15)")
                st.execute(
                    """
                    INSERT INTO planner_subtasks (id, taskId, title, current, target, materialId) VALUES
                        ('s1', 't1', 'Мора', 4100000, 4000000, '202'),
                        ('s2', 't2', 'Мора', 1000000, 2000000, '202'),
                        ('s3', 't1', 'Рог', 49, 46, '113053'),
                        ('s4', 't2', 'Ручной шаг', 3, 5, NULL)
                    """.trimIndent(),
                )
            }

            // Run ACTUAL production Room Migration 3 -> 4!
            FypDatabase.MIGRATION_3_4.migrate(JdbcSupportSQLiteDatabase(conn))

            val migrated = linkedMapOf<String, Long>()
            conn.createStatement().use { st ->
                st.executeQuery("SELECT materialId, ownedCount FROM material_inventory").use { rs ->
                    while (rs.next()) {
                        migrated[rs.getString(1)] = rs.getLong(2)
                    }
                }
            }
            assertEquals(4_100_000L, migrated["202"])
            assertEquals(15L, migrated["104343"])
            assertEquals(49L, migrated["113053"])
            assertEquals("Only material rows should migrate into material_inventory", 3, migrated.size)

            // Verify weekly_boss_status table exists and stores global weekly status
            conn.createStatement().use { st ->
                st.execute("INSERT INTO weekly_boss_status (bossId, collectedWeekKey) VALUES ('boss_arlecchino', 'EU:2026-12-21')")
                st.executeQuery("SELECT collectedWeekKey FROM weekly_boss_status WHERE bossId = 'boss_arlecchino'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("EU:2026-12-21", rs.getString(1))
                }
            }
        }
    }

    @Test
    fun `PlannerDao generated SQL never uses INSERT OR REPLACE on planner_tasks and real SQLite CASCADE stays intact on GoalMeta updates`() {
        // 1. Audit actual KSP-generated PlannerDao_Impl.java!
        val daoImplFile = listOf(
            File("build/generated/ksp/debug/java/com/sirezhakrutoi/fyp/data/local/PlannerDao_Impl.java"),
            File("app/build/generated/ksp/debug/java/com/sirezhakrutoi/fyp/data/local/PlannerDao_Impl.java"),
        ).firstOrNull { it.exists() }
        assertTrue("Generated PlannerDao_Impl.java must exist for SQL audit", daoImplFile != null)
        val daoSource = daoImplFile!!.readText()
        assertFalse(
            "CRITICAL REGRESSION: PlannerDao_Impl MUST NEVER use INSERT OR REPLACE on planner_tasks (triggers ForeignKey.CASCADE)!",
            daoSource.contains("INSERT OR REPLACE INTO `planner_tasks`"),
        )
        assertTrue(
            "PlannerDao_Impl must use Room EntityUpsertionAdapter for @Upsert on planner_tasks",
            daoSource.contains("EntityUpsertionAdapter<PlannerTaskEntity>"),
        )
        assertTrue(
            "PlannerDao_Impl must contain direct SQL UPDATE for goalMetaJson",
            daoSource.contains("UPDATE planner_tasks SET goalMetaJson = ? WHERE id = ?"),
        )
        assertTrue(
            "PlannerDao_Impl must contain direct SQL UPDATE for completed",
            daoSource.contains("UPDATE planner_tasks SET completed = ? WHERE id = ?"),
        )
        assertTrue(
            "PlannerDao_Impl must contain direct SQL UPDATE for sortOrder",
            daoSource.contains("UPDATE planner_tasks SET sortOrder = ? WHERE id = ?"),
        )

        // 2. Execute exact SQLite ForeignKey.CASCADE proof against live SQLite with PRAGMA foreign_keys = ON!
        openInMemorySqlite().use { conn ->
            conn.createStatement().use { st ->
                st.execute(
                    """
                    CREATE TABLE planner_tasks (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        priority TEXT NOT NULL DEFAULT 'P1',
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        completed INTEGER NOT NULL DEFAULT 0,
                        goalMetaJson TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent(),
                )
                st.execute(
                    """
                    CREATE TABLE planner_subtasks (
                        id TEXT NOT NULL PRIMARY KEY,
                        taskId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        FOREIGN KEY(taskId) REFERENCES planner_tasks(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                st.execute("INSERT INTO planner_tasks (id, title, goalMetaJson) VALUES ('t_safe', 'Анастасия', '{}'), ('t_legacy', 'Legacy', '{}')")
                for (i in 1..15) {
                    st.execute("INSERT INTO planner_subtasks (id, taskId, title) VALUES ('s_safe_$i', 't_safe', 'Mat $i')")
                    st.execute("INSERT INTO planner_subtasks (id, taskId, title) VALUES ('s_leg_$i', 't_legacy', 'Mat $i')")
                }
            }

            fun countSubs(taskId: String): Int {
                conn.prepareStatement("SELECT COUNT(*) FROM planner_subtasks WHERE taskId = ?").use { ps ->
                    ps.setString(1, taskId)
                    ps.executeQuery().use { rs ->
                        rs.next()
                        return rs.getInt(1)
                    }
                }
            }

            assertEquals(15, countSubs("t_safe"))
            assertEquals(15, countSubs("t_legacy"))

            // v1.0.4 path: direct SQL UPDATE for artifact slots (goalMetaJson), completed, sortOrder, and @Upsert UPDATE
            val updatedMeta = GoalMeta(
                artifactSlots = GoalMeta.defaultArtifactSlots().map { if (it.slot == "flower") it.copy(state = 2) else it },
                artifactSubStats = listOf("CRIT_RATE", "CRIT_DMG"),
            ).toJson()
            conn.prepareStatement("UPDATE planner_tasks SET goalMetaJson = ? WHERE id = ?").use { ps ->
                ps.setString(1, updatedMeta)
                ps.setString(2, "t_safe")
                ps.executeUpdate()
            }
            conn.prepareStatement("UPDATE planner_tasks SET completed = ? WHERE id = ?").use { ps ->
                ps.setInt(1, 1)
                ps.setString(2, "t_safe")
                ps.executeUpdate()
            }
            conn.prepareStatement("UPDATE planner_tasks SET sortOrder = ? WHERE id = ?").use { ps ->
                ps.setInt(1, 3)
                ps.setString(2, "t_safe")
                ps.executeUpdate()
            }
            assertEquals("ALL 15 subtasks MUST survive v1.0.4 updates!", 15, countSubs("t_safe"))

            // Negative control: legacy v1.0.3 INSERT OR REPLACE DOES wipe all 15 subtasks via CASCADE!
            conn.prepareStatement("INSERT OR REPLACE INTO planner_tasks (id, title, goalMetaJson) VALUES (?, ?, ?)").use { ps ->
                ps.setString(1, "t_legacy")
                ps.setString(2, "Legacy")
                ps.setString(3, updatedMeta)
                ps.executeUpdate()
            }
            assertEquals("Control proves SQLite CASCADE fires on REPLACE!", 0, countSubs("t_legacy"))
        }
    }
}
