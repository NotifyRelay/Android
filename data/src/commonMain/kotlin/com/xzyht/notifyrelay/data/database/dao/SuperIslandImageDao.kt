package com.xzyht.notifyrelay.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.xzyht.notifyrelay.data.database.entity.SuperIslandImageBindingEntity
import com.xzyht.notifyrelay.data.database.entity.SuperIslandImageEntity

@Dao
interface SuperIslandImageDao {
    @Query("SELECT id FROM super_island_images WHERE contentHash = :contentHash LIMIT 1")
    suspend fun getImageIdByHash(contentHash: String): Long?

    @Query("SELECT data FROM super_island_images WHERE id = :imageId LIMIT 1")
    suspend fun getImageDataById(imageId: Long): String?

    @Query(
        """
        SELECT i.data
        FROM super_island_images AS i
        INNER JOIN super_island_image_bindings AS b ON b.imageId = i.id
        WHERE b.packageName = :packageName AND b.imageKey = :imageKey
        LIMIT 1
        """,
    )
    suspend fun getImageDataByBinding(
        packageName: String,
        imageKey: String,
    ): String?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImage(image: SuperIslandImageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBinding(binding: SuperIslandImageBindingEntity)

    @Query("UPDATE super_island_images SET lastUpdated = :lastUpdated WHERE id = :imageId")
    suspend fun touchImage(
        imageId: Long,
        lastUpdated: Long,
    )

    /**
     * 删除已无任何引用的图片。
     *
     * 图片按内容哈希只存一行，存活条件是被某条历史引用：
     * 历史行合并、删除或裁剪后，其关联行随外键消失，图片本体据此判定为无主。
     * 包名绑定（`super_island_image_bindings`）不参与判定——它按「包名 + 图片键」记录最近一次
     * 取值，不是某条历史的所有权凭证，参与判定会让已过期条目永久驻留。
     *
     * @returns 删除的行数。
     */
    @Query(
        """
        DELETE FROM super_island_images
        WHERE NOT EXISTS (
            SELECT 1 FROM super_island_history_images AS b
            WHERE b.imageId = super_island_images.id
        )
        """,
    )
    suspend fun deleteUnreferencedImages(): Int

    @Query("SELECT COUNT(*) FROM super_island_images")
    suspend fun countImages(): Int

    @Query("DELETE FROM super_island_image_bindings")
    suspend fun clearAllBindings()

    @Query("DELETE FROM super_island_images")
    suspend fun clearAllImages()
}
