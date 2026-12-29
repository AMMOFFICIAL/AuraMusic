package com.auramusic.app

import android.content.Context
import androidx.room.*

@Entity(tableName = "playlists")
data class PlaylistEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val createdAt: Long = System.currentTimeMillis())
@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "trackId"], foreignKeys = [ForeignKey(entity = PlaylistEntity::class, parentColumns = ["id"], childColumns = ["playlistId"], onDelete = ForeignKey.CASCADE)], indices = [Index("playlistId")])
data class PlaylistTrackEntity(val playlistId: Long, val trackId: Long)
@Entity(tableName = "play_history")
data class PlayHistoryEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val trackId: Long, val title: String, val artist: String, val playedAt: Long = System.currentTimeMillis())
data class TopTrackRow(val title: String, val artist: String, val playCount: Int)

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC") suspend fun getPlaylists(): List<PlaylistEntity>
    @Insert suspend fun insertPlaylist(item: PlaylistEntity): Long
    @Delete suspend fun deletePlaylist(item: PlaylistEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addTrack(item: PlaylistTrackEntity)
    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId") suspend fun removeTrack(playlistId: Long, trackId: Long)
    @Query("SELECT trackId FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY rowid ASC") suspend fun getTrackIds(playlistId: Long): List<Long>
    @Insert suspend fun recordPlay(item: PlayHistoryEntity)
    @Query("SELECT COUNT(*) FROM play_history") suspend fun totalPlays(): Int
    @Query("SELECT COUNT(DISTINCT trackId) FROM play_history") suspend fun uniqueTracksPlayed(): Int
    @Query("SELECT * FROM play_history ORDER BY playedAt DESC LIMIT 20") suspend fun recentPlays(): List<PlayHistoryEntity>
    @Query("SELECT title, artist, COUNT(*) AS playCount FROM play_history GROUP BY trackId ORDER BY playCount DESC LIMIT 10") suspend fun mostPlayed(): List<TopTrackRow>
}

@Database(entities = [PlaylistEntity::class, PlaylistTrackEntity::class, PlayHistoryEntity::class], version = 2, exportSchema = false)
abstract class AuraDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    companion object {
        @Volatile private var INSTANCE: AuraDatabase? = null
        fun get(context: Context): AuraDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, AuraDatabase::class.java, "auramusic.db")
                .fallbackToDestructiveMigration().build().also { INSTANCE = it }
        }
    }
}
