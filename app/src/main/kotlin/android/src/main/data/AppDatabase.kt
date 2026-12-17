package android.src.main.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ChatSessionEntity::class, ChatMessageEntity::class, SmtpConfigEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase: RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun smtpDao(): SmtpDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS smtp_config (" +
                            "id TEXT NOT NULL, host TEXT NOT NULL, port INTEGER NOT NULL, " +
                            "user TEXT NOT NULL, pass TEXT NOT NULL, from TEXT NOT NULL, " +
                            "PRIMARY KEY(id))"
                )
            }
        }
        @Volatile
        var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ai_chat.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
