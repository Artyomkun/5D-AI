package android.src.main.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface SmtpDao {
    @Query("SELECT * FROM smtp_config LIMIT 1")
    suspend fun getConfig(): SmtpConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveConfig(config: SmtpConfigEntity)
}
