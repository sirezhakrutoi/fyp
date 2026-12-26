package com.sirezhakrutoi.fyp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlannerTaskEntity::class,
        PlannerSubtaskEntity::class,
        MaterialInventoryEntity::class,
        WeeklyBossStatusEntity::class,
        InventoryMaterialEntity::class,
        AccountCharacterEntity::class,
        AccountWeaponEntity::class,
        AccountArtifactEntity::class,
        TravelerProfileEntity::class,
        WishRecordEntity::class,
        BannerPityStateEntity::class,
        RedeemedCodeEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class FypDatabase : RoomDatabase() {
    abstract fun plannerDao(): PlannerDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun wishDao(): WishDao
    abstract fun promoDao(): PromoDao

    companion object {
        @Volatile
        private var INSTANCE: FypDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE planner_tasks ADD COLUMN artifactSetId TEXT")
                db.execSQL("ALTER TABLE planner_tasks ADD COLUMN artifactSetIdsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE planner_tasks ADD COLUMN goalMetaJson TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE planner_subtasks ADD COLUMN sourceGroup TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE planner_subtasks ADD COLUMN weeklyCollectedWeekKey TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * Lossless v3 -> v4 migration:
         *  - Creates unified account-wide `material_inventory` (materialId -> ownedCount) and migrates
         *    existing user stock from BOTH legacy `inventory_materials` and `planner_subtasks.current`
         *    using MAX so zero user-entered progress is lost.
         *  - Creates global `weekly_boss_status` (bossId -> collectedWeekKey) for shared weekly boss locks.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `material_inventory` (
                        `materialId` TEXT NOT NULL,
                        `ownedCount` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`materialId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `material_inventory` (`materialId`, `ownedCount`)
                    SELECT `materialId`, MAX(`qty`) FROM (
                        SELECT `materialId`, `count` AS `qty`
                        FROM `inventory_materials`
                        WHERE `materialId` IS NOT NULL AND `materialId` != '' AND `count` > 0
                        UNION ALL
                        SELECT `materialId`, `current` AS `qty`
                        FROM `planner_subtasks`
                        WHERE `materialId` IS NOT NULL AND `materialId` != '' AND `current` > 0
                    ) GROUP BY `materialId`
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weekly_boss_status` (
                        `bossId` TEXT NOT NULL,
                        `collectedWeekKey` TEXT NOT NULL DEFAULT '',
                        PRIMARY KEY(`bossId`)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): FypDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FypDatabase::class.java,
                    "fyp_local.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
