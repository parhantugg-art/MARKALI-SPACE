package com.markali.space.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.markali.space.data.local.entities.ApplicationEntity
import com.markali.space.data.local.entities.EnvironmentEntity
import com.markali.space.data.local.entities.ProfileEntity
import com.markali.space.data.local.entities.ProxyConfigurationEntity
import com.markali.space.data.local.entities.SessionEntity
import com.markali.space.data.local.entities.SettingsEntity
import com.markali.space.data.local.entities.VpnConfigurationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ApplicationDao {
    @Query("SELECT * FROM applications ORDER BY label ASC")
    fun observeAll(): Flow<List<ApplicationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ApplicationEntity>)

    @Query("UPDATE applications SET isInstalled = 0 WHERE packageName = :pkg")
    suspend fun markUninstalled(pkg: String)

    @Query("DELETE FROM applications")
    suspend fun clearAll()
}

@Dao
interface EnvironmentDao {
    @Query("SELECT * FROM environments ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<EnvironmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: EnvironmentEntity)

    @Query("DELETE FROM environments WHERE envId = :envId")
    suspend fun deleteById(envId: String)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ProfileEntity): Long

    @Update
    suspend fun update(entity: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE profiles SET isActive = (id = :activeId)")
    suspend fun setActive(activeId: Long)
}

@Dao
interface ProxyDao {
    @Query("SELECT * FROM proxy_configurations ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProxyConfigurationEntity>>

    @Query("SELECT * FROM proxy_configurations WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ProxyConfigurationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProxyConfigurationEntity): Long

    @Delete
    suspend fun delete(entity: ProxyConfigurationEntity)

    @Query("UPDATE proxy_configurations SET isSelected = (id = :selectedId)")
    suspend fun select(selectedId: Long)

    @Query("UPDATE proxy_configurations SET lastLatencyMs = :latencyMs, lastStatus = :status, updatedAt = :ts WHERE id = :id")
    suspend fun updateTestResult(id: Long, latencyMs: Long, status: String, ts: Long)
}

@Dao
interface VpnDao {
    @Query("SELECT * FROM vpn_configurations ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<VpnConfigurationEntity>>

    @Query("SELECT * FROM vpn_configurations WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VpnConfigurationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: VpnConfigurationEntity): Long

    @Delete
    suspend fun delete(entity: VpnConfigurationEntity)

    @Query("UPDATE vpn_configurations SET isActive = (id = :activeId)")
    suspend fun setActive(activeId: Long)

    @Query("UPDATE vpn_configurations SET lastStatus = :status, updatedAt = :ts WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, ts: Long)
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY timestamp DESC LIMIT 100")
    fun observeRecent(): Flow<List<SessionEntity>>

    @Insert
    suspend fun insert(entity: SessionEntity)

    @Query("DELETE FROM sessions")
    suspend fun clearAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings ORDER BY settingKey ASC")
    fun observeAll(): Flow<List<SettingsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SettingsEntity)
}
