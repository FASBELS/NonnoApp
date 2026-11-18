package com.example.nonnoapp.features.emergency.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "emergency_contacts")
data class ContactEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String,
    val selected: Boolean,
)

@Entity(tableName = "emergency_groups")
data class GroupEntity(@PrimaryKey val id: String, val name: String, val selected: Boolean)

@Entity(
    tableName = "emergency_members",
    primaryKeys = ["groupId", "contactId"],
    foreignKeys =
        [
            ForeignKey(
                entity = GroupEntity::class,
                parentColumns = ["id"],
                childColumns = ["groupId"],
                onDelete = ForeignKey.CASCADE,
            ),
            ForeignKey(
                entity = ContactEntity::class,
                parentColumns = ["id"],
                childColumns = ["contactId"],
                onDelete = ForeignKey.CASCADE,
            ),
        ],
    indices = [Index("contactId")],
)
data class MemberEntity(val groupId: String, val contactId: String)

@Entity(tableName = "emergency_configuration")
data class ConfigurationEntity(
    @PrimaryKey val id: Int = 1,
    val message: String = "",
    val address: String = "",
    val subscriptionId: Int? = null,
    val primaryContactId: String? = null,
)

@Entity(tableName = "emergency_alerts")
data class AlertEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val origin: String,
    val message: String,
    val address: String,
    val subscriptionId: Int?,
)

@Entity(
    tableName = "emergency_results",
    primaryKeys = ["alertId", "id"],
    foreignKeys =
        [
            ForeignKey(
                entity = AlertEntity::class,
                parentColumns = ["id"],
                childColumns = ["alertId"],
                onDelete = ForeignKey.CASCADE,
            ),
        ],
    indices = [Index(value = ["token"], unique = true)],
)
data class RecipientEntity(
    val alertId: String,
    val id: String,
    val name: String,
    val phone: String,
    val state: String,
    val attempt: Int,
    val error: String?,
    val token: String,
    val deadline: Long,
)

@Entity(
    tableName = "emergency_parts",
    primaryKeys = ["token", "partIndex"],
    foreignKeys =
        [
            ForeignKey(
                entity = RecipientEntity::class,
                parentColumns = ["token"],
                childColumns = ["token"],
                onDelete = ForeignKey.CASCADE,
            ),
        ],
)
data class PartEntity(
    val token: String,
    val partIndex: Int,
    val text: String,
    val sent: Int = 0,
    val delivered: Int = 0,
)

@Entity(tableName = "emergency_active")
data class ActiveEntity(@PrimaryKey val id: Int = 1, val alertId: String)

data class GroupWithMembers(
    @Embedded val group: GroupEntity,
    @Relation(parentColumn = "id", entityColumn = "groupId") val members: List<MemberEntity>,
)

data class AlertWithResults(
    @Embedded val alert: AlertEntity,
    @Relation(parentColumn = "id", entityColumn = "alertId") val results: List<RecipientEntity>,
)

@Dao
interface EmergencyDao {
    @Query("SELECT * FROM emergency_contacts ORDER BY name, id")
    fun contacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM emergency_contacts ORDER BY id")
    suspend fun contactSnapshot(): List<ContactEntity>

    @Transaction
    @Query("SELECT * FROM emergency_groups ORDER BY name, id")
    fun groups(): Flow<List<GroupWithMembers>>

    @Transaction
    @Query("SELECT * FROM emergency_groups ORDER BY id")
    suspend fun groupSnapshot(): List<GroupWithMembers>

    @Query("SELECT * FROM emergency_configuration WHERE id = 1")
    fun configuration(): Flow<ConfigurationEntity?>

    @Query("SELECT * FROM emergency_configuration WHERE id = 1")
    suspend fun configurationSnapshot(): ConfigurationEntity?

    @Query(
        "SELECT c.* FROM emergency_contacts c JOIN emergency_configuration f ON c.id = f.primaryContactId WHERE f.id = 1",
    )
    fun primaryContact(): Flow<ContactEntity?>

    @Upsert suspend fun saveContact(value: ContactEntity)

    @Upsert suspend fun saveGroup(value: GroupEntity)

    @Insert suspend fun saveMembers(values: List<MemberEntity>)

    @Query("DELETE FROM emergency_members WHERE groupId = :id") suspend fun clearMembers(id: String)

    @Query("DELETE FROM emergency_contacts WHERE id = :id") suspend fun deleteContact(id: String)

    @Query("DELETE FROM emergency_groups WHERE id = :id") suspend fun deleteGroup(id: String)

    @Upsert suspend fun saveConfiguration(value: ConfigurationEntity)

    @Transaction
    @Query("SELECT * FROM emergency_alerts ORDER BY createdAt DESC, id DESC")
    fun history(): Flow<List<AlertWithResults>>

    @Transaction
    @Query("SELECT * FROM emergency_alerts WHERE id = :id")
    suspend fun alert(id: String): AlertWithResults?

    @Insert suspend fun insertAlert(value: AlertEntity)

    @Upsert suspend fun saveRecipient(value: RecipientEntity)

    @Query("SELECT * FROM emergency_results WHERE token = :token")
    suspend fun recipient(token: String): RecipientEntity?

    @Query("SELECT * FROM emergency_parts WHERE token = :token ORDER BY partIndex")
    suspend fun parts(token: String): List<PartEntity>

    @Upsert suspend fun saveParts(values: List<PartEntity>)

    @Query("DELETE FROM emergency_parts WHERE token = :token")
    suspend fun deleteParts(token: String)

    @Query("SELECT * FROM emergency_active WHERE id = 1") suspend fun active(): ActiveEntity?

    @Query("SELECT alertId FROM emergency_active WHERE id = 1") fun observeActive(): Flow<String?>

    @Insert suspend fun insertActive(value: ActiveEntity)

    @Query("DELETE FROM emergency_active WHERE id = 1") suspend fun clearActive()

    @Query("SELECT * FROM emergency_results WHERE state = 'EN_PROCESO' AND deadline <= :now")
    suspend fun expired(now: Long): List<RecipientEntity>
}

@Database(
    entities =
        [
            ContactEntity::class,
            GroupEntity::class,
            MemberEntity::class,
            ConfigurationEntity::class,
            AlertEntity::class,
            RecipientEntity::class,
            PartEntity::class,
            ActiveEntity::class,
        ],
    version = 1,
    exportSchema = true,
)
abstract class EmergencyDatabase : RoomDatabase() {
    abstract fun dao(): EmergencyDao

    companion object {
        fun open(context: Context, name: String = "nonno-emergency.db"): EmergencyDatabase =
            Room.databaseBuilder(
                    context.applicationContext,
                    EmergencyDatabase::class.java,
                    java.io.File(context.noBackupFilesDir, name).absolutePath,
                )
                .build()
    }
}
