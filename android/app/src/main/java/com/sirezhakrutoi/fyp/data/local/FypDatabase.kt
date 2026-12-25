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
        InventoryMaterialEntity::class,
        AccountCharacterEntity::class,
        AccountWeaponEntity::class,
        AccountArtifactEntity::class,
        TravelerProfileEntity::class,
        WishRecordEntity::class,
        BannerPityStateEntity::class,
        RedeemedCodeEntity::class,
    ],
    version = 3,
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

        fun getInstance(context: Context): FypDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FypDatabase::class.java,
                    "fyp_local.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
