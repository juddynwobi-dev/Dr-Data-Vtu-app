package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val email: String,
    val fullName: String,
    val phone: String,
    val avatarUrl: String? = null,
    val nin: String? = null,
    val ninHash: String? = null,
    val ninVerified: Boolean = false,
    val walletBalance: Double = 0.0,
    val cashbackBalance: Double = 0.0,
    val permBankName: String? = null,
    val permAccountNumber: String? = null,
    val permAccountName: String? = null,
    val dynamicBankName: String? = null,
    val dynamicAccountNumber: String? = null,
    val dynamicAccountName: String? = null,
    val dynamicExpiresAt: String? = null,
    val biometricEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val hasPin: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val reference: String,
    val serviceType: String, // AIRTIME, DATA, ELECTRICITY, CABLE_TV, EDUCATION, WALLET_FUNDING
    val provider: String,
    val recipient: String,
    val amount: Double,
    val discountOrCashback: Double = 0.0,
    val status: String, // SUCCESS, PENDING, FAILED
    val timestamp: Long = System.currentTimeMillis(),
    val tokenOrDetails: String? = null,
    val customerName: String? = null,
    val title: String,
    val createdAt: String = ""
)

@Entity(tableName = "beneficiaries")
data class BeneficiaryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val category: String, // PHONE, METER, SMARTCARD, EXAM
    val provider: String,
    val identifier: String,
    val label: String,
    val lastUsedAt: Long = System.currentTimeMillis()
)

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles WHERE id = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE id = :userId LIMIT 1")
    suspend fun getProfile(userId: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("DELETE FROM user_profiles")
    suspend fun clearAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE userId = :userId ORDER BY timestamp DESC")
    fun observeTransactions(userId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE userId = :userId AND serviceType = :type ORDER BY timestamp DESC")
    fun observeByType(userId: String, type: String): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM transactions WHERE userId = :userId")
    suspend fun clearAllForUser(userId: String)
}

@Dao
interface BeneficiaryDao {
    @Query("SELECT * FROM beneficiaries WHERE userId = :userId AND category = :category ORDER BY lastUsedAt DESC LIMIT 12")
    fun observeByCategory(userId: String, category: String): Flow<List<BeneficiaryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: BeneficiaryEntity)

    @Query("DELETE FROM beneficiaries WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        UserProfileEntity::class,
        TransactionEntity::class,
        BeneficiaryEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class DrDataDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun transactionDao(): TransactionDao
    abstract fun beneficiaryDao(): BeneficiaryDao

    companion object {
        @Volatile
        private var currentDb: DrDataDatabase? = null
        @Volatile
        private var currentUid: String? = null

        fun getForUser(context: Context, uid: String): DrDataDatabase {
            val safeUid = uid.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "guest" }
            val existing = currentDb
            if (existing != null && currentUid == safeUid && existing.isOpen) {
                return existing
            }
            return synchronized(this) {
                val doubleCheck = currentDb
                if (doubleCheck != null && currentUid == safeUid && doubleCheck.isOpen) {
                    return doubleCheck
                }
                doubleCheck?.close()
                val dbName = "dr_data_user_${safeUid}.db"
                val built = Room.databaseBuilder(
                    context.applicationContext,
                    DrDataDatabase::class.java,
                    dbName
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                currentDb = built
                currentUid = safeUid
                built
            }
        }

        fun closeCurrent() {
            synchronized(this) {
                currentDb?.close()
                currentDb = null
                currentUid = null
            }
        }
    }
}
