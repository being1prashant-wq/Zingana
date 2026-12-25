package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WidgetDao {
    @Query("SELECT * FROM widget_configs ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WidgetConfigEntity>>

    @Query("SELECT * FROM widget_configs ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<WidgetConfigEntity>

    @Query("SELECT * FROM widget_configs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WidgetConfigEntity?

    @Query("SELECT * FROM widget_configs WHERE appWidgetId = :appWidgetId LIMIT 1")
    suspend fun getByAppWidgetId(appWidgetId: Int): WidgetConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WidgetConfigEntity): Long

    @Update
    suspend fun update(entity: WidgetConfigEntity)

    @Query("UPDATE widget_configs SET appWidgetId = :appWidgetId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun bindAppWidgetId(id: Long, appWidgetId: Int?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE widget_configs SET appWidgetId = NULL, updatedAt = :updatedAt WHERE appWidgetId = :appWidgetId")
    suspend fun unbindAppWidgetId(appWidgetId: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM widget_configs WHERE id = :id")
    suspend fun deleteById(id: Long)
}
