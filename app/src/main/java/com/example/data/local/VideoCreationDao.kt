package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.VideoCreationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoCreationDao {
    @Query("SELECT * FROM video_creations ORDER BY createdAt DESC")
    fun observeAllHistory(): Flow<List<VideoCreationEntity>>

    @Query("SELECT * FROM video_creations WHERE status = 'completed' ORDER BY createdAt DESC")
    fun observeCompletedCreations(): Flow<List<VideoCreationEntity>>

    @Query("SELECT * FROM video_creations WHERE status NOT IN ('completed', 'failed') ORDER BY createdAt DESC")
    fun observeActiveJobs(): Flow<List<VideoCreationEntity>>

    @Query("SELECT * FROM video_creations WHERE jobId = :jobId LIMIT 1")
    fun observeByJobId(jobId: String): Flow<VideoCreationEntity?>

    @Query("SELECT * FROM video_creations WHERE jobId = :jobId LIMIT 1")
    suspend fun getByJobId(jobId: String): VideoCreationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: VideoCreationEntity)

    @Query("UPDATE video_creations SET localFilePath = :localPath, updatedAt = :updatedAt WHERE jobId = :jobId")
    suspend fun updateLocalFilePath(jobId: String, localPath: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE video_creations SET savedToGalleryUri = :galleryUri, updatedAt = :updatedAt WHERE jobId = :jobId")
    suspend fun updateSavedToGalleryUri(jobId: String, galleryUri: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM video_creations WHERE jobId = :jobId")
    suspend fun deleteByJobId(jobId: String)

    @Query("DELETE FROM video_creations WHERE status = 'failed'")
    suspend fun deleteFailedJobs()
}
