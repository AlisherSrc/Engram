package com.example.engram.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for Memory Palace Rooms and relational Palace-to-Node links.
 */
@Dao
interface PalaceDao {

    @Query("SELECT * FROM palace_rooms ORDER BY createdAt DESC")
    fun observeAllRooms(): Flow<List<PalaceRoomEntity>>

    @Query("SELECT * FROM palace_rooms ORDER BY createdAt DESC")
    suspend fun getAllRoomsOnce(): List<PalaceRoomEntity>

    @Query("DELETE FROM palace_rooms")
    suspend fun clearAllRooms()

    @Query("SELECT * FROM palace_rooms WHERE id = :roomId LIMIT 1")
    suspend fun getRoomById(roomId: String): PalaceRoomEntity?

    @Query("SELECT COUNT(*) FROM palace_rooms")
    suspend fun getRoomCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoom(room: PalaceRoomEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRooms(rooms: List<PalaceRoomEntity>)

    @Update
    suspend fun updateRoom(room: PalaceRoomEntity)

    @Query("DELETE FROM palace_rooms WHERE id = :roomId")
    suspend fun deleteRoomById(roomId: String)

    // --- Relational Palace <-> MemoryNode Links ---

    @Query("SELECT * FROM palace_node_links ORDER BY addedAt DESC")
    fun observeAllLinks(): Flow<List<PalaceNodeLinkEntity>>

    @Query("SELECT * FROM palace_node_links ORDER BY addedAt DESC")
    suspend fun getAllLinksOnce(): List<PalaceNodeLinkEntity>

    @Query("DELETE FROM palace_node_links")
    suspend fun clearAllLinks()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLink(link: PalaceNodeLinkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(links: List<PalaceNodeLinkEntity>)

    @Query(
        "UPDATE palace_node_links SET locusCueNote = :cueNote " +
            "WHERE roomId = :roomId AND nodeId = :nodeId AND nodeType = :nodeType"
    )
    suspend fun updateLinkCue(roomId: String, nodeId: String, nodeType: String, cueNote: String)

    @Query(
        "DELETE FROM palace_node_links " +
            "WHERE roomId = :roomId AND nodeId = :nodeId AND nodeType = :nodeType"
    )
    suspend fun deleteLink(roomId: String, nodeId: String, nodeType: String)

    @Query("DELETE FROM palace_node_links WHERE nodeId = :nodeId AND nodeType = :nodeType")
    suspend fun deleteLinksForNode(nodeId: String, nodeType: String)
}
