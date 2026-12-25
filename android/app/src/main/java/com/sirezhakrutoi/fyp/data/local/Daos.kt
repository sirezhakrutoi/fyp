package com.sirezhakrutoi.fyp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlannerDao {
    @Transaction
    @Query("SELECT * FROM planner_tasks ORDER BY completed ASC, sortOrder ASC, createdAt ASC")
    fun observeTasksWithSubtasks(): Flow<List<PlannerTaskWithSubtasks>>

    @Transaction
    @Query("SELECT * FROM planner_tasks ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllTasksWithSubtasks(): List<PlannerTaskWithSubtasks>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: PlannerTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(tasks: List<PlannerTaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtask(subtask: PlannerSubtaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtasks(subtasks: List<PlannerSubtaskEntity>)

    @Query("DELETE FROM planner_tasks WHERE id = :taskId")
    suspend fun deleteTask(taskId: String)

    @Query("DELETE FROM planner_subtasks WHERE taskId = :taskId")
    suspend fun deleteSubtasksForTask(taskId: String)

    @Query("DELETE FROM planner_tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM planner_subtasks")
    suspend fun clearSubtasks()
}

@Dao
interface InventoryDao {
    @Query("SELECT * FROM inventory_materials")
    fun observeMaterials(): Flow<List<InventoryMaterialEntity>>

    @Query("SELECT * FROM inventory_materials")
    suspend fun getAllMaterials(): List<InventoryMaterialEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaterials(items: List<InventoryMaterialEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaterial(item: InventoryMaterialEntity)

    @Query("DELETE FROM inventory_materials")
    suspend fun clearMaterials()

    @Query("SELECT * FROM account_characters")
    fun observeCharacters(): Flow<List<AccountCharacterEntity>>

    @Query("SELECT * FROM account_characters")
    suspend fun getAllCharacters(): List<AccountCharacterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCharacters(items: List<AccountCharacterEntity>)

    @Query("DELETE FROM account_characters")
    suspend fun clearCharacters()

    @Query("SELECT * FROM account_weapons")
    fun observeWeapons(): Flow<List<AccountWeaponEntity>>

    @Query("SELECT * FROM account_weapons")
    suspend fun getAllWeapons(): List<AccountWeaponEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeapons(items: List<AccountWeaponEntity>)

    @Query("DELETE FROM account_weapons")
    suspend fun clearWeapons()

    @Query("SELECT * FROM account_artifacts")
    fun observeArtifacts(): Flow<List<AccountArtifactEntity>>

    @Query("SELECT * FROM account_artifacts")
    suspend fun getAllArtifacts(): List<AccountArtifactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtifacts(items: List<AccountArtifactEntity>)

    @Query("DELETE FROM account_artifacts")
    suspend fun clearArtifacts()

    @Query("SELECT * FROM traveler_profile WHERE id = 1")
    fun observeTraveler(): Flow<TravelerProfileEntity?>

    @Query("SELECT * FROM traveler_profile WHERE id = 1")
    suspend fun getTraveler(): TravelerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTraveler(profile: TravelerProfileEntity)

    @Query("DELETE FROM traveler_profile")
    suspend fun clearTraveler()
}

@Dao
interface WishDao {
    @Query("SELECT * FROM wish_records ORDER BY time DESC, id DESC")
    fun observeWishes(): Flow<List<WishRecordEntity>>

    @Query("SELECT * FROM wish_records ORDER BY time ASC, id ASC")
    suspend fun getAllWishesChronological(): List<WishRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWishes(records: List<WishRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWish(record: WishRecordEntity)

    @Query("DELETE FROM wish_records")
    suspend fun clearWishes()

    @Query("SELECT * FROM banner_pity_states")
    fun observePityStates(): Flow<List<BannerPityStateEntity>>

    @Query("SELECT * FROM banner_pity_states")
    suspend fun getAllPityStates(): List<BannerPityStateEntity>

    @Query("SELECT * FROM banner_pity_states WHERE bannerType = :bannerType")
    suspend fun getPityState(bannerType: String): BannerPityStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPityState(state: BannerPityStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPityStates(states: List<BannerPityStateEntity>)

    @Query("DELETE FROM banner_pity_states")
    suspend fun clearPityStates()
}

@Dao
interface PromoDao {
    @Query("SELECT * FROM redeemed_codes")
    fun observeRedeemed(): Flow<List<RedeemedCodeEntity>>

    @Query("SELECT * FROM redeemed_codes")
    suspend fun getAllRedeemed(): List<RedeemedCodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markRedeemed(entity: RedeemedCodeEntity)

    @Query("DELETE FROM redeemed_codes WHERE code = :code")
    suspend fun unmarkRedeemed(code: String)

    @Query("DELETE FROM redeemed_codes")
    suspend fun clearRedeemed()
}
