package com.sirezhakrutoi.fyp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
    version = 1,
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

        fun getInstance(context: Context): FypDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FypDatabase::class.java,
                    "fyp_local.db",
                ).build().also { INSTANCE = it }
            }
    }
}
