package android.src.main.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "smtp_config")
data class SmtpConfigEntity(
    @PrimaryKey val id: String = "smtp_config",
    val host: String,
    val port: Int,
    val user: String,
    val pass: String,
    val from: String
)
